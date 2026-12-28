package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.Role;
import java.time.Instant;
import java.util.Objects;

/**
 * Server-generated immutable audit trail entry recording delivery assignment lifecycle changes.
 */
public class DeliveryStatusHistoryEntry {

    private DeliveryAssignmentStatus previousStatus;

    private DeliveryAssignmentStatus newStatus;

    private String changedByUserId;

    private Role changedByRole;

    private Instant timestamp;

    private String note;

    protected DeliveryStatusHistoryEntry() {
    }

    private DeliveryStatusHistoryEntry(
            DeliveryAssignmentStatus previousStatus,
            DeliveryAssignmentStatus newStatus,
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

    public static DeliveryStatusHistoryEntry of(
            DeliveryAssignmentStatus previousStatus,
            DeliveryAssignmentStatus newStatus,
            String changedByUserId,
            Role changedByRole,
            Instant timestamp,
            String note
    ) {
        return new DeliveryStatusHistoryEntry(
                previousStatus,
                newStatus,
                changedByUserId,
                changedByRole,
                timestamp,
                note
        );
    }

    public DeliveryAssignmentStatus getPreviousStatus() {
        return previousStatus;
    }

    public DeliveryAssignmentStatus getNewStatus() {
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
