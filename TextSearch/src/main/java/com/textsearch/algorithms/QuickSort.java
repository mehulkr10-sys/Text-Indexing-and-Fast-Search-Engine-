package com.textsearch.algorithms;

import java.util.Comparator;
import java.util.List;

/**
 * In-place Quick Sort implementation using median-of-three pivot selection and
 * insertion sort cutoff for small partitions.
 *
 * <p>Time Complexity:
 * - Best / Average: O(n log n)
 * - Worst-case: O(n^2) (mitigated by median-of-three pivot selection)
 *
 * <p>Space Complexity: O(log n) average recursion stack (in-place partitioning)
 */
public final class QuickSort {
    private static final int INSERTION_CUTOFF = 12;

    private QuickSort() {
    }

    public static <T> void sort(List<T> list, Comparator<T> comparator) {
        if (list == null || list.size() < 2) {
            return;
        }
        quickSort(list, 0, list.size() - 1, comparator);
    }

    private static <T> void quickSort(List<T> list, int low, int high, Comparator<T> comparator) {
        while (low < high) {
            if (high - low + 1 <= INSERTION_CUTOFF) {
                insertionSort(list, low, high, comparator);
                return;
            }
            int pivotIndex = partition(list, low, high, comparator);
            // Recurse on smaller partition first to guarantee O(log n) stack depth
            if (pivotIndex - low < high - pivotIndex) {
                quickSort(list, low, pivotIndex - 1, comparator);
                low = pivotIndex + 1;
            } else {
                quickSort(list, pivotIndex + 1, high, comparator);
                high = pivotIndex - 1;
            }
        }
    }

    private static <T> int partition(List<T> list, int low, int high, Comparator<T> comparator) {
        int mid = low + ((high - low) >>> 1);
        if (comparator.compare(list.get(mid), list.get(low)) < 0) {
            swap(list, low, mid);
        }
        if (comparator.compare(list.get(high), list.get(low)) < 0) {
            swap(list, low, high);
        }
        if (comparator.compare(list.get(mid), list.get(high)) < 0) {
            swap(list, mid, high);
        }
        T pivot = list.get(high);
        int i = low - 1;
        for (int j = low; j < high; j++) {
            if (comparator.compare(list.get(j), pivot) <= 0) {
                i++;
                swap(list, i, j);
            }
        }
        swap(list, i + 1, high);
        return i + 1;
    }

    private static <T> void insertionSort(List<T> list, int low, int high, Comparator<T> comparator) {
        for (int i = low + 1; i <= high; i++) {
            T key = list.get(i);
            int j = i - 1;
            while (j >= low && comparator.compare(list.get(j), key) > 0) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, key);
        }
    }

    private static <T> void swap(List<T> list, int i, int j) {
        if (i != j) {
            T tmp = list.get(i);
            list.set(i, list.get(j));
            list.set(j, tmp);
        }
    }
}
