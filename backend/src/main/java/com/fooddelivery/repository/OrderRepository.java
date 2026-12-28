package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.model.Order;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link Order} documents.
 */
public interface OrderRepository extends MongoRepository<Order, String>, OrderQueryRepository {

    Optional<Order> findByOrderNumber(String orderNumber);

    Optional<Order> findByCheckoutIdempotencyKey(String checkoutIdempotencyKey);

    Page<Order> findByCustomerIdOrderByCreatedAtDesc(String customerId, Pageable pageable);

    Page<Order> findByCustomerIdAndOrderStatusOrderByCreatedAtDesc(
            String customerId,
            OrderStatus orderStatus,
            Pageable pageable
    );
}
