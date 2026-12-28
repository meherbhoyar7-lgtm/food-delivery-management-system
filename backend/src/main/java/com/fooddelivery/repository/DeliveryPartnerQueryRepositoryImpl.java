package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.model.DeliveryPartner;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed atomic partner reservation, release, and filtered admin queries.
 */
@Repository
public class DeliveryPartnerQueryRepositoryImpl implements DeliveryPartnerQueryRepository {

    private final MongoTemplate mongoTemplate;

    public DeliveryPartnerQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Optional<DeliveryPartner> atomicallyReserveIfAvailable(
            String partnerId,
            String orderId,
            Instant assignedAt
    ) {
        Query query = new Query(new Criteria().andOperator(
                Criteria.where("_id").is(partnerId),
                Criteria.where("profileStatus").is(DeliveryPartnerProfileStatus.ACTIVE),
                Criteria.where("availabilityStatus").is(DeliveryAvailabilityStatus.AVAILABLE),
                Criteria.where("currentAssignedOrderId").isNull()
        ));

        Update update = new Update()
                .set("availabilityStatus", DeliveryAvailabilityStatus.BUSY)
                .set("currentAssignedOrderId", orderId)
                .set("lastAssignedAt", assignedAt)
                .set("updatedAt", assignedAt);

        DeliveryPartner reserved = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                DeliveryPartner.class
        );
        return Optional.ofNullable(reserved);
    }

    @Override
    public Optional<DeliveryPartner> atomicallyReleasePartner(
            String partnerId,
            String expectedOrderId,
            Instant releasedAt,
            boolean incrementCompletedCount
    ) {
        // Restore AVAILABLE when partner remains ACTIVE
        Query activeQuery = new Query(new Criteria().andOperator(
                Criteria.where("_id").is(partnerId),
                Criteria.where("currentAssignedOrderId").is(expectedOrderId),
                Criteria.where("profileStatus").is(DeliveryPartnerProfileStatus.ACTIVE)
        ));
        Update activeUpdate = new Update()
                .set("availabilityStatus", DeliveryAvailabilityStatus.AVAILABLE)
                .set("currentAssignedOrderId", null)
                .set("updatedAt", releasedAt);
        if (incrementCompletedCount) {
            activeUpdate.inc("totalDeliveriesCompleted", 1L);
        }

        DeliveryPartner updated = mongoTemplate.findAndModify(
                activeQuery,
                activeUpdate,
                FindAndModifyOptions.options().returnNew(true),
                DeliveryPartner.class
        );
        if (updated != null) {
            return Optional.of(updated);
        }

        // If partner was suspended or deactivated mid-delivery, force OFFLINE instead of AVAILABLE
        Query nonActiveQuery = new Query(new Criteria().andOperator(
                Criteria.where("_id").is(partnerId),
                Criteria.where("currentAssignedOrderId").is(expectedOrderId)
        ));
        Update nonActiveUpdate = new Update()
                .set("availabilityStatus", DeliveryAvailabilityStatus.OFFLINE)
                .set("currentAssignedOrderId", null)
                .set("updatedAt", releasedAt);
        if (incrementCompletedCount) {
            nonActiveUpdate.inc("totalDeliveriesCompleted", 1L);
        }

        return Optional.ofNullable(mongoTemplate.findAndModify(
                nonActiveQuery,
                nonActiveUpdate,
                FindAndModifyOptions.options().returnNew(true),
                DeliveryPartner.class
        ));
    }

    @Override
    public Page<DeliveryPartner> findPartnersForAdmin(
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            Pageable pageable
    ) {
        return findPartnersForAdmin(null, profileStatus, availabilityStatus, pageable);
    }

    @Override
    public Page<DeliveryPartner> findPartnersForAdmin(
            String keyword,
            DeliveryPartnerProfileStatus profileStatus,
            DeliveryAvailabilityStatus availabilityStatus,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String quoted = Pattern.quote(keyword.trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("fullName").regex(quoted, "i"),
                    Criteria.where("phoneNumber").regex(quoted, "i"),
                    Criteria.where("vehicleNumber").regex(quoted, "i"),
                    Criteria.where("serviceCity").regex(quoted, "i"),
                    Criteria.where("userId").is(keyword.trim())
            ));
        }
        if (profileStatus != null) {
            filters.add(Criteria.where("profileStatus").is(profileStatus));
        }
        if (availabilityStatus != null) {
            filters.add(Criteria.where("availabilityStatus").is(availabilityStatus));
        }

        Query query = filters.isEmpty()
                ? new Query().with(pageable)
                : new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);

        List<DeliveryPartner> content = mongoTemplate.find(query, DeliveryPartner.class);
        return PageableExecutionUtils.getPage(
                content,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), DeliveryPartner.class)
        );
    }
}
