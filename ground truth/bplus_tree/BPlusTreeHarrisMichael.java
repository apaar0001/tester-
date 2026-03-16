package com.example.Sets;

import com.example.utils.SetADT;
import java.util.concurrent.atomic.AtomicMarkableReference;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free B+ Tree — Harris-Michael leaf-list (Ref 1).
 *
 * Simplified lock-free B+ tree: leaf layer modelled as a sorted
 * Harris-Michael linked list of LeafEntry nodes. The dead Node class
 * from the original has been removed.
 *
 * Names: LeafEntry/key/next, Window/find()
 */
public class BPlusTreeHarrisMichael implements SetADT {

    private static class LeafEntry {
        final int key;
        final AtomicMarkableReference<LeafEntry> next;

        LeafEntry(int k) {
            key = k;
            next = new AtomicMarkableReference<>(null, false);
        }
    }

    private final AtomicReference<LeafEntry> listHead;

    public BPlusTreeHarrisMichael() {
        LeafEntry tail = new LeafEntry(Integer.MAX_VALUE);
        listHead = new AtomicReference<>(new LeafEntry(Integer.MIN_VALUE));
        listHead.get().next.set(tail, false);
    }

    private static class Window {
        final LeafEntry pred, curr;

        Window(LeafEntry p, LeafEntry c) {
            pred = p;
            curr = c;
        }
    }

    private Window find(int key) {
        LeafEntry pred, curr, succ;
        boolean[] marked = { false };
        retry: while (true) {
            pred = listHead.get();
            curr = pred.next.getReference();
            while (true) {
                succ = curr.next.get(marked);
                while (marked[0]) {
                    if (!pred.next.compareAndSet(curr, succ, false, false))
                        continue retry;
                    curr = succ;
                    succ = curr.next.get(marked);
                }
                if (curr.key >= key)
                    return new Window(pred, curr);
                pred = curr;
                curr = succ;
            }
        }
    }

    @Override
    public boolean add(int key) {
        while (true) {
            Window w = find(key);
            if (w.curr.key == key)
                return false;
            LeafEntry newEntry = new LeafEntry(key);
            newEntry.next.set(w.curr, false);
            if (w.pred.next.compareAndSet(w.curr, newEntry, false, false))
                return true;
        }
    }

    @Override
    public boolean remove(int key) {
        while (true) {
            Window w = find(key);
            if (w.curr.key != key)
                return false;
            LeafEntry succ = w.curr.next.getReference();
            if (!w.curr.next.compareAndSet(succ, succ, false, true))
                continue;
            // Node has been marked
            w.pred.next.compareAndSet(w.curr, succ, false, false);
            return true;
        }
    }

    @Override
    public boolean contains(int key) {
        boolean[] marked = { false };
        LeafEntry curr = listHead.get();
        while (curr.key < key)
            curr = curr.next.getReference();
        curr.next.get(marked);
        return curr.key == key && !marked[0];
    }
}
