package com.fooddelivery.dto.request;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload allowing an active unbusy delivery partner to toggle between AVAILABLE and OFFLINE.
 */
@Schema(description = "Delivery partner availability update request")
public record UpdateDeliveryAvailabilityRequest(
        @Schema(description = "Desired availability state (AVAILABLE or OFFLINE)", example = "AVAILABLE")
        @NotNull(message = "Availability status is required")
        DeliveryAvailabilityStatus availabilityStatus
) {
}
