package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.model.Order;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Complete public-safe order representation backed by immutable checkout snapshots.
 */
@Schema(description = "Order summary and item details response")
public record OrderResponse(
        String id,
        String orderNumber,
        String customerId,
        String restaurantId,
        String restaurantName,
        List<OrderItemResponse> items,
        BigDecimal itemTotal,
        BigDecimal deliveryFee,
        BigDecimal taxAmount,
        BigDecimal grandTotal,
        String currency,
        DeliveryAddressResponse deliveryAddress,
        String customerNotes,
        PaymentStatus paymentStatus,
        BigDecimal refundedAmount,
        String activePaymentId,
        OrderStatus orderStatus,
        List<OrderStatusHistoryResponse> statusHistory,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {

    public OrderResponse(
            String id,
            String orderNumber,
            String customerId,
            String restaurantId,
            String restaurantName,
            List<OrderItemResponse> items,
            BigDecimal itemTotal,
            BigDecimal deliveryFee,
            BigDecimal taxAmount,
            BigDecimal grandTotal,
            String currency,
            DeliveryAddressResponse deliveryAddress,
            String customerNotes,
            PaymentStatus paymentStatus,
            OrderStatus orderStatus,
            List<OrderStatusHistoryResponse> statusHistory,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, orderNumber, customerId, restaurantId, restaurantName, items,
                itemTotal, deliveryFee, taxAmount, grandTotal, currency,
                deliveryAddress, customerNotes, paymentStatus,
                BigDecimal.ZERO.setScale(2), null,
                orderStatus, statusHistory, version, createdAt, updatedAt
        );
    }

    public static OrderResponse from(Order order) {
        List<OrderItemResponse> itemDtos = order.getItems().stream()
                .map(OrderItemResponse::from)
                .toList();
        List<OrderStatusHistoryResponse> historyDtos = order.getStatusHistory().stream()
                .map(OrderStatusHistoryResponse::from)
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getCustomerId(),
                order.getRestaurantId(),
                order.getRestaurantName(),
                itemDtos,
                order.getItemTotal(),
                order.getDeliveryFee(),
                order.getTaxAmount(),
                order.getGrandTotal(),
                order.getCurrency(),
                DeliveryAddressResponse.from(order.getDeliveryAddress()),
                order.getCustomerNotes(),
                order.getPaymentStatus(),
                order.getRefundedAmount(),
                order.getActivePaymentId(),
                order.getOrderStatus(),
                historyDtos,
                order.getVersion(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
