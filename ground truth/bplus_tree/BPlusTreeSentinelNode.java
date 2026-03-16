package com.example.Sets;

import com.example.utils.SetADT;
import java.util.concurrent.atomic.AtomicMarkableReference;

/**
 * Lock-free B+ Tree — Sentinel Node leaf-list (Ref 3).
 *
 * Names: LeafNode / val / forward, Pair l/r, search(), head sentinel
 * Distinct from refs 1-2: Pair instead of Window, search() not find(),
 * forward pointer field instead of next/n.
 */
public class BPlusTreeSentinelNode implements SetADT {

    private static class LeafNode {
        final int val;
        final AtomicMarkableReference<LeafNode> forward;

        LeafNode(int v) {
            val = v;
            forward = new AtomicMarkableReference<>(null, false);
        }
    }

    private final LeafNode head;

    public BPlusTreeSentinelNode() {
        head = new LeafNode(Integer.MIN_VALUE);
        head.forward.set(new LeafNode(Integer.MAX_VALUE), false);
    }

    private static class Pair {
        LeafNode l, r;

        Pair(LeafNode l, LeafNode r) {
            this.l = l;
            this.r = r;
        }
    }

    private Pair search(int v) {
        LeafNode l, r, s;
        boolean[] m = { false };
        retry: while (true) {
            l = head;
            r = l.forward.getReference();
            while (true) {
                s = r.forward.get(m);
                while (m[0]) {
                    if (!l.forward.compareAndSet(r, s, false, false))
                        continue retry;
                    r = s;
                    s = r.forward.get(m);
                }
                if (r.val >= v)
                    return new Pair(l, r);
                l = r;
                r = s;
            }
        }
    }

    @Override
    public boolean add(int key) {
        while (true) {
            Pair p = search(key);
            if (p.r.val == key)
                return false;
            LeafNode n = new LeafNode(key);
            n.forward.set(p.r, false);
            if (p.l.forward.compareAndSet(p.r, n, false, false))
                return true;
        }
    }

    @Override
    public boolean remove(int key) {
        while (true) {
            Pair p = search(key);
            if (p.r.val != key)
                return false;
            LeafNode s = p.r.forward.getReference();
            if (!p.r.forward.compareAndSet(s, s, false, true))
                continue;
            // Node has been marked
            p.l.forward.compareAndSet(p.r, s, false, false);
            return true;
        }
    }

    @Override
    public boolean contains(int key) {
        boolean[] m = { false };
        LeafNode c = head;
        while (c.val < key)
            c = c.forward.getReference();
        c.forward.get(m);
        return c.val == key && !m[0];
    }
}
