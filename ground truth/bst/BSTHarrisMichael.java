package com.example.Sets;

import com.example.utils.SetADT;
import java.util.concurrent.atomic.AtomicMarkableReference;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free External BST — Harris-Michael style.
 *
 * Algorithm: External leaf-based BST where:
 * - Internal ("routing") nodes carry keys for navigation only.
 * - Data is stored at leaf nodes (no children).
 * - Deletion uses two CAS phases (mark-link then snip-link), mirroring
 * the Harris-Michael mark-then-physically-remove pattern used in lists.
 *
 * Child pointers are AtomicMarkableReference<Node>:
 * mark = false → normal link
 * mark = true → this link is being deleted (node is logically removed)
 *
 * Because parent-child links are marked atomically, concurrent add() on a
 * marked subtree will retry (CAS fails on marked link), ensuring no lost
 * updates. This is the key structural distinction from refs 2-5 which mark
 * the NODE's deleted flag rather than the PARENT'S link.
 *
 * Lock-freedom: all operations loop on CAS; no thread can block another.
 */
public class BSTHarrisMichael implements SetADT {

    private static class Node {
        final int key;
        // Left/right child with mark-bit: marked = this link is being cut
        final AtomicMarkableReference<Node> left;
        final AtomicMarkableReference<Node> right;
        final boolean isLeaf;

        // Internal routing node
        Node(int key) {
            this.key = key;
            this.left = new AtomicMarkableReference<>(null, false);
            this.right = new AtomicMarkableReference<>(null, false);
            this.isLeaf = false;
        }

        // Leaf node constructor (second boolean distinguishes overloads)
        Node(int key, boolean leaf) {
            this.key = key;
            this.left = new AtomicMarkableReference<>(null, false);
            this.right = new AtomicMarkableReference<>(null, false);
            this.isLeaf = leaf;
        }
    }

    // Virtual root wrapper — never marked, never a real node
    private final AtomicReference<Node> root = new AtomicReference<>(null);

    // Result of a search: parent and the chosen child reference to update
    private static class SearchResult {
        final Node parent;
        final AtomicMarkableReference<Node> childRef; // the ref we came via
        final Node curr;

        SearchResult(Node parent, AtomicMarkableReference<Node> childRef, Node curr) {
            this.parent = parent;
            this.childRef = childRef;
            this.curr = curr;
        }
    }

    @Override
    public boolean add(int key) {
        while (true) {
            Node newLeaf = new Node(key, true);
            Node r = root.get();
            if (r == null) {
                if (root.compareAndSet(null, newLeaf))
                    return true;
                continue; // retry from root read
            }
            // Traverse to find insertion point
            Node parent = null;
            AtomicMarkableReference<Node> childRef = null;
            boolean[] marked = { false };
            Node curr = r;
            while (curr != null && !curr.isLeaf) {
                parent = curr;
                childRef = (key < curr.key) ? curr.left : curr.right;
                curr = childRef.get(marked);
                if (marked[0])
                    break; // link is being cut — restart
            }
            if (marked[0])
                continue; // encountered a marked link, retry

            if (curr != null && curr.isLeaf && curr.key == key)
                return false;

            // Build routing node to replace this spot
            if (curr == null) {
                // Insert at null child
                if (childRef != null) {
                    if (childRef.compareAndSet(null, newLeaf, false, false))
                        return true;
                } else {
                    if (root.compareAndSet(null, newLeaf))
                        return true;
                }
            } else {
                // curr is a leaf with a different key — create routing node
                Node routing;
                if (key < curr.key) {
                    routing = new Node(curr.key);
                    routing.left.set(newLeaf, false);
                    routing.right.set(curr, false);
                } else {
                    routing = new Node(key);
                    routing.left.set(curr, false);
                    routing.right.set(newLeaf, false);
                }
                if (childRef != null) {
                    if (childRef.compareAndSet(curr, routing, false, false))
                        return true;
                } else {
                    if (root.compareAndSet(curr, routing))
                        return true;
                }
            }
            // CAS failed — retry
        }
    }

    @Override
    public boolean remove(int key) {
        while (true) {
            Node r = root.get();
            if (r == null)
                return false;
            if (r.isLeaf) {
                if (r.key != key)
                    return false;
                // Single leaf — try to remove root
                if (root.compareAndSet(r, null)) {
                    // Node has been marked
                    return true;
                }
                continue;
            }

            // Need grandparent to snip the parent of the leaf
            Node gp = null;
            AtomicMarkableReference<Node> gpRef = null;
            Node parent = null;
            AtomicMarkableReference<Node> parentRef = null;
            boolean[] marked = { false };

            Node curr = r;
            while (curr != null && !curr.isLeaf) {
                gp = parent;
                gpRef = parentRef;
                parent = curr;
                parentRef = (key < curr.key) ? curr.left : curr.right;
                curr = parentRef.get(marked);
                if (marked[0]) {
                    curr = null;
                    break;
                }
            }

            if (curr == null || !curr.isLeaf || curr.key != key)
                return false;

            // Logical deletion: mark the parent-to-curr link
            Node sibling = ((key < parent.key) ? parent.right : parent.left).getReference();
            if (!parentRef.compareAndSet(curr, curr, false, true))
                continue;
            // Node has been marked

            // Physical deletion: CAS grandparent's link from parent → sibling
            if (gp == null) {
                root.compareAndSet(parent, sibling);
            } else {
                gpRef.compareAndSet(parent, sibling, false, false);
            }
            return true;
        }
    }

    @Override
    public boolean contains(int key) {
        Node curr = root.get();
        while (curr != null && !curr.isLeaf) {
            curr = (key < curr.key) ? curr.left.getReference() : curr.right.getReference();
        }
        return curr != null && curr.key == key;
    }
}
