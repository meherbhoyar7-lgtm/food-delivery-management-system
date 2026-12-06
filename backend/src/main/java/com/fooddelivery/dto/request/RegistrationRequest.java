package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for public customer registration.
 * Role is intentionally omitted and always assigned server-side as {@code CUSTOMER}.
 */
@Schema(description = "Public customer registration request")
public record RegistrationRequest(
        @Schema(description = "User full name", example = "Aarav Sharma")
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @Schema(description = "Unique email address", example = "aarav@example.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @Schema(description = "Account password (8-72 characters)", example = "StrongPass#2026")
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        @Schema(description = "Contact phone number", example = "+91 9876543210")
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9\\s-]{7,20}$", message = "Phone number format is invalid")
        String phoneNumber
) {
}
