package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.model.Order;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Dynamic paginated query contract for restaurant and platform-wide admin order listings.
 */
public interface OrderQueryRepository {

    Page<Order> findOrdersForRestaurants(
            Collection<String> restaurantIds,
            OrderStatus status,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    );

    Page<Order> findOrdersForRestaurantsByStatuses(
            Collection<String> restaurantIds,
            Collection<OrderStatus> statuses,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    );

    List<Order> findOrderSummariesForRestaurants(Collection<String> restaurantIds);

    Page<Order> findOrdersForAdmin(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    );

    Page<Order> findOrdersForAdmin(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderQuery,
            Instant from,
            Instant to,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    );

    List<OrderNumberSummary> findOrderNumberSummariesForTrie(int maxRecords);

    record OrderNumberSummary(String id, String orderNumber) {
    }
}
