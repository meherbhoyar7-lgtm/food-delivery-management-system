package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.model.AdminAuditLog;
import com.fooddelivery.dto.response.AdminAuditLogResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.repository.AdminAuditLogRepository;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.time.Instant;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Persists and queries sanitized administrative governance audit events.
 */
@Service
public class AdminAuditServiceImpl implements AdminAuditService {

    private final AdminAuditLogRepository auditLogRepository;

    public AdminAuditServiceImpl(AdminAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public void recordAction(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            boolean success,
            String summary,
            Map<String, String> metadata
    ) {
        String effectiveAdminId = (adminUserId != null && !adminUserId.isBlank()) ? adminUserId.trim() : "SYSTEM";
        AdminAuditLog entry = AdminAuditLog.record(
                effectiveAdminId,
                actionType,
                targetEntity,
                targetEntityId,
                success,
                summary,
                metadata,
                Instant.now()
        );
        auditLogRepository.save(entry);
    }

    @Override
    public PagedResponse<AdminAuditLogResponse> getAuditLogs(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            Instant from,
            Instant to,
            int page,
            int size
    ) {
        if (adminUserId != null && !adminUserId.isBlank()) {
            ObjectIdValidator.validate(adminUserId.trim(), "admin user");
        }
        if (targetEntityId != null && !targetEntityId.isBlank()) {
            ObjectIdValidator.validate(targetEntityId.trim(), "target entity");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidRequestException("'from' timestamp must not be after 'to' timestamp.");
        }

        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "timestamp")
        );
        Page<AdminAuditLog> result = auditLogRepository.findLogsForAdmin(
                adminUserId, actionType, targetEntity, targetEntityId, from, to, pageable
        );
        return PagedResponse.from(result.map(AdminAuditLogResponse::from));
    }
}
