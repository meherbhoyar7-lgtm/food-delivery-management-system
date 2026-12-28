package com.fooddelivery.dsa.map;

/**
 * Custom map abstraction defining associative key-value operations.
 *
 * @param <K> key type
 * @param <V> value type
 */
public interface CustomMap<K, V> {

    V put(K key, V value);

    V get(K key);

    V getOrDefault(K key, V defaultValue);

    V remove(K key);

    boolean containsKey(K key);

    int size();

    boolean isEmpty();

    void clear();
}
