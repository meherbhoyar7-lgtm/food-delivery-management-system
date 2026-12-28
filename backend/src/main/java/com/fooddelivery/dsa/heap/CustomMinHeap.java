package com.fooddelivery.dsa.heap;

import java.util.Collection;
import java.util.Comparator;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Array-backed Binary Min-Heap implemented without {@code java.util.PriorityQueue}.
 * Used for deterministic {@code O(N)} heapification and {@code O(log N)} extraction of
 * the least-recently-assigned eligible delivery partner.
 *
 * @param <T> element type ordered by the supplied {@link Comparator}
 */
public class CustomMinHeap<T> {

    private static final int DEFAULT_CAPACITY = 16;

    private Object[] elements;
    private int size;
    private final Comparator<? super T> comparator;

    public CustomMinHeap(Comparator<? super T> comparator) {
        this(DEFAULT_CAPACITY, comparator);
    }

    public CustomMinHeap(int initialCapacity, Comparator<? super T> comparator) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("initialCapacity must be positive");
        }
        this.comparator = Objects.requireNonNull(comparator, "comparator must not be null");
        this.elements = new Object[initialCapacity];
        this.size = 0;
    }

    /**
     * Constructs a min-heap from an existing collection in {@code O(N)} time (Floyd's heapify).
     */
    public static <T> CustomMinHeap<T> heapify(Collection<? extends T> items, Comparator<? super T> comparator) {
        Objects.requireNonNull(items, "items must not be null");
        int cap = Math.max(DEFAULT_CAPACITY, items.size());
        CustomMinHeap<T> heap = new CustomMinHeap<>(cap, comparator);
        for (T item : items) {
            if (item != null) {
                heap.ensureCapacity(heap.size + 1);
                heap.elements[heap.size++] = item;
            }
        }
        for (int i = (heap.size / 2) - 1; i >= 0; i--) {
            heap.siftDown(i);
        }
        return heap;
    }

    /**
     * Inserts a non-null element into the heap in {@code O(log N)} amortized time.
     */
    public void insert(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Heap elements must not be null");
        }
        ensureCapacity(size + 1);
        elements[size] = item;
        siftUp(size);
        size++;
    }

    /**
     * Returns the minimum element in {@code O(1)} time without removing it.
     */
    @SuppressWarnings("unchecked")
    public T peek() {
        if (size == 0) {
            throw new NoSuchElementException("Heap is empty");
        }
        return (T) elements[0];
    }

    /**
     * Removes and returns the minimum element in {@code O(log N)} time.
     */
    @SuppressWarnings("unchecked")
    public T extractMin() {
        if (size == 0) {
            throw new NoSuchElementException("Heap is empty");
        }
        T min = (T) elements[0];
        size--;
        if (size > 0) {
            elements[0] = elements[size];
            elements[size] = null;
            siftDown(0);
        } else {
            elements[0] = null;
        }
        return min;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    private void ensureCapacity(int minCapacity) {
        if (minCapacity <= elements.length) {
            return;
        }
        int nextCapacity = elements.length <= Integer.MAX_VALUE / 2
                ? elements.length * 2
                : Integer.MAX_VALUE;
        if (nextCapacity < minCapacity) {
            nextCapacity = minCapacity;
        }
        Object[] grown = new Object[nextCapacity];
        System.arraycopy(elements, 0, grown, 0, size);
        elements = grown;
    }

    @SuppressWarnings("unchecked")
    private void siftUp(int index) {
        int current = index;
        T target = (T) elements[current];
        while (current > 0) {
            int parent = (current - 1) >>> 1;
            T parentVal = (T) elements[parent];
            if (comparator.compare(target, parentVal) >= 0) {
                break;
            }
            elements[current] = parentVal;
            current = parent;
        }
        elements[current] = target;
    }

    @SuppressWarnings("unchecked")
    private void siftDown(int index) {
        int current = index;
        T target = (T) elements[current];
        int half = size >>> 1;
        while (current < half) {
            int left = (current << 1) + 1;
            int right = left + 1;
            int smallest = left;
            if (right < size && comparator.compare((T) elements[right], (T) elements[left]) < 0) {
                smallest = right;
            }
            if (comparator.compare(target, (T) elements[smallest]) <= 0) {
                break;
            }
            elements[current] = elements[smallest];
            current = smallest;
        }
        elements[current] = target;
    }
}
