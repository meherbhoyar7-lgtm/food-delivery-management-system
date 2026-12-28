package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.model.AdminAuditLog;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

/**
 * Safe administrative audit trail entry projection.
 */
@Schema(description = "Administrative security audit log entry")
public record AdminAuditLogResponse(
        String id,
        String adminUserId,
        AdminAuditActionType actionType,
        String targetEntity,
        String targetEntityId,
        Instant timestamp,
        boolean success,
        String summary,
        Map<String, String> metadata
) {

    public static AdminAuditLogResponse from(AdminAuditLog logEntry) {
        return new AdminAuditLogResponse(
                logEntry.getId(),
                logEntry.getAdminUserId(),
                logEntry.getActionType(),
                logEntry.getTargetEntity(),
                logEntry.getTargetEntityId(),
                logEntry.getTimestamp(),
                logEntry.isSuccess(),
                logEntry.getSummary(),
                logEntry.getMetadata()
        );
    }
}
