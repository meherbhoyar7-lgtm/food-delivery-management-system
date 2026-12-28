package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Administrative suspension request requiring a substantive policy/compliance reason.
 */
@Schema(description = "Admin restaurant suspension request")
public record AdminSuspendRestaurantRequest(
        @Schema(description = "Compliance or operational reason for suspension", example = "Repeated hygiene and packaging policy violations")
        @NotBlank(message = "Suspension reason is required")
        @Size(min = 5, max = 300, message = "Suspension reason must be between 5 and 300 characters")
        String reason
) {
}
