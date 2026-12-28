package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.Notification;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Public-safe representation of an in-app {@link Notification}.
 */
@Schema(description = "User notification response")
public record NotificationResponse(
        String id,
        String recipientUserId,
        Role recipientRole,
        NotificationType type,
        String title,
        String message,
        String relatedEntityType,
        String relatedEntityId,
        boolean read,
        Instant readAt,
        Instant createdAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getRecipientUserId(),
                notification.getRecipientRole(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getRelatedEntityType(),
                notification.getRelatedEntityId(),
                notification.isRead(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}
