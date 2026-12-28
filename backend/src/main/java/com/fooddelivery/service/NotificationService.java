package com.fooddelivery.service;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.response.NotificationResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UnreadNotificationCountResponse;
import java.util.Optional;

/**
 * Service contract managing persistent user notifications, strict recipient isolation, and deduplicated creation.
 */
public interface NotificationService {

    Optional<NotificationResponse> createNotificationIdempotent(
            String recipientUserId,
            Role recipientRole,
            NotificationType type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String dedupKey
    );

    PagedResponse<NotificationResponse> getMyNotifications(
            String userId,
            Boolean read,
            NotificationType type,
            int page,
            int size
    );

    UnreadNotificationCountResponse getUnreadCount(String userId);

    NotificationResponse markAsRead(String userId, String notificationId);

    long markAllAsRead(String userId);

    void deleteNotification(String userId, String notificationId);
}
