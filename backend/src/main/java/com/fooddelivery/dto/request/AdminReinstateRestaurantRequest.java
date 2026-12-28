package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * Administrative reinstatement payload lifting a restaurant suspension.
 */
@Schema(description = "Admin restaurant reinstatement request")
public record AdminReinstateRestaurantRequest(
        @Schema(description = "Whether to immediately allow acceptingOrders upon reinstatement (defaults to false)", example = "true")
        Boolean acceptingOrders,

        @Schema(description = "Optional reinstatement note recorded in the audit log", example = "Inspection passed and documentation verified")
        @Size(max = 300, message = "Note must not exceed 300 characters")
        String reason
) {
}
