package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Administrative request to safely activate or deactivate a user account without breaking audit history.
 */
@Schema(description = "Admin user activation/deactivation request")
public record AdminUpdateUserStatusRequest(
        @Schema(description = "Desired active state for the user account", example = "false")
        @NotNull(message = "Active status flag is required")
        Boolean active,

        @Schema(description = "Optional non-sensitive administrative reason recorded in the audit log", example = "Account deactivated following policy review")
        @Size(max = 300, message = "Reason must not exceed 300 characters")
        String reason
) {
}
