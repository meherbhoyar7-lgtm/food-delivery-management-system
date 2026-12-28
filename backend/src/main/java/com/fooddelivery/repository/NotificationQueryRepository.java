package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.model.Notification;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Dynamic query and bulk read-status update contract for {@link Notification}.
 */
public interface NotificationQueryRepository {

    Page<Notification> findNotificationsForRecipient(
            String recipientUserId,
            Boolean read,
            NotificationType type,
            Pageable pageable
    );

    long markAllAsReadForRecipient(String recipientUserId, Instant readAt);
}
