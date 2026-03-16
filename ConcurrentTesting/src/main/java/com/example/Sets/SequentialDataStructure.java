package com.example.Sets;
import com.example.utils.SetADT;

public class SequentialDataStructure implements SetADT {
    private Node head;

    private static class Node {
        int data;
        Node next;
        Node(int data) {
            this.data = data;
        }
    }

    @Override
    public boolean add(int key) {
        if (contains(key)) {
            return false;
        }
        Node newNode = new Node(key);
        if (head == null) {
            head = newNode;
        } else {
            Node current = head;
            while (current.next != null) {
                current = current.next;
            }
            current.next = newNode;
        }
        return true;
    }

    @Override
    public boolean remove(int key) {
        if (head == null) {
            return false;
        }
        if (head.data == key) {
            head = head.next;
            return true;
        }
        Node current = head;
        while (current.next != null && current.next.data != key) {
            current = current.next;
        }
        if (current.next == null) {
            return false;
        }
        current.next = current.next.next;
        return true;
    }

    @Override
    public boolean contains(int key) {
        Node current = head;
        while (current != null) {
            if (current.data == key) {
                return true;
            }
            current = current.next;
        }
        return false;
    }
}