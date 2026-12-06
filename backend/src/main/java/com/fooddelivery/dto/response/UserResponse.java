package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Public-safe representation of a {@link User}. Never includes password hashes.
 */
@Schema(description = "Safe user profile representation")
public record UserResponse(
        @Schema(description = "Unique user identifier")
        String id,
        @Schema(description = "User full name", example = "Aarav Sharma")
        String fullName,
        @Schema(description = "Normalized email address", example = "aarav@example.com")
        String email,
        @Schema(description = "Contact phone number", example = "+91 9876543210")
        String phoneNumber,
        @Schema(description = "Assigned system role", example = "CUSTOMER")
        Role role,
        @Schema(description = "Whether the account is active", example = "true")
        boolean active,
        @Schema(description = "Account creation timestamp (UTC)")
        Instant createdAt,
        @Schema(description = "Last update timestamp (UTC)")
        Instant updatedAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
