package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.model.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Dynamic filtered pagination queries for administrative payment governance.
 */
public interface PaymentQueryRepository {

    Page<Payment> findPaymentsForAdmin(
            PaymentLifecycleStatus status,
            String orderId,
            String customerId,
            Pageable pageable
    );
}
