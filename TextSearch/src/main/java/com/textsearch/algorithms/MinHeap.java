package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Binary Min-Heap / Priority Queue implementation used to efficiently select the Top-K
 * highest-scoring search results without sorting the entire result set.
 *
 * <p>Time Complexity:
 * - insert / extractMin: O(log k)
 * - peek: O(1)
 * - topK(N items, K): O(N log K)
 *
 * <p>Space Complexity: O(K) for Top-K selection
 */
public class MinHeap<T> {
    private final List<T> heap;
    private final Comparator<T> comparator;

    public MinHeap(Comparator<T> comparator) {
        this.heap = new ArrayList<>();
        this.comparator = comparator;
    }

    public void insert(T item) {
        heap.add(item);
        siftUp(heap.size() - 1);
    }

    public T peek() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("Heap is empty");
        }
        return heap.get(0);
    }

    public T extractMin() {
        if (heap.isEmpty()) {
            throw new NoSuchElementException("Heap is empty");
        }
        T min = heap.get(0);
        T last = heap.remove(heap.size() - 1);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            siftDown(0);
        }
        return min;
    }

    public int size() {
        return heap.size();
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    /**
     * Selects the top {@code k} largest elements (per {@code ascendingOrder}) in O(N log K) time.
     * Results are returned in descending order (highest priority first).
     */
    public static <T> List<T> topK(List<T> items, int k, Comparator<T> ascendingOrder) {
        if (items == null || items.isEmpty() || k <= 0) {
            return List.of();
        }
        MinHeap<T> minHeap = new MinHeap<>(ascendingOrder);
        for (T item : items) {
            if (minHeap.size() < k) {
                minHeap.insert(item);
            } else if (ascendingOrder.compare(item, minHeap.peek()) > 0) {
                minHeap.extractMin();
                minHeap.insert(item);
            }
        }
        List<T> top = new ArrayList<>(minHeap.size());
        while (!minHeap.isEmpty()) {
            top.add(minHeap.extractMin());
        }
        // Reverse so highest-priority item comes first
        for (int i = 0, j = top.size() - 1; i < j; i++, j--) {
            T tmp = top.get(i);
            top.set(i, top.get(j));
            top.set(j, tmp);
        }
        return top;
    }

    private void siftUp(int idx) {
        while (idx > 0) {
            int parent = (idx - 1) >>> 1;
            if (comparator.compare(heap.get(idx), heap.get(parent)) < 0) {
                swap(idx, parent);
                idx = parent;
            } else {
                break;
            }
        }
    }

    private void siftDown(int idx) {
        int n = heap.size();
        while (true) {
            int left = (idx << 1) + 1;
            int right = left + 1;
            int smallest = idx;
            if (left < n && comparator.compare(heap.get(left), heap.get(smallest)) < 0) {
                smallest = left;
            }
            if (right < n && comparator.compare(heap.get(right), heap.get(smallest)) < 0) {
                smallest = right;
            }
            if (smallest != idx) {
                swap(idx, smallest);
                idx = smallest;
            } else {
                break;
            }
        }
    }

    private void swap(int i, int j) {
        T tmp = heap.get(i);
        heap.set(i, heap.get(j));
        heap.set(j, tmp);
    }
}
