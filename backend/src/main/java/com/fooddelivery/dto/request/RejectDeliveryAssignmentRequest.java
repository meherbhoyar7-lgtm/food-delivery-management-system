package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload when an assigned delivery partner rejects an assignment.
 */
@Schema(description = "Delivery assignment rejection request")
public record RejectDeliveryAssignmentRequest(
        @Schema(description = "Reason for rejecting the delivery assignment", example = "Vehicle breakdown")
        @NotBlank(message = "Rejection reason is required")
        @Size(min = 3, max = 300, message = "Rejection reason must be between 3 and 300 characters")
        String reason
) {
}
