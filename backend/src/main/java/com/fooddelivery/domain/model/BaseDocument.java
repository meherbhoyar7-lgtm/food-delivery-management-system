package com.fooddelivery.domain.model;

import java.time.Instant;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;

/**
 * Shared abstract base class providing MongoDB document identity, audit timestamps,
 * and an optional deterministic {@code seedKey} marker for idempotent demo records.
 */
public abstract class BaseDocument {

    @Id
    protected String id;

    @Indexed
    protected String seedKey;

    @CreatedDate
    protected Instant createdAt;

    @LastModifiedDate
    protected Instant updatedAt;

    protected BaseDocument() {
    }

    public String getId() {
        return id;
    }

    public String getSeedKey() {
        return seedKey;
    }

    public boolean isDemoRecord() {
        return seedKey != null && !seedKey.isBlank();
    }

    public void assignSeedKey(String seedKey) {
        if (seedKey == null || seedKey.isBlank()) {
            throw new IllegalArgumentException("seedKey must not be blank");
        }
        this.seedKey = seedKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
