package com.fooddelivery.service;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.request.AcceptOrderRequest;
import com.fooddelivery.dto.request.AdminOrderOverrideRequest;
import com.fooddelivery.dto.request.CancelOrderRequest;
import com.fooddelivery.dto.request.PlaceOrderRequest;
import com.fooddelivery.dto.request.RejectOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.AdminOrderDetailResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.OrderTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantOrderSummaryResponse;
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

    PagedResponse<OrderResponse> getRestaurantOrders(
            String ownerId,
            String restaurantId,
            OrderStatus status,
            String group,
            String orderNumberPrefix,
            int page,
            int size
    );

    RestaurantOrderSummaryResponse getRestaurantOrderSummary(String ownerId, String restaurantId);

    OrderResponse getRestaurantOrderById(String ownerId, String orderId);

    OrderResponse acceptOrder(String ownerId, String orderId, AcceptOrderRequest request);

    OrderResponse rejectOrder(String ownerId, String orderId, RejectOrderRequest request);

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

    PagedResponse<OrderResponse> getAdminOrders(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderQuery,
            Instant from,
            Instant to,
            int page,
            int size
    );

    OrderResponse getAdminOrderById(String orderId);

    AdminOrderDetailResponse getAdminOrderDetailOverview(String orderId);

    OrderResponse overrideAdminOrderStatus(
            String adminUserId,
            String orderId,
            AdminOrderOverrideRequest request
    );
}
