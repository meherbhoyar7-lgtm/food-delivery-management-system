package com.fooddelivery.dto.request;

import com.fooddelivery.domain.enums.VehicleType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Permitted self-service profile fields updatable by a delivery partner.
 * Governance status and active assignment fields cannot be altered via this DTO.
 */
@Schema(description = "Delivery partner profile update request")
public record UpdateDeliveryPartnerProfileRequest(
        @Schema(description = "Full name", example = "Vikram Nair")
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @Schema(description = "Contact phone number", example = "+91 9811223344")
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9\\s-]{7,20}$", message = "Phone number format is invalid")
        String phoneNumber,

        @Schema(description = "Vehicle type", example = "SCOOTER")
        @NotNull(message = "Vehicle type is required")
        VehicleType vehicleType,

        @Schema(description = "Optional vehicle registration number", example = "KA-01-MN-4821")
        @Size(max = 30, message = "Vehicle number must not exceed 30 characters")
        String vehicleNumber,

        @Schema(description = "Optional operating city label", example = "Bengaluru")
        @Size(max = 80, message = "Service city must not exceed 80 characters")
        String serviceCity
) {
}
