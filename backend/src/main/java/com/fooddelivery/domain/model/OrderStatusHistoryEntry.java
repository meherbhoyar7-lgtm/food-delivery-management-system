package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import java.time.Instant;
import java.util.Objects;

/**
 * Immutable audit record appended to an {@link Order} on every validated lifecycle status transition.
 */
public class OrderStatusHistoryEntry {

    private OrderStatus previousStatus;

    private OrderStatus newStatus;

    private String changedByUserId;

    private Role changedByRole;

    private Instant timestamp;

    private String note;

    protected OrderStatusHistoryEntry() {
    }

    private OrderStatusHistoryEntry(
            OrderStatus previousStatus,
            OrderStatus newStatus,
            String changedByUserId,
            Role changedByRole,
            Instant timestamp,
            String note
    ) {
        this.previousStatus = previousStatus;
        this.newStatus = Objects.requireNonNull(newStatus, "newStatus must not be null");
        this.changedByUserId = Objects.requireNonNull(changedByUserId, "changedByUserId must not be null");
        this.changedByRole = Objects.requireNonNull(changedByRole, "changedByRole must not be null");
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp must not be null");
        this.note = note != null ? note.trim() : "";
    }

    public static OrderStatusHistoryEntry of(
            OrderStatus previousStatus,
            OrderStatus newStatus,
            String changedByUserId,
            Role changedByRole,
            Instant timestamp,
            String note
    ) {
        return new OrderStatusHistoryEntry(previousStatus, newStatus, changedByUserId, changedByRole, timestamp, note);
    }

    public OrderStatus getPreviousStatus() {
        return previousStatus;
    }

    public OrderStatus getNewStatus() {
        return newStatus;
    }

    public String getChangedByUserId() {
        return changedByUserId;
    }

    public Role getChangedByRole() {
        return changedByRole;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getNote() {
        return note;
    }
}
