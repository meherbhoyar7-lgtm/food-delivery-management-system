package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryStatusHistoryEntry;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Audit entry describing a single delivery assignment state transition.
 */
@Schema(description = "Delivery status audit history entry")
public record DeliveryStatusHistoryResponse(
        DeliveryAssignmentStatus previousStatus,
        DeliveryAssignmentStatus newStatus,
        String changedByUserId,
        Role changedByRole,
        Instant timestamp,
        String note
) {

    public static DeliveryStatusHistoryResponse from(DeliveryStatusHistoryEntry entry) {
        return new DeliveryStatusHistoryResponse(
                entry.getPreviousStatus(),
                entry.getNewStatus(),
                entry.getChangedByUserId(),
                entry.getChangedByRole(),
                entry.getTimestamp(),
                entry.getNote()
        );
    }
}
