package com.fooddelivery.service.impl;

import com.fooddelivery.dsa.trie.Trie;
import com.fooddelivery.repository.OrderQueryRepository.OrderNumberSummary;
import com.fooddelivery.repository.OrderRepository;
import java.util.List;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.springframework.stereotype.Component;

/**
 * Thread-safe in-memory prefix lookup index over order numbers backed by {@link Trie}.
 *
 * <p>Complexity analysis:
 * <ul>
 *   <li>Insert / remove an order number of length L: {@code O(L)} time.</li>
 *   <li>Prefix search for prefix length P returning K matches: {@code O(P + S)} time where
 *       S is the size of the matched subtree up to {@code limit}.</li>
 *   <li>Space complexity across N orders of average order-number length L: {@code O(N * L)}.</li>
 * </ul>
 * MongoDB Atlas remains the authoritative persistence source of truth.
 */
@Component
public class OrderNumberTrieIndex {

    private static final int MAX_WARMUP_RECORDS = 50_000;
    private static final int MAX_TRACKED_RECORDS = 100_000;

    private final Trie<String> trie = new Trie<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private volatile boolean initializedFromStore;

    public void indexOrder(String orderNumber, String orderId) {
        if (orderNumber == null || orderNumber.isBlank() || orderId == null || orderId.isBlank()) {
            return;
        }
        lock.writeLock().lock();
        try {
            if (trie.size() >= MAX_TRACKED_RECORDS && !trie.containsEntry(orderId)) {
                return;
            }
            trie.insert(orderNumber, orderId, orderId);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void removeOrder(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            return;
        }
        lock.writeLock().lock();
        try {
            trie.removeByEntryId(orderId);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<String> searchOrderIdsByPrefix(String prefix, int limit, OrderRepository orderRepository) {
        if (prefix == null || prefix.isBlank() || limit <= 0) {
            return List.of();
        }
        ensureWarmedUp(orderRepository);
        lock.readLock().lock();
        try {
            return trie.searchByPrefix(prefix, limit);
        } finally {
            lock.readLock().unlock();
        }
    }

    public int indexedCount() {
        lock.readLock().lock();
        try {
            return trie.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    public void clear() {
        lock.writeLock().lock();
        try {
            trie.clear();
            initializedFromStore = false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void ensureWarmedUp(OrderRepository orderRepository) {
        if (initializedFromStore || orderRepository == null) {
            return;
        }
        lock.writeLock().lock();
        try {
            if (initializedFromStore) {
                return;
            }
            List<OrderNumberSummary> summaries = orderRepository.findOrderNumberSummariesForTrie(MAX_WARMUP_RECORDS);
            if (summaries != null) {
                for (OrderNumberSummary summary : summaries) {
                    if (summary != null && summary.orderNumber() != null && summary.id() != null) {
                        trie.insert(summary.orderNumber(), summary.id(), summary.id());
                    }
                }
            }
            initializedFromStore = true;
        } finally {
            lock.writeLock().unlock();
        }
    }
}
