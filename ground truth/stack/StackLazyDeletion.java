package com.example.Sets;

import com.example.utils.StackADT;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lock-free Stack with Lazy Deletion mark for popped elements.
 */
public class StackLazyDeletion implements StackADT {
    private static class Node {
        final int v;
        final AtomicBoolean p; // Popped
        Node n;

        Node(int val) {
            v = val;
            p = new AtomicBoolean(false);
        }
    }

    private final AtomicReference<Node> top = new AtomicReference<>(null);

    @Override
    public void push(int v) {
        Node nn = new Node(v);
        while (true) {
            Node ot = top.get();
            nn.n = ot;
            if (top.compareAndSet(ot, nn))
                return;
        }
    }

    @Override
    public int pop() {
        while (true) {
            Node ot = top.get();
            if (ot == null)
                return -1;
            Node nt = ot.n;
            // Pop victim point
            if (ot.p.compareAndSet(false, true)) {
                top.compareAndSet(ot, nt);
                return ot.v;
            }
            top.compareAndSet(ot, nt);
        }
    }

    @Override
    public boolean isEmpty() {
        return top.get() == null;
    }

}
