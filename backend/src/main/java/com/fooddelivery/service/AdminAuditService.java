package com.fooddelivery.service;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.dto.response.AdminAuditLogResponse;
import com.fooddelivery.dto.response.PagedResponse;
import java.time.Instant;
import java.util.Map;

/**
 * Service contract for recording and querying non-sensitive administrative audit trail events.
 */
public interface AdminAuditService {

    void recordAction(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            boolean success,
            String summary,
            Map<String, String> metadata
    );

    PagedResponse<AdminAuditLogResponse> getAuditLogs(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            Instant from,
            Instant to,
            int page,
            int size
    );
}
