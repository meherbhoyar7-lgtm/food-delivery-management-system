package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Admin request to reassign an unpicked order to another eligible delivery partner.
 */
@Schema(description = "Admin delivery reassignment request")
public record ReassignDeliveryRequest(
        @Schema(description = "Optional target delivery partner ID (omit to select next least-recently-assigned partner)", example = "675320ab9c8412f1a8909999")
        String newPartnerId,

        @Schema(description = "Reason recorded in assignment audit history", example = "Original partner reported flat tire")
        @NotBlank(message = "Reassignment reason is required")
        @Size(min = 3, max = 300, message = "Reason must be between 3 and 300 characters")
        String reason
) {
}
