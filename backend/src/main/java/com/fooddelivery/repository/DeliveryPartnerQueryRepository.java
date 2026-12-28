package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.model.DeliveryPartner;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Custom atomic MongoDB operations and dynamic filtered admin queries for {@link DeliveryPartner}.
 */
public interface DeliveryPartnerQueryRepository {

    Optional<DeliveryPartner> atomicallyReserveIfAvailable(String partnerId, String orderId, Instant assignedAt);

    Optional<DeliveryPartner> atomicallyReleasePartner(
            String partnerId,
            String expectedOrderId,
            Instant releasedAt,
            boolean incrementCompletedCount
    );

    Page<DeliveryPartner> findPartnersForAdmin(
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            Pageable pageable
    );

    Page<DeliveryPartner> findPartnersForAdmin(
            String keyword,
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            Pageable pageable
    );
}
