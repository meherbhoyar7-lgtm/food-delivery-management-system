package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Count of unread in-app notifications for the authenticated user.
 */
@Schema(description = "Unread notification count response")
public record UnreadNotificationCountResponse(
        @Schema(description = "Number of unread notifications", example = "3")
        long unreadCount
) {
}
