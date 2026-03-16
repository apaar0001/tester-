package com.example.Sets;

import com.example.utils.SetADT;
import java.util.concurrent.atomic.AtomicMarkableReference;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free B+ Tree — Optimistic CAS leaf-list (Ref 4).
 *
 * Names: LeafEntry / key / next, root AtomicReference wrapper
 * Original ref4 used plain AtomicReference for next — not lock-free
 * (concurrent removes race on pred.next without a mark bit).
 * Fixed: use AtomicMarkableReference, preserving the LeafEntry/key/next naming
 * and the AtomicReference<LeafEntry> root wrapping style.
 */
public class BPlusTreeOptimisticCAS implements SetADT {

    private static class LeafEntry {
        final int key;
        final AtomicMarkableReference<LeafEntry> next;

        LeafEntry(int k) {
            key = k;
            next = new AtomicMarkableReference<>(null, false);
        }
    }

    private final AtomicReference<LeafEntry> root;

    public BPlusTreeOptimisticCAS() {
        LeafEntry tail = new LeafEntry(Integer.MAX_VALUE);
        LeafEntry headNode = new LeafEntry(Integer.MIN_VALUE);
        headNode.next.set(tail, false);
        root = new AtomicReference<>(headNode);
    }

    private LeafEntry[] locate(int k) {
        LeafEntry[] w = new LeafEntry[2];
        boolean[] m = { false };
        retry: while (true) {
            LeafEntry p = root.get();
            LeafEntry c = p.next.getReference();
            while (true) {
                LeafEntry s = c.next.get(m);
                while (m[0]) {
                    if (!p.next.compareAndSet(c, s, false, false))
                        continue retry;
                    c = s;
                    s = c.next.get(m);
                }
                if (c.key >= k) {
                    w[0] = p;
                    w[1] = c;
                    return w;
                }
                p = c;
                c = s;
            }
        }
    }

    @Override
    public boolean add(int key) {
        while (true) {
            LeafEntry[] w = locate(key);
            if (w[1].key == key)
                return false;
            LeafEntry n = new LeafEntry(key);
            n.next.set(w[1], false);
            if (w[0].next.compareAndSet(w[1], n, false, false))
                return true;
        }
    }

    @Override
    public boolean remove(int key) {
        while (true) {
            LeafEntry[] w = locate(key);
            if (w[1].key != key)
                return false;
            LeafEntry s = w[1].next.getReference();
            if (!w[1].next.compareAndSet(s, s, false, true))
                continue;
            // Node has been marked
            w[0].next.compareAndSet(w[1], s, false, false);
            return true;
        }
    }

    @Override
    public boolean contains(int key) {
        boolean[] m = { false };
        LeafEntry c = root.get();
        while (c.key < key)
            c = c.next.getReference();
        c.next.get(m);
        return c.key == key && !m[0];
    }
}
