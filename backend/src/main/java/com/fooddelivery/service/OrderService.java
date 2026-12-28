package com.fooddelivery.service;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.request.CancelOrderRequest;
import com.fooddelivery.dto.request.PlaceOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.OrderTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import java.time.Instant;

/**
 * Service contract for customer checkout, order queries, lifecycle transitions, and role-isolated governance.
 */
public interface OrderService {

    OrderResponse placeOrder(String customerId, PlaceOrderRequest request);

    PagedResponse<OrderResponse> getCustomerOrders(String customerId, OrderStatus status, int page, int size);

    OrderResponse getCustomerOrderById(String customerId, String orderId);

    OrderResponse cancelOrder(String customerId, String orderId, CancelOrderRequest request);

    OrderTrackingResponse trackCustomerOrder(String customerId, String orderId);

    PagedResponse<OrderResponse> getRestaurantOrders(
            String ownerId,
            String restaurantId,
            OrderStatus status,
            String orderNumberPrefix,
            int page,
            int size
    );

    OrderResponse getRestaurantOrderById(String ownerId, String orderId);

    OrderResponse updateOrderStatus(String ownerId, String orderId, UpdateOrderStatusRequest request);

    OrderResponse synchronizeDeliveryStatusTransition(
            String orderId,
            OrderStatus targetStatus,
            String changedByUserId,
            Role changedByRole,
            Instant timestamp,
            String note
    );

    PagedResponse<OrderResponse> getAdminOrders(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderNumberPrefix,
            int page,
            int size
    );

    OrderResponse getAdminOrderById(String orderId);
}
