package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistent security audit log for administrative governance mutations.
 * Never persists credentials, passwords, tokens, or payment secrets.
 */
@Document(collection = "admin_audit_logs")
@CompoundIndex(name = "idx_audit_entity_target_time", def = "{'targetEntity': 1, 'targetEntityId': 1, 'timestamp': -1}")
@CompoundIndex(name = "idx_audit_action_time", def = "{'actionType': 1, 'timestamp': -1}")
public class AdminAuditLog {

    private static final int MAX_SUMMARY_LENGTH = 300;
    private static final int MAX_METADATA_VALUE_LENGTH = 160;

    @Id
    private String id;

    @Indexed
    private String adminUserId;

    @Indexed
    private AdminAuditActionType actionType;

    private String targetEntity;

    @Indexed
    private String targetEntityId;

    @Indexed
    private Instant timestamp;

    private boolean success;

    private String summary;

    private Map<String, String> metadata = new LinkedHashMap<>();

    protected AdminAuditLog() {
    }

    private AdminAuditLog(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            Instant timestamp,
            boolean success,
            String summary,
            Map<String, String> metadata
    ) {
        this.adminUserId = Objects.requireNonNull(adminUserId, "adminUserId must not be null");
        this.actionType = Objects.requireNonNull(actionType, "actionType must not be null");
        this.targetEntity = Objects.requireNonNull(targetEntity, "targetEntity must not be null").trim().toUpperCase(Locale.ROOT);
        this.targetEntityId = targetEntityId != null ? targetEntityId.trim() : null;
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp must not be null");
        this.success = success;
        this.summary = sanitize(summary, MAX_SUMMARY_LENGTH);
        this.metadata = sanitizeMetadata(metadata);
    }

    public static AdminAuditLog record(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            boolean success,
            String summary,
            Map<String, String> metadata,
            Instant timestamp
    ) {
        return new AdminAuditLog(
                adminUserId, actionType, targetEntity, targetEntityId, timestamp, success, summary, metadata
        );
    }

    private static Map<String, String> sanitizeMetadata(Map<String, String> raw) {
        if (raw == null || raw.isEmpty()) {
            return new LinkedHashMap<>();
        }
        Map<String, String> clean = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.isBlank() || isSensitiveKey(key)) {
                continue;
            }
            String val = sanitize(entry.getValue(), MAX_METADATA_VALUE_LENGTH);
            if (val != null) {
                clean.put(key.trim(), val);
            }
        }
        return clean;
    }

    private static boolean isSensitiveKey(String key) {
        String lower = key.toLowerCase(Locale.ROOT);
        return lower.contains("password")
                || lower.contains("secret")
                || lower.contains("token")
                || lower.contains("jwt")
                || lower.contains("signature")
                || lower.contains("authorization");
    }

    private static String sanitize(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    public String getId() {
        return id;
    }

    public String getAdminUserId() {
        return adminUserId;
    }

    public AdminAuditActionType getActionType() {
        return actionType;
    }

    public String getTargetEntity() {
        return targetEntity;
    }

    public String getTargetEntityId() {
        return targetEntityId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getSummary() {
        return summary;
    }

    public Map<String, String> getMetadata() {
        return Collections.unmodifiableMap(metadata);
    }
}
