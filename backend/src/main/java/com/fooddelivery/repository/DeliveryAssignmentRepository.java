package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.model.DeliveryAssignment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link DeliveryAssignment} records.
 */
public interface DeliveryAssignmentRepository extends MongoRepository<DeliveryAssignment, String> {

    Optional<DeliveryAssignment> findFirstByOrderIdAndActiveTrue(String orderId);

    Optional<DeliveryAssignment> findFirstByOrderIdOrderByCreatedAtDesc(String orderId);

    Optional<DeliveryAssignment> findFirstByDeliveryPartnerIdAndActiveTrue(String deliveryPartnerId);

    Page<DeliveryAssignment> findByDeliveryPartnerIdOrderByCreatedAtDesc(
            String deliveryPartnerId,
            Pageable pageable
    );

    Page<DeliveryAssignment> findByDeliveryPartnerIdAndStatusOrderByCreatedAtDesc(
            String deliveryPartnerId,
            DeliveryAssignmentStatus status,
            Pageable pageable
    );

    Page<DeliveryAssignment> findByRestaurantIdInOrderByCreatedAtDesc(
            Collection<String> restaurantIds,
            Pageable pageable
    );

    Page<DeliveryAssignment> findByRestaurantIdInAndStatusOrderByCreatedAtDesc(
            Collection<String> restaurantIds,
            DeliveryAssignmentStatus status,
            Pageable pageable
    );

    List<DeliveryAssignment> findByStatusOrderByCreatedAtAsc(DeliveryAssignmentStatus status);
}
