package com.example.Sets;

import com.example.utils.SetADT;
import java.util.concurrent.atomic.AtomicMarkableReference;

/**
 * Lock-free B+ Tree — Different Names leaf-list (Ref 5).
 *
 * Names: IndexEntry / data / link, headIndex sentinel
 * Traversal: find() with out-param IndexEntry[] style (pred/curr as arrays)
 * Distinct from all other refs: data (not key/val/v), link (not
 * next/forward/n/f)
 */
public class BPlusTreeDifferentNames implements SetADT {

    private static class IndexEntry {
        final int data;
        final AtomicMarkableReference<IndexEntry> link;

        IndexEntry(int d) {
            data = d;
            link = new AtomicMarkableReference<>(null, false);
        }
    }

    private final IndexEntry headIndex;

    public BPlusTreeDifferentNames() {
        headIndex = new IndexEntry(Integer.MIN_VALUE);
        headIndex.link.set(new IndexEntry(Integer.MAX_VALUE), false);
    }

    private boolean find(int v, IndexEntry[] p, IndexEntry[] c) {
        IndexEntry pr, cu, su;
        boolean[] m = { false };
        retry: while (true) {
            pr = headIndex;
            cu = pr.link.getReference();
            while (true) {
                su = cu.link.get(m);
                while (m[0]) {
                    if (!pr.link.compareAndSet(cu, su, false, false))
                        continue retry;
                    cu = su;
                    su = cu.link.get(m);
                }
                if (cu.data >= v) {
                    p[0] = pr;
                    c[0] = cu;
                    return cu.data == v;
                }
                pr = cu;
                cu = su;
            }
        }
    }

    @Override
    public boolean add(int key) {
        IndexEntry[] p = new IndexEntry[1], c = new IndexEntry[1];
        while (true) {
            if (find(key, p, c))
                return false;
            IndexEntry n = new IndexEntry(key);
            n.link.set(c[0], false);
            if (p[0].link.compareAndSet(c[0], n, false, false))
                return true;
        }
    }

    @Override
    public boolean remove(int key) {
        IndexEntry[] p = new IndexEntry[1], c = new IndexEntry[1];
        while (true) {
            if (!find(key, p, c))
                return false;
            IndexEntry s = c[0].link.getReference();
            if (!c[0].link.compareAndSet(s, s, false, true))
                continue;
            // Node has been marked
            p[0].link.compareAndSet(c[0], s, false, false);
            return true;
        }
    }

    @Override
    public boolean contains(int key) {
        boolean[] m = { false };
        IndexEntry c = headIndex;
        while (c.data < key)
            c = c.link.getReference();
        c.link.get(m);
        return c.data == key && !m[0];
    }
}
