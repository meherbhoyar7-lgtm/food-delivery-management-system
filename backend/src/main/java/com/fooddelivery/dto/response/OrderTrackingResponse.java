package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.model.Order;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Customer-facing tracking view showing current status and complete status transition timeline.
 */
@Schema(description = "Order live tracking status and timeline response")
public record OrderTrackingResponse(
        String orderId,
        String orderNumber,
        String restaurantId,
        String restaurantName,
        OrderStatus currentStatus,
        PaymentStatus paymentStatus,
        List<OrderStatusHistoryResponse> statusHistory,
        Instant placedAt,
        Instant lastUpdatedAt
) {

    public static OrderTrackingResponse from(Order order) {
        List<OrderStatusHistoryResponse> historyDtos = order.getStatusHistory().stream()
                .map(OrderStatusHistoryResponse::from)
                .toList();
        return new OrderTrackingResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getRestaurantId(),
                order.getRestaurantName(),
                order.getOrderStatus(),
                order.getPaymentStatus(),
                historyDtos,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
