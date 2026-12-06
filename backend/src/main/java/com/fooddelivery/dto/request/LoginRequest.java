package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for credential-based user authentication.
 */
@Schema(description = "User login credentials")
public record LoginRequest(
        @Schema(description = "Registered email address", example = "aarav@example.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid address")
        String email,

        @Schema(description = "Account password", example = "StrongPass#2026")
        @NotBlank(message = "Password is required")
        String password
) {
}
