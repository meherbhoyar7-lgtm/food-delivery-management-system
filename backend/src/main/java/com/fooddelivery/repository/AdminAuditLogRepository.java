package com.fooddelivery.repository;

import com.fooddelivery.domain.model.AdminAuditLog;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link AdminAuditLog} records.
 */
public interface AdminAuditLogRepository extends MongoRepository<AdminAuditLog, String>, AdminAuditLogQueryRepository {
}
