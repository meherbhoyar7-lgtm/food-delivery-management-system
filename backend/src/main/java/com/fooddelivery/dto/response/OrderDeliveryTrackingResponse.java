package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.Order;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Role-authorized order delivery tracking response.
 * Explicitly indicates that live GPS telemetry is unavailable until real location tracking is integrated.
 */
@Schema(description = "Order delivery milestone and partner tracking response")
public record OrderDeliveryTrackingResponse(
        String orderId,
        String orderNumber,
        OrderStatus orderStatus,
        String assignmentId,
        DeliveryAssignmentStatus assignmentStatus,
        DeliveryPartnerSummaryResponse partner,
        Instant assignedAt,
        Instant acceptedAt,
        Instant pickedUpAt,
        Instant deliveredAt,
        boolean liveTrackingAvailable,
        String trackingMessage,
        List<DeliveryStatusHistoryResponse> deliveryHistory
) {

    public static final String LIVE_TRACKING_UNAVAILABLE_MESSAGE =
            "Live GPS tracking is not yet enabled; displaying verified delivery milestones.";

    public static OrderDeliveryTrackingResponse from(
            Order order,
            DeliveryAssignment assignment,
            DeliveryPartner partner
    ) {
        if (assignment == null) {
            return new OrderDeliveryTrackingResponse(
                    order.getId(),
                    order.getOrderNumber(),
                    order.getOrderStatus(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false,
                    LIVE_TRACKING_UNAVAILABLE_MESSAGE,
                    List.of()
            );
        }
        List<DeliveryStatusHistoryResponse> history = assignment.getAssignmentHistory().stream()
                .map(DeliveryStatusHistoryResponse::from)
                .toList();
        return new OrderDeliveryTrackingResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getOrderStatus(),
                assignment.getId(),
                assignment.getStatus(),
                DeliveryPartnerSummaryResponse.from(partner),
                assignment.getAssignedAt(),
                assignment.getAcceptedAt(),
                assignment.getPickedUpAt(),
                assignment.getDeliveredAt(),
                false,
                LIVE_TRACKING_UNAVAILABLE_MESSAGE,
                history
        );
    }
}
