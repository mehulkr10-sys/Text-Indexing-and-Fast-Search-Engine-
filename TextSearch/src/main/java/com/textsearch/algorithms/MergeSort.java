package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Top-down stable Merge Sort implementation for ranking and sorting search results.
 *
 * <p>Time Complexity: O(n log n) in best, average, and worst cases.
 * <p>Space Complexity: O(n) auxiliary buffer for merging.
 */
public final class MergeSort {
    private MergeSort() {
    }

    public static <T> void sort(List<T> list, Comparator<T> comparator) {
        if (list == null || list.size() < 2) {
            return;
        }
        List<T> buffer = new ArrayList<>(list);
        mergeSort(list, buffer, 0, list.size() - 1, comparator);
    }

    private static <T> void mergeSort(List<T> list, List<T> buffer, int left, int right, Comparator<T> comparator) {
        if (left >= right) {
            return;
        }
        int mid = left + ((right - left) >>> 1);
        mergeSort(list, buffer, left, mid, comparator);
        mergeSort(list, buffer, mid + 1, right, comparator);
        merge(list, buffer, left, mid, right, comparator);
    }

    private static <T> void merge(List<T> list, List<T> buffer, int left, int mid, int right, Comparator<T> comparator) {
        for (int i = left; i <= right; i++) {
            buffer.set(i, list.get(i));
        }
        int i = left;
        int j = mid + 1;
        int k = left;
        while (i <= mid && j <= right) {
            if (comparator.compare(buffer.get(i), buffer.get(j)) <= 0) {
                list.set(k++, buffer.get(i++));
            } else {
                list.set(k++, buffer.get(j++));
            }
        }
        while (i <= mid) {
            list.set(k++, buffer.get(i++));
        }
        while (j <= right) {
            list.set(k++, buffer.get(j++));
        }
    }
}
