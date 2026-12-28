package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.model.AdminAuditLog;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Dynamic paginated query contract for {@link AdminAuditLog} records.
 */
public interface AdminAuditLogQueryRepository {

    Page<AdminAuditLog> findLogsForAdmin(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            Instant from,
            Instant to,
            Pageable pageable
    );
}
