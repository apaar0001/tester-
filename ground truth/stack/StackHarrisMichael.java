package com.example.Sets;

import com.example.utils.StackADT;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free Stack — Treiber's algorithm.
 */
public class StackHarrisMichael implements StackADT {

    private static class Node {
        final int value;
        Node next;

        Node(int val) {
            this.value = val;
        }
    }

    private final AtomicReference<Node> top = new AtomicReference<>(null);

    @Override
    public void push(int val) {
        Node newNode = new Node(val);
        while (true) {
            Node oldTop = top.get();
            newNode.next = oldTop;
            if (top.compareAndSet(oldTop, newNode)) {
                return;
            }
        }
    }

    @Override
    public int pop() {
        while (true) {
            Node oldTop = top.get();
            if (oldTop == null) {
                return -1;
            }
            Node newTop = oldTop.next;
            // Pop victim point
            if (top.compareAndSet(oldTop, newTop)) {
                return oldTop.value;
            }
        }
    }

    @Override
    public boolean isEmpty() {
        return top.get() == null;
    }
}
