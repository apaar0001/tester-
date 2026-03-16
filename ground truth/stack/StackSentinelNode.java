package com.example.Sets;

import com.example.utils.StackADT;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free Stack using Sentinel Node at the bottom.
 */
public class StackSentinelNode implements StackADT {
    private static class Node {
        final int val;
        Node next;

        Node(int v) {
            val = v;
        }
    }

    private final AtomicReference<Node> top;

    public StackSentinelNode() {
        Node s = new Node(-1); // Bottom sentinel
        top = new AtomicReference<>(s);
    }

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
            if (t.next == null)
                return -1; // Only sentinel left
            Node n = t.next;
            // Pop victim point
            if (top.compareAndSet(t, n))
                return t.val;
        }
    }

    @Override
    public boolean isEmpty() {
        return top.get().next == null;
    }

}
