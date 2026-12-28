package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.Role;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent user-scoped notification stored in {@code notifications}.
 * Supports idempotent event deduplication via sparse unique {@code dedupKey}.
 */
@Document(collection = "notifications")
@CompoundIndex(name = "idx_notifications_recipient_created", def = "{'recipientUserId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_notifications_recipient_read_created", def = "{'recipientUserId': 1, 'read': 1, 'createdAt': -1}")
public class Notification extends BaseDocument {

    private static final int MAX_TITLE_LENGTH = 160;
    private static final int MAX_MESSAGE_LENGTH = 500;

    @Indexed
    private String recipientUserId;

    private Role recipientRole;

    private NotificationType type;

    private String title;

    private String message;

    private String relatedEntityType;

    private String relatedEntityId;

    @Indexed(unique = true, sparse = true)
    private String dedupKey;

    private boolean read;

    private Instant readAt;

    protected Notification() {
    }

    private Notification(
            String recipientUserId,
            Role recipientRole,
            NotificationType type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String dedupKey
    ) {
        this.recipientUserId = Objects.requireNonNull(recipientUserId, "recipientUserId must not be null").trim();
        this.recipientRole = Objects.requireNonNull(recipientRole, "recipientRole must not be null");
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.title = sanitize(title, MAX_TITLE_LENGTH);
        this.message = sanitize(message, MAX_MESSAGE_LENGTH);
        this.relatedEntityType = relatedEntityType != null && !relatedEntityType.isBlank()
                ? relatedEntityType.trim().toUpperCase(Locale.ROOT)
                : null;
        this.relatedEntityId = relatedEntityId != null && !relatedEntityId.isBlank()
                ? relatedEntityId.trim()
                : null;
        this.dedupKey = dedupKey != null && !dedupKey.isBlank() ? dedupKey.trim() : null;
        this.read = false;
    }

    public static Notification create(
            String recipientUserId,
            Role recipientRole,
            NotificationType type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String dedupKey
    ) {
        return new Notification(
                recipientUserId,
                recipientRole,
                type,
                title,
                message,
                relatedEntityType,
                relatedEntityId,
                dedupKey
        );
    }

    public boolean isOwnedBy(String candidateUserId) {
        return recipientUserId != null && recipientUserId.equals(candidateUserId);
    }

    public void markAsRead(Instant readAt) {
        if (!this.read) {
            this.read = true;
            this.readAt = readAt != null ? readAt : Instant.now();
        }
    }

    private static String sanitize(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String normalized = raw.replaceAll("[\\r\\n\\t]+", " ").trim();
        return normalized.length() > maxLen ? normalized.substring(0, maxLen) : normalized;
    }

    public String getRecipientUserId() {
        return recipientUserId;
    }

    public Role getRecipientRole() {
        return recipientRole;
    }

    public NotificationType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public String getRelatedEntityType() {
        return relatedEntityType;
    }

    public String getRelatedEntityId() {
        return relatedEntityId;
    }

    public String getDedupKey() {
        return dedupKey;
    }

    public boolean isRead() {
        return read;
    }

    public Instant getReadAt() {
        return readAt;
    }
}
