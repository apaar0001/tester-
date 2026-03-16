package com.example.Sets;

import com.example.utils.SetADT;
import java.util.concurrent.atomic.AtomicMarkableReference;

/**
 * Lock-free B+ Tree — Lazy Deletion leaf-list (Ref 2).
 *
 * Leaf layer: sorted linked list using Leaf / v (val) / n (next).
 * Lazy: remove() marks only, does not physically unlink.
 * Physical cleanup deferred to find().
 *
 * Names: Leaf/v/n, Window-p-c/find()
 */
public class BPlusTreeLazyDeletion implements SetADT {

    private static class Leaf {
        final int v;
        final AtomicMarkableReference<Leaf> n;

        Leaf(int val) {
            v = val;
            n = new AtomicMarkableReference<>(null, false);
        }
    }

    private final AtomicMarkableReference<Leaf> head;

    public BPlusTreeLazyDeletion() {
        head = new AtomicMarkableReference<>(new Leaf(Integer.MIN_VALUE), false);
        head.getReference().n.set(new Leaf(Integer.MAX_VALUE), false);
    }

    private static class Window {
        Leaf p, c;

        Window(Leaf p, Leaf c) {
            this.p = p;
            this.c = c;
        }
    }

    private Window find(int k) {
        Leaf p, c, s;
        boolean[] m = { false };
        retry: while (true) {
            p = head.getReference();
            c = p.n.getReference();
            while (true) {
                s = c.n.get(m);
                while (m[0]) {
                    if (!p.n.compareAndSet(c, s, false, false))
                        continue retry;
                    c = s;
                    s = c.n.get(m);
                }
                if (c.v >= k)
                    return new Window(p, c);
                p = c;
                c = s;
            }
        }
    }

    @Override
    public boolean add(int key) {
        while (true) {
            Window w = find(key);
            if (w.c.v == key)
                return false;
            Leaf n = new Leaf(key);
            n.n.set(w.c, false);
            if (w.p.n.compareAndSet(w.c, n, false, false))
                return true;
        }
    }

    @Override
    public boolean remove(int key) {
        while (true) {
            Window w = find(key);
            if (w.c.v != key)
                return false;
            Leaf s = w.c.n.getReference();
            // Lazy: mark only, no physical removal
            if (w.c.n.compareAndSet(s, s, false, true)) {
                // Node has been marked
                return true;
            }
        }
    }

    @Override
    public boolean contains(int key) {
        boolean[] m = { false };
        Leaf c = head.getReference();
        while (c.v < key)
            c = c.n.getReference();
        c.n.get(m);
        return c.v == key && !m[0];
    }
}
