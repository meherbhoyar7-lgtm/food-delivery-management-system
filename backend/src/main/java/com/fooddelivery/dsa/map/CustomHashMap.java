package com.fooddelivery.dsa.map;

import java.util.Objects;

/**
 * Custom hash map implemented from scratch using an array of singly-linked collision buckets,
 * bit-spread hashing, load-factor monitoring, and dynamic power-of-two resizing.
 *
 * @param <K> key type
 * @param <V> value type
 */
public class CustomHashMap<K, V> implements CustomMap<K, V> {

    private static final int DEFAULT_INITIAL_CAPACITY = 16;
    private static final int MAX_CAPACITY = 1 << 30;
    private static final float DEFAULT_LOAD_FACTOR = 0.75f;

    /**
     * Singly-linked bucket entry node for separate chaining collision resolution.
     */
    private static final class Entry<K, V> {
        private final int hash;
        private final K key;
        private V value;
        private Entry<K, V> next;

        private Entry(int hash, K key, V value, Entry<K, V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    private Entry<K, V>[] buckets;
    private int size;
    private int threshold;
    private final float loadFactor;

    public CustomHashMap() {
        this(DEFAULT_INITIAL_CAPACITY, DEFAULT_LOAD_FACTOR);
    }

    public CustomHashMap(int initialCapacity) {
        this(initialCapacity, DEFAULT_LOAD_FACTOR);
    }

    @SuppressWarnings("unchecked")
    public CustomHashMap(int initialCapacity, float loadFactor) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("Initial capacity must be positive");
        }
        if (loadFactor <= 0.0f || Float.isNaN(loadFactor) || Float.isInfinite(loadFactor)) {
            throw new IllegalArgumentException("Load factor must be a finite positive number");
        }
        int capacity = tableSizeFor(initialCapacity);
        this.loadFactor = loadFactor;
        this.buckets = (Entry<K, V>[]) new Entry[capacity];
        this.threshold = computeThreshold(capacity, loadFactor);
    }

    @Override
    public V put(K key, V value) {
        int h = spreadHash(key);
        int index = bucketIndex(h, buckets.length);

        Entry<K, V> current = buckets[index];
        while (current != null) {
            if (current.hash == h && Objects.equals(current.key, key)) {
                V oldValue = current.value;
                current.value = value;
                return oldValue;
            }
            current = current.next;
        }

        buckets[index] = new Entry<>(h, key, value, buckets[index]);
        if (size < Integer.MAX_VALUE) {
            size++;
        }
        while (size > threshold && buckets.length < MAX_CAPACITY) {
            resize();
        }
        return null;
    }

    @Override
    public V get(K key) {
        Entry<K, V> entry = findEntry(key);
        return entry != null ? entry.value : null;
    }

    @Override
    public V getOrDefault(K key, V defaultValue) {
        Entry<K, V> entry = findEntry(key);
        return entry != null ? entry.value : defaultValue;
    }

    @Override
    public boolean containsKey(K key) {
        return findEntry(key) != null;
    }

    @Override
    public V remove(K key) {
        int h = spreadHash(key);
        int index = bucketIndex(h, buckets.length);

        Entry<K, V> prev = null;
        Entry<K, V> current = buckets[index];
        while (current != null) {
            if (current.hash == h && Objects.equals(current.key, key)) {
                if (prev == null) {
                    buckets[index] = current.next;
                } else {
                    prev.next = current.next;
                }
                size--;
                return current.value;
            }
            prev = current;
            current = current.next;
        }
        return null;
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        return size == 0;
    }

    @Override
    public void clear() {
        for (int i = 0; i < buckets.length; i++) {
            buckets[i] = null;
        }
        size = 0;
    }

    /**
     * Returns current bucket array capacity (useful for diagnostics and resize tests).
     */
    public int capacity() {
        return buckets.length;
    }

    /**
     * Returns current resize threshold.
     */
    public int threshold() {
        return threshold;
    }

    /**
     * Copies all keys currently stored in this map into a new array.
     */
    public Object[] keysToArray() {
        Object[] keys = new Object[size];
        int cursor = 0;
        for (Entry<K, V> head : buckets) {
            Entry<K, V> current = head;
            while (current != null) {
                keys[cursor++] = current.key;
                current = current.next;
            }
        }
        return keys;
    }

    /**
     * Copies all values currently stored in this map into a new array.
     */
    public Object[] valuesToArray() {
        Object[] values = new Object[size];
        int cursor = 0;
        for (Entry<K, V> head : buckets) {
            Entry<K, V> current = head;
            while (current != null) {
                values[cursor++] = current.value;
                current = current.next;
            }
        }
        return values;
    }

    /**
     * Counts total chained collision links across all buckets.
     */
    public int collisionCount() {
        int collisions = 0;
        for (Entry<K, V> head : buckets) {
            if (head != null) {
                Entry<K, V> current = head.next;
                while (current != null) {
                    collisions++;
                    current = current.next;
                }
            }
        }
        return collisions;
    }

    private Entry<K, V> findEntry(K key) {
        int h = spreadHash(key);
        int index = bucketIndex(h, buckets.length);
        Entry<K, V> current = buckets[index];
        while (current != null) {
            if (current.hash == h && Objects.equals(current.key, key)) {
                return current;
            }
            current = current.next;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private void resize() {
        int oldCapacity = buckets.length;
        if (oldCapacity >= MAX_CAPACITY) {
            threshold = Integer.MAX_VALUE;
            return;
        }

        int newCapacity = oldCapacity << 1;
        Entry<K, V>[] newBuckets = (Entry<K, V>[]) new Entry[newCapacity];

        for (Entry<K, V> head : buckets) {
            Entry<K, V> current = head;
            while (current != null) {
                Entry<K, V> next = current.next;
                int newIndex = bucketIndex(current.hash, newCapacity);
                current.next = newBuckets[newIndex];
                newBuckets[newIndex] = current;
                current = next;
            }
        }

        this.buckets = newBuckets;
        this.threshold = computeThreshold(newCapacity, loadFactor);
    }

    private static int spreadHash(Object key) {
        if (key == null) {
            return 0;
        }
        int h = key.hashCode();
        return h ^ (h >>> 16);
    }

    private static int bucketIndex(int hash, int capacity) {
        return hash & (capacity - 1);
    }

    private static int tableSizeFor(int requestedCapacity) {
        if (requestedCapacity >= MAX_CAPACITY) {
            return MAX_CAPACITY;
        }
        int cap = 1;
        while (cap < requestedCapacity) {
            cap <<= 1;
        }
        return cap;
    }

    private static int computeThreshold(int capacity, float loadFactor) {
        double raw = (double) capacity * (double) loadFactor;
        if (raw >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) raw);
    }
}
