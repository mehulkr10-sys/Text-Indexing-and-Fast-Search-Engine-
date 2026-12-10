package com.textsearch.algorithms;

import java.util.NoSuchElementException;

/**
 * Custom generic Stack implementation using a singly linked list.
 * Used for Boolean expression parsing (Shunting-Yard) and postfix evaluation.
 *
 * <p>Time Complexity: push, pop, peek, isEmpty are all O(1).
 * <p>Space Complexity: O(n) where n is the number of elements on the stack.
 */
public class CustomStack<T> {
    private static final class Node<T> {
        final T value;
        final Node<T> next;

        Node(T value, Node<T> next) {
            this.value = value;
            this.next = next;
        }
    }

    private Node<T> top;
    private int size;

    public void push(T item) {
        top = new Node<>(item, top);
        size++;
    }

    public T pop() {
        if (isEmpty()) {
            throw new NoSuchElementException("Stack is empty");
        }
        T val = top.value;
        top = top.next;
        size--;
        return val;
    }

    public T peek() {
        if (isEmpty()) {
            throw new NoSuchElementException("Stack is empty");
        }
        return top.value;
    }

    public boolean isEmpty() {
        return top == null;
    }

    public int size() {
        return size;
    }
}
