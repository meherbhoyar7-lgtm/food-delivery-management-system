package com.fooddelivery.security;

import com.fooddelivery.dsa.map.CustomHashMap;
import java.time.Clock;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Bounded, thread-safe fixed-window rate limiter backed by {@link CustomHashMap}
 * without requiring external Redis or paid infrastructure.
 */
public class InMemoryRateLimiter {

    private final CustomHashMap<String, WindowBucket> buckets;
    private final int maxTrackedBuckets;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock();

    public InMemoryRateLimiter(int maxTrackedBuckets) {
        this(maxTrackedBuckets, Clock.systemUTC());
    }

    public InMemoryRateLimiter(int maxTrackedBuckets, Clock clock) {
        if (maxTrackedBuckets <= 0) {
            throw new IllegalArgumentException("maxTrackedBuckets must be positive");
        }
        this.maxTrackedBuckets = maxTrackedBuckets;
        this.buckets = new CustomHashMap<>(Math.min(Math.max(16, maxTrackedBuckets / 4), 2048));
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public RateLimitDecision tryAcquire(String bucketKey, int limit, long windowMillis) {
        if (bucketKey == null || bucketKey.isBlank() || limit <= 0 || windowMillis <= 0) {
            return new RateLimitDecision(true, limit, limit, 0L);
        }

        long nowMillis = clock.millis();
        lock.lock();
        try {
            WindowBucket existing = buckets.get(bucketKey);
            if (existing == null || nowMillis - existing.windowStartMillis >= windowMillis) {
                if (existing == null && buckets.size() >= maxTrackedBuckets) {
                    evictExpiredOrOldest(nowMillis, windowMillis);
                }
                WindowBucket fresh = new WindowBucket(nowMillis, 1);
                buckets.put(bucketKey, fresh);
                return new RateLimitDecision(true, limit, Math.max(0, limit - 1), windowMillis);
            }

            if (existing.count >= limit) {
                long remainingResetMs = Math.max(1L, windowMillis - (nowMillis - existing.windowStartMillis));
                return new RateLimitDecision(false, limit, 0, remainingResetMs);
            }

            existing.count++;
            long resetMs = Math.max(1L, windowMillis - (nowMillis - existing.windowStartMillis));
            return new RateLimitDecision(true, limit, Math.max(0, limit - existing.count), resetMs);
        } finally {
            lock.unlock();
        }
    }

    private void evictExpiredOrOldest(long nowMillis, long windowMillis) {
        Object[] keys = buckets.keysToArray();
        for (Object rawKey : keys) {
            if (rawKey instanceof String key) {
                WindowBucket candidate = buckets.get(key);
                if (candidate == null || nowMillis - candidate.windowStartMillis >= windowMillis) {
                    buckets.remove(key);
                }
            }
        }
        if (buckets.size() >= maxTrackedBuckets) {
            Object[] remainingKeys = buckets.keysToArray();
            int targetEvictions = Math.max(1, remainingKeys.length / 4);
            for (int i = 0; i < remainingKeys.length && i < targetEvictions; i++) {
                if (remainingKeys[i] instanceof String key) {
                    buckets.remove(key);
                }
            }
        }
    }

    public int trackedBucketCount() {
        lock.lock();
        try {
            return buckets.size();
        } finally {
            lock.unlock();
        }
    }

    private static final class WindowBucket {
        private final long windowStartMillis;
        private int count;

        private WindowBucket(long windowStartMillis, int count) {
            this.windowStartMillis = windowStartMillis;
            this.count = count;
        }
    }

    public record RateLimitDecision(
            boolean allowed,
            int limit,
            int remaining,
            long resetAfterMillis
    ) {
        public long retryAfterSeconds() {
            return Math.max(1L, (resetAfterMillis + 999L) / 1000L);
        }
    }
}
