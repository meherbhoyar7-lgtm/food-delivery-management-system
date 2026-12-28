package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Payment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link Payment} records.
 */
public interface PaymentRepository extends MongoRepository<Payment, String>, PaymentQueryRepository {

    Optional<Payment> findByPaymentReference(String paymentReference);

    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    Optional<Payment> findByRazorpayPaymentId(String razorpayPaymentId);

    Optional<Payment> findByRefundsRazorpayRefundId(String razorpayRefundId);

    List<Payment> findByOrderIdOrderByCreatedAtDesc(String orderId);
}
