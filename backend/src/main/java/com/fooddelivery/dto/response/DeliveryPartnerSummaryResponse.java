package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryPartner;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Minimal customer/restaurant-safe delivery partner summary returned during order tracking.
 * Omits internal user IDs and administrative governance fields.
 */
@Schema(description = "Public summary of assigned delivery partner")
public record DeliveryPartnerSummaryResponse(
        String partnerId,
        String fullName,
        String phoneNumber,
        VehicleType vehicleType,
        String vehicleNumber,
        String serviceCity
) {

    public static DeliveryPartnerSummaryResponse from(DeliveryPartner partner) {
        if (partner == null) {
            return null;
        }
        return new DeliveryPartnerSummaryResponse(
                partner.getId(),
                partner.getFullName(),
                partner.getPhoneNumber(),
                partner.getVehicleType(),
                partner.getVehicleNumber(),
                partner.getServiceCity()
        );
    }
}
