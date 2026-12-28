package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryPartner;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Full delivery partner profile DTO returned to the partner owner and administrators.
 */
@Schema(description = "Delivery partner profile details")
public record DeliveryPartnerResponse(
        String id,
        String userId,
        String fullName,
        String phoneNumber,
        VehicleType vehicleType,
        String vehicleNumber,
        String serviceCity,
        DeliveryPartnerProfileStatus profileStatus,
        DeliveryAvailabilityStatus availabilityStatus,
        String currentAssignedOrderId,
        Instant lastAssignedAt,
        long totalDeliveriesCompleted,
        String statusReason,
        Instant createdAt,
        Instant updatedAt
) {

    public static DeliveryPartnerResponse from(DeliveryPartner partner) {
        return new DeliveryPartnerResponse(
                partner.getId(),
                partner.getUserId(),
                partner.getFullName(),
                partner.getPhoneNumber(),
                partner.getVehicleType(),
                partner.getVehicleNumber(),
                partner.getServiceCity(),
                partner.getProfileStatus(),
                partner.getAvailabilityStatus(),
                partner.getCurrentAssignedOrderId(),
                partner.getLastAssignedAt(),
                partner.getTotalDeliveriesCompleted(),
                partner.getStatusReason(),
                partner.getCreatedAt(),
                partner.getUpdatedAt()
        );
    }
}
