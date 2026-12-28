package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.model.Payment;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed dynamic filter queries for {@link Payment} documents.
 */
@Repository
public class PaymentQueryRepositoryImpl implements PaymentQueryRepository {

    private final MongoTemplate mongoTemplate;

    public PaymentQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Payment> findPaymentsForAdmin(
            PaymentLifecycleStatus status,
            String orderId,
            String customerId,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        if (status != null) {
            filters.add(Criteria.where("status").is(status));
        }
        if (orderId != null && !orderId.isBlank()) {
            filters.add(Criteria.where("orderId").is(orderId.trim()));
        }
        if (customerId != null && !customerId.isBlank()) {
            filters.add(Criteria.where("customerId").is(customerId.trim()));
        }

        Query query = filters.isEmpty()
                ? new Query().with(pageable)
                : new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);

        List<Payment> content = mongoTemplate.find(query, Payment.class);
        return PageableExecutionUtils.getPage(
                content,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Payment.class)
        );
    }
}
