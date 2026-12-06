package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response returned upon successful registration or login containing a signed JWT and safe user profile.
 */
@Schema(description = "Authentication response containing Bearer JWT and safe user info")
public record AuthResponse(
        @Schema(description = "Signed JWT access token")
        String token,
        @Schema(description = "Token scheme", example = "Bearer")
        String tokenType,
        @Schema(description = "Token validity duration in milliseconds", example = "86400000")
        long expiresInMs,
        @Schema(description = "Authenticated user details")
        UserResponse user
) {
}
