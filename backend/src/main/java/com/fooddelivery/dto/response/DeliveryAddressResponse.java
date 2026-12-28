package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.DeliveryAddress;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Immutable delivery address snapshot returned in order details.
 */
@Schema(description = "Delivery address snapshot")
public record DeliveryAddressResponse(
        String recipientName,
        String contactPhone,
        String addressLine1,
        String addressLine2,
        String locality,
        String city,
        String state,
        String postalCode,
        String country
) {

    public static DeliveryAddressResponse from(DeliveryAddress address) {
        if (address == null) {
            return null;
        }
        return new DeliveryAddressResponse(
                address.getRecipientName(),
                address.getContactPhone(),
                address.getAddressLine1(),
                address.getAddressLine2(),
                address.getLocality(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry()
        );
    }
}
