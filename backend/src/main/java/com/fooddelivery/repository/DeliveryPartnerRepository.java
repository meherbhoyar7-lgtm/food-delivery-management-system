package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.model.DeliveryPartner;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link DeliveryPartner} profiles.
 */
public interface DeliveryPartnerRepository
        extends MongoRepository<DeliveryPartner, String>, DeliveryPartnerQueryRepository {

    Optional<DeliveryPartner> findByUserId(String userId);

    boolean existsByUserId(String userId);

    List<DeliveryPartner> findByProfileStatusAndAvailabilityStatusAndCurrentAssignedOrderIdIsNull(
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus
    );
}
