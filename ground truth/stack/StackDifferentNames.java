package com.example.Sets;

import com.example.utils.StackADT;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free Stack with different naming conventions.
 */
public class StackDifferentNames implements StackADT {
    private static class SNode {
        final int data;
        SNode link;

        SNode(int d) {
            data = d;
        }
    }

    private final AtomicReference<SNode> root = new AtomicReference<>(null);

    @Override
    public void push(int v) {
        SNode s = new SNode(v);
        while (true) {
            SNode r = root.get();
            s.link = r;
            if (root.compareAndSet(r, s))
                return;
        }
    }

    @Override
    public int pop() {
        while (true) {
            SNode r = root.get();
            if (r == null)
                return -1;
            SNode n = r.link;
            // Pop victim point
            if (root.compareAndSet(r, n))
                return r.data;
        }
    }

    @Override
    public boolean isEmpty() {
        return root.get() == null;
    }

}
