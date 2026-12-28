package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.OrderStatusHistoryEntry;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Audit entry describing a single validated order status change.
 */
@Schema(description = "Order status history entry")
public record OrderStatusHistoryResponse(
        OrderStatus previousStatus,
        OrderStatus newStatus,
        String changedByUserId,
        Role changedByRole,
        Instant timestamp,
        String note
) {

    public static OrderStatusHistoryResponse from(OrderStatusHistoryEntry entry) {
        return new OrderStatusHistoryResponse(
                entry.getPreviousStatus(),
                entry.getNewStatus(),
                entry.getChangedByUserId(),
                entry.getChangedByRole(),
                entry.getTimestamp(),
                entry.getNote()
        );
    }
}
