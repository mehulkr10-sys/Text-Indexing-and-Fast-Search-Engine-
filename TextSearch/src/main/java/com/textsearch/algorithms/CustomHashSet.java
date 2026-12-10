package com.textsearch.algorithms;

import java.util.Collection;
import java.util.List;

/**
 * Custom generic HashSet backed by {@link CustomHashMap}, providing algebraic set operations
 * (union, intersection, difference) used by Boolean query evaluation.
 *
 * <p>Time Complexity:
 * - add / remove / contains: O(1) average
 * - union(A, B): O(|A| + |B|)
 * - intersection(A, B): O(min(|A|, |B|))
 * - difference(A, B): O(|A|)
 *
 * <p>Space Complexity: O(n)
 */
public class CustomHashSet<T> {
    private static final Object PRESENT = new Object();
    private final CustomHashMap<T, Object> map;

    public CustomHashSet() {
        this.map = new CustomHashMap<>();
    }

    public CustomHashSet(int initialCapacity) {
        this.map = new CustomHashMap<>(initialCapacity);
    }

    public CustomHashSet(Collection<T> items) {
        this.map = new CustomHashMap<>(Math.max(16, items.size() * 2));
        for (T item : items) {
            add(item);
        }
    }

    public boolean add(T item) {
        return map.put(item, PRESENT) == null;
    }

    public boolean remove(T item) {
        return map.remove(item) != null;
    }

    public boolean contains(T item) {
        return map.containsKey(item);
    }

    public int size() {
        return map.size();
    }

    public boolean isEmpty() {
        return map.isEmpty();
    }

    public void clear() {
        map.clear();
    }

    public List<T> toList() {
        return map.keys();
    }

    public CustomHashSet<T> copy() {
        CustomHashSet<T> copy = new CustomHashSet<>(Math.max(16, size() * 2));
        for (T item : map.keys()) {
            copy.add(item);
        }
        return copy;
    }

    public static <T> CustomHashSet<T> union(CustomHashSet<T> a, CustomHashSet<T> b) {
        CustomHashSet<T> result = new CustomHashSet<>(Math.max(16, (a.size() + b.size()) * 2));
        for (T item : a.toList()) {
            result.add(item);
        }
        for (T item : b.toList()) {
            result.add(item);
        }
        return result;
    }

    public static <T> CustomHashSet<T> intersection(CustomHashSet<T> a, CustomHashSet<T> b) {
        CustomHashSet<T> smaller = a.size() <= b.size() ? a : b;
        CustomHashSet<T> larger = a.size() <= b.size() ? b : a;
        CustomHashSet<T> result = new CustomHashSet<>(Math.max(16, smaller.size() * 2));
        for (T item : smaller.toList()) {
            if (larger.contains(item)) {
                result.add(item);
            }
        }
        return result;
    }

    public static <T> CustomHashSet<T> difference(CustomHashSet<T> a, CustomHashSet<T> b) {
        CustomHashSet<T> result = new CustomHashSet<>(Math.max(16, a.size() * 2));
        for (T item : a.toList()) {
            if (!b.contains(item)) {
                result.add(item);
            }
        }
        return result;
    }
}
