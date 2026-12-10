package com.textsearch.algorithms;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Custom generic HashMap implementation using separate chaining with dynamic resizing.
 *
 * <p>Time Complexity:
 * - put / get / remove / containsKey: O(1) average, O(n) worst-case (hash collisions)
 * - resize: O(n) amortized O(1) per insertion
 *
 * <p>Space Complexity: O(n + capacity)
 */
public class CustomHashMap<K, V> {
    private static final int DEFAULT_CAPACITY = 16;
    private static final float LOAD_FACTOR = 0.75f;

    public static final class Entry<K, V> {
        final K key;
        V value;
        Entry<K, V> next;

        Entry(K key, V value, Entry<K, V> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }

        public K getKey() {
            return key;
        }

        public V getValue() {
            return value;
        }
    }

    @SuppressWarnings("unchecked")
    private Entry<K, V>[] buckets;
    private int size;
    private int threshold;

    @SuppressWarnings("unchecked")
    public CustomHashMap() {
        this.buckets = (Entry<K, V>[]) new Entry[DEFAULT_CAPACITY];
        this.threshold = (int) (DEFAULT_CAPACITY * LOAD_FACTOR);
    }

    @SuppressWarnings("unchecked")
    public CustomHashMap(int initialCapacity) {
        int cap = 1;
        while (cap < Math.max(4, initialCapacity)) {
            cap <<= 1;
        }
        this.buckets = (Entry<K, V>[]) new Entry[cap];
        this.threshold = (int) (cap * LOAD_FACTOR);
    }

    private int spreadHash(Object key) {
        if (key == null) {
            return 0;
        }
        int h = key.hashCode();
        return h ^ (h >>> 16);
    }

    private int bucketIndex(Object key, int capacity) {
        return spreadHash(key) & (capacity - 1);
    }

    public V put(K key, V value) {
        if (size + 1 > threshold) {
            resize();
        }
        int idx = bucketIndex(key, buckets.length);
        Entry<K, V> head = buckets[idx];
        for (Entry<K, V> cur = head; cur != null; cur = cur.next) {
            if (Objects.equals(cur.key, key)) {
                V old = cur.value;
                cur.value = value;
                return old;
            }
        }
        buckets[idx] = new Entry<>(key, value, head);
        size++;
        return null;
    }

    public V get(K key) {
        int idx = bucketIndex(key, buckets.length);
        for (Entry<K, V> cur = buckets[idx]; cur != null; cur = cur.next) {
            if (Objects.equals(cur.key, key)) {
                return cur.value;
            }
        }
        return null;
    }

    public V getOrDefault(K key, V defaultValue) {
        int idx = bucketIndex(key, buckets.length);
        for (Entry<K, V> cur = buckets[idx]; cur != null; cur = cur.next) {
            if (Objects.equals(cur.key, key)) {
                return cur.value;
            }
        }
        return defaultValue;
    }

    public boolean containsKey(K key) {
        int idx = bucketIndex(key, buckets.length);
        for (Entry<K, V> cur = buckets[idx]; cur != null; cur = cur.next) {
            if (Objects.equals(cur.key, key)) {
                return true;
            }
        }
        return false;
    }

    public V remove(K key) {
        int idx = bucketIndex(key, buckets.length);
        Entry<K, V> prev = null;
        Entry<K, V> cur = buckets[idx];
        while (cur != null) {
            if (Objects.equals(cur.key, key)) {
                if (prev == null) {
                    buckets[idx] = cur.next;
                } else {
                    prev.next = cur.next;
                }
                size--;
                return cur.value;
            }
            prev = cur;
            cur = cur.next;
        }
        return null;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    @SuppressWarnings("unchecked")
    public void clear() {
        this.buckets = (Entry<K, V>[]) new Entry[DEFAULT_CAPACITY];
        this.threshold = (int) (DEFAULT_CAPACITY * LOAD_FACTOR);
        this.size = 0;
    }

    public List<K> keys() {
        List<K> result = new ArrayList<>(size);
        for (Entry<K, V> head : buckets) {
            for (Entry<K, V> cur = head; cur != null; cur = cur.next) {
                result.add(cur.key);
            }
        }
        return result;
    }

    public List<V> values() {
        List<V> result = new ArrayList<>(size);
        for (Entry<K, V> head : buckets) {
            for (Entry<K, V> cur = head; cur != null; cur = cur.next) {
                result.add(cur.value);
            }
        }
        return result;
    }

    public List<Entry<K, V>> entries() {
        List<Entry<K, V>> result = new ArrayList<>(size);
        for (Entry<K, V> head : buckets) {
            for (Entry<K, V> cur = head; cur != null; cur = cur.next) {
                result.add(cur);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private void resize() {
        int newCapacity = buckets.length << 1;
        Entry<K, V>[] newBuckets = (Entry<K, V>[]) new Entry[newCapacity];
        for (Entry<K, V> head : buckets) {
            Entry<K, V> cur = head;
            while (cur != null) {
                Entry<K, V> next = cur.next;
                int newIdx = bucketIndex(cur.key, newCapacity);
                cur.next = newBuckets[newIdx];
                newBuckets[newIdx] = cur;
                cur = next;
            }
        }
        this.buckets = newBuckets;
        this.threshold = (int) (newCapacity * LOAD_FACTOR);
    }
}
