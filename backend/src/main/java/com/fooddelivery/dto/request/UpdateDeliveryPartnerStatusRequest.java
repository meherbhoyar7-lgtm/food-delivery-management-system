package com.fooddelivery.dto.request;

import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Administrative approval/activation/suspension payload for a delivery partner profile.
 */
@Schema(description = "Admin update of delivery partner profile governance status")
public record UpdateDeliveryPartnerStatusRequest(
        @Schema(description = "Target profile status", example = "ACTIVE")
        @NotNull(message = "Profile status is required")
        DeliveryPartnerProfileStatus profileStatus,

        @Schema(description = "Optional administrative note or suspension reason", example = "Verified onboarding details")
        @Size(max = 300, message = "Reason must not exceed 300 characters")
        String reason
) {
}
