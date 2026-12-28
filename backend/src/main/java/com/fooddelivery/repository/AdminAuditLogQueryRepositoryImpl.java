package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.model.AdminAuditLog;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed filtered audit log query implementation.
 */
@Repository
public class AdminAuditLogQueryRepositoryImpl implements AdminAuditLogQueryRepository {

    private final MongoTemplate mongoTemplate;

    public AdminAuditLogQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<AdminAuditLog> findLogsForAdmin(
            String adminUserId,
            AdminAuditActionType actionType,
            String targetEntity,
            String targetEntityId,
            Instant from,
            Instant to,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        if (adminUserId != null && !adminUserId.isBlank()) {
            filters.add(Criteria.where("adminUserId").is(adminUserId.trim()));
        }
        if (actionType != null) {
            filters.add(Criteria.where("actionType").is(actionType));
        }
        if (targetEntity != null && !targetEntity.isBlank()) {
            filters.add(Criteria.where("targetEntity").is(targetEntity.trim().toUpperCase(Locale.ROOT)));
        }
        if (targetEntityId != null && !targetEntityId.isBlank()) {
            filters.add(Criteria.where("targetEntityId").is(targetEntityId.trim()));
        }
        if (from != null && to != null) {
            filters.add(Criteria.where("timestamp").gte(from).lte(to));
        } else if (from != null) {
            filters.add(Criteria.where("timestamp").gte(from));
        } else if (to != null) {
            filters.add(Criteria.where("timestamp").lte(to));
        }

        Query query = filters.isEmpty()
                ? new Query().with(pageable)
                : new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);

        List<AdminAuditLog> results = mongoTemplate.find(query, AdminAuditLog.class);
        return PageableExecutionUtils.getPage(
                results,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), AdminAuditLog.class)
        );
    }
}
