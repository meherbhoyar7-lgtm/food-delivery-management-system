package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Admin request to assign an eligible order to a specific partner or trigger automated dispatch.
 */
@Schema(description = "Admin delivery assignment creation request")
public record ManualDeliveryAssignmentRequest(
        @Schema(description = "MongoDB ObjectId of the ready order", example = "675320ab9c8412f1a8901234")
        @NotBlank(message = "Order ID is required")
        String orderId,

        @Schema(description = "Optional MongoDB ObjectId of the target delivery partner (omit for auto-selection)", example = "675320ab9c8412f1a8905678")
        String partnerId,

        @Schema(description = "Optional assignment audit note", example = "Manual priority dispatch")
        @Size(max = 300, message = "Note must not exceed 300 characters")
        String note
) {
}
