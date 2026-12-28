package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Administrative request to safely activate or deactivate a restaurant profile.
 */
@Schema(description = "Admin restaurant activation status update request")
public record AdminUpdateRestaurantStatusRequest(
        @Schema(description = "Whether the restaurant profile is active", example = "false")
        @NotNull(message = "Active flag is required")
        Boolean active,

        @Schema(description = "Optional order-acceptance override when activating (ignored if adminSuspended)", example = "false")
        Boolean acceptingOrders,

        @Schema(description = "Optional administrative audit reason", example = "Deactivated per owner offboarding request")
        @Size(max = 300, message = "Reason must not exceed 300 characters")
        String reason
) {
}
