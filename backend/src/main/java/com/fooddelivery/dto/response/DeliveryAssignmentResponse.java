package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.model.DeliveryAssignment;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Delivery assignment projection returned to administrators, restaurant owners, and delivery partners.
 */
@Schema(description = "Delivery assignment details")
public record DeliveryAssignmentResponse(
        String id,
        String orderId,
        String orderNumber,
        String restaurantId,
        String customerId,
        String deliveryPartnerId,
        DeliveryAssignmentStatus status,
        boolean active,
        Instant assignedAt,
        Instant acceptedAt,
        Instant pickedUpAt,
        Instant deliveredAt,
        String rejectionReason,
        List<DeliveryStatusHistoryResponse> assignmentHistory,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {

    public static DeliveryAssignmentResponse from(DeliveryAssignment assignment) {
        List<DeliveryStatusHistoryResponse> history = assignment.getAssignmentHistory().stream()
                .map(DeliveryStatusHistoryResponse::from)
                .toList();
        return new DeliveryAssignmentResponse(
                assignment.getId(),
                assignment.getOrderId(),
                assignment.getOrderNumber(),
                assignment.getRestaurantId(),
                assignment.getCustomerId(),
                assignment.getDeliveryPartnerId(),
                assignment.getStatus(),
                assignment.isActive(),
                assignment.getAssignedAt(),
                assignment.getAcceptedAt(),
                assignment.getPickedUpAt(),
                assignment.getDeliveredAt(),
                assignment.getRejectionReason(),
                history,
                assignment.getVersion(),
                assignment.getCreatedAt(),
                assignment.getUpdatedAt()
        );
    }
}
