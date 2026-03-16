package com.example.Sets;

import com.example.utils.StackADT;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free Stack with Optimistic CAS.
 */
public class StackOptimisticCAS implements StackADT {
    private static class Node {
        final int item;
        Node next;

        Node(int i) {
            item = i;
        }
    }

    private final AtomicReference<Node> top = new AtomicReference<>(null);

    @Override
    public void push(int v) {
        Node n = new Node(v);
        while (true) {
            Node t = top.get();
            n.next = t;
            if (top.compareAndSet(t, n))
                return;
        }
    }

    @Override
    public int pop() {
        while (true) {
            Node t = top.get();
            if (t == null)
                return -1;
            Node n = t.next;
            // Pop victim point
            if (top.compareAndSet(t, n))
                return t.item;
        }
    }

    @Override
    public boolean isEmpty() {
        return top.get() == null;
    }

}
