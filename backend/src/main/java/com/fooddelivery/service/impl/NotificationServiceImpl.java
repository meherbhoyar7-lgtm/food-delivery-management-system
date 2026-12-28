package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.Notification;
import com.fooddelivery.dto.response.NotificationResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UnreadNotificationCountResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.NotificationRepository;
import com.fooddelivery.service.EmailNotificationService;
import com.fooddelivery.service.NotificationService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Implements recipient-isolated in-app notifications with dedup-key idempotency and optional email forwarding.
 */
@Service
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final ObjectProvider<EmailNotificationService> emailServiceProvider;

    public NotificationServiceImpl(NotificationRepository notificationRepository) {
        this(notificationRepository, null);
    }

    @Autowired
    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            ObjectProvider<EmailNotificationService> emailServiceProvider
    ) {
        this.notificationRepository = notificationRepository;
        this.emailServiceProvider = emailServiceProvider;
    }

    @Override
    public Optional<NotificationResponse> createNotificationIdempotent(
            String recipientUserId,
            Role recipientRole,
            NotificationType type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String dedupKey
    ) {
        if (recipientUserId == null || recipientUserId.isBlank() || recipientRole == null || type == null) {
            return Optional.empty();
        }
        String normalizedDedupKey = (dedupKey != null && !dedupKey.isBlank()) ? dedupKey.trim() : null;
        if (normalizedDedupKey != null && notificationRepository.existsByDedupKey(normalizedDedupKey)) {
            return Optional.empty();
        }

        Notification entity = Notification.create(
                recipientUserId,
                recipientRole,
                type,
                title,
                message,
                relatedEntityType,
                relatedEntityId,
                normalizedDedupKey
        );

        Notification saved;
        try {
            saved = notificationRepository.save(entity);
        } catch (DuplicateKeyException ex) {
            return Optional.empty();
        }

        if (emailServiceProvider != null) {
            emailServiceProvider.ifAvailable(sender -> {
                try {
                    sender.dispatchIfEnabled(saved);
                } catch (RuntimeException ex) {
                    log.warn("Optional email dispatch failed for notificationId={} ({})",
                            saved.getId(), ex.getClass().getSimpleName());
                }
            });
        }

        return Optional.of(NotificationResponse.from(saved));
    }

    @Override
    public PagedResponse<NotificationResponse> getMyNotifications(
            String userId,
            Boolean read,
            NotificationType type,
            int page,
            int size
    ) {
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Notification> result = notificationRepository.findNotificationsForRecipient(
                userId, read, type, pageable
        );
        return PagedResponse.from(result.map(NotificationResponse::from));
    }

    @Override
    public UnreadNotificationCountResponse getUnreadCount(String userId) {
        long count = notificationRepository.countByRecipientUserIdAndReadFalse(userId);
        return new UnreadNotificationCountResponse(count);
    }

    @Override
    public NotificationResponse markAsRead(String userId, String notificationId) {
        Notification notification = requireOwnedNotification(userId, notificationId);
        if (notification.isRead()) {
            return NotificationResponse.from(notification);
        }
        notification.markAsRead(Instant.now());
        Notification updated = notificationRepository.save(notification);
        return NotificationResponse.from(updated);
    }

    @Override
    public long markAllAsRead(String userId) {
        return notificationRepository.markAllAsReadForRecipient(userId, Instant.now());
    }

    @Override
    public void deleteNotification(String userId, String notificationId) {
        Notification notification = requireOwnedNotification(userId, notificationId);
        notificationRepository.delete(notification);
    }

    private Notification requireOwnedNotification(String userId, String notificationId) {
        ObjectIdValidator.validate(notificationId, "notification");
        Notification notification = notificationRepository.findById(notificationId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!notification.isOwnedBy(userId)) {
            throw new ForbiddenOperationException("You do not have permission to access this notification.");
        }
        return notification;
    }
}
