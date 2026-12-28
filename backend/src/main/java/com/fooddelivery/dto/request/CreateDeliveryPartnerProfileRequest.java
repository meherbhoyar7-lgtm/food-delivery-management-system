package com.fooddelivery.dto.request;

import com.fooddelivery.domain.enums.VehicleType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for an authenticated {@code DELIVERY_PARTNER} user to register their delivery profile.
 */
@Schema(description = "Delivery partner profile creation request")
public record CreateDeliveryPartnerProfileRequest(
        @Schema(description = "Optional display full name override (defaults to user account name)", example = "Vikram Nair")
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @Schema(description = "Optional contact phone override (defaults to user account phone)", example = "+91 9811223344")
        @Pattern(regexp = "^\\+?[0-9\\s-]{7,20}$", message = "Phone number format is invalid")
        String phoneNumber,

        @Schema(description = "Delivery vehicle type", example = "BIKE")
        @NotNull(message = "Vehicle type is required")
        VehicleType vehicleType,

        @Schema(description = "Optional vehicle registration number", example = "KA-01-MN-4821")
        @Size(max = 30, message = "Vehicle number must not exceed 30 characters")
        String vehicleNumber,

        @Schema(description = "Optional operating city label (for future location matching)", example = "Bengaluru")
        @Size(max = 80, message = "Service city must not exceed 80 characters")
        String serviceCity
) {
}
