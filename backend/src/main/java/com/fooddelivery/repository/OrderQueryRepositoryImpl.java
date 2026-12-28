package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.model.Order;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed query implementation for paginated restaurant and admin order views.
 */
@Repository
public class OrderQueryRepositoryImpl implements OrderQueryRepository {

    private final MongoTemplate mongoTemplate;

    public OrderQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Order> findOrdersForRestaurants(
            Collection<String> restaurantIds,
            OrderStatus status,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    ) {
        return findOrdersForRestaurantsByStatuses(
                restaurantIds,
                status != null ? List.of(status) : null,
                orderNumberPrefix,
                trieMatchedOrderIds,
                pageable
        );
    }

    @Override
    public Page<Order> findOrdersForRestaurantsByStatuses(
            Collection<String> restaurantIds,
            Collection<OrderStatus> statuses,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    ) {
        if (restaurantIds == null || restaurantIds.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("restaurantId").in(restaurantIds));

        if (statuses != null && !statuses.isEmpty()) {
            filters.add(Criteria.where("orderStatus").in(statuses));
        }

        applyOrderNumberPrefixFilter(filters, orderNumberPrefix, trieMatchedOrderIds);
        return executePagedQuery(filters, pageable);
    }

    @Override
    public List<Order> findOrderSummariesForRestaurants(Collection<String> restaurantIds) {
        if (restaurantIds == null || restaurantIds.isEmpty()) {
            return List.of();
        }
        Query query = new Query(Criteria.where("restaurantId").in(restaurantIds));
        query.fields()
                .include("orderStatus")
                .include("grandTotal")
                .include("refundedAmount")
                .include("currency");
        return mongoTemplate.find(query, Order.class);
    }

    @Override
    public Page<Order> findOrdersForAdmin(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    ) {
        return findOrdersForAdmin(
                status, restaurantId, customerId, orderNumberPrefix, null, null, trieMatchedOrderIds, pageable
        );
    }

    @Override
    public Page<Order> findOrdersForAdmin(
            OrderStatus status,
            String restaurantId,
            String customerId,
            String orderQuery,
            Instant from,
            Instant to,
            Collection<String> trieMatchedOrderIds,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();

        if (status != null) {
            filters.add(Criteria.where("orderStatus").is(status));
        }
        if (restaurantId != null && !restaurantId.isBlank()) {
            filters.add(Criteria.where("restaurantId").is(restaurantId.trim()));
        }
        if (customerId != null && !customerId.isBlank()) {
            filters.add(Criteria.where("customerId").is(customerId.trim()));
        }
        if (from != null && to != null) {
            filters.add(Criteria.where("createdAt").gte(from).lte(to));
        } else if (from != null) {
            filters.add(Criteria.where("createdAt").gte(from));
        } else if (to != null) {
            filters.add(Criteria.where("createdAt").lte(to));
        }

        if (orderQuery != null && !orderQuery.isBlank()) {
            String trimmed = orderQuery.trim();
            if (ObjectId.isValid(trimmed)) {
                filters.add(new Criteria().orOperator(
                        Criteria.where("_id").is(trimmed),
                        Criteria.where("orderNumber").regex("^" + Pattern.quote(trimmed), "i")
                ));
            } else {
                applyOrderNumberPrefixFilter(filters, trimmed, trieMatchedOrderIds);
            }
        }

        return executePagedQuery(filters, pageable);
    }

    @Override
    public List<OrderNumberSummary> findOrderNumberSummariesForTrie(int maxRecords) {
        if (maxRecords <= 0) {
            return List.of();
        }
        Query query = new Query()
                .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .limit(maxRecords);
        query.fields().include("_id").include("orderNumber");
        List<Order> projected = mongoTemplate.find(query, Order.class);
        List<OrderNumberSummary> summaries = new ArrayList<>(projected.size());
        for (Order order : projected) {
            if (order != null && order.getId() != null && order.getOrderNumber() != null) {
                summaries.add(new OrderNumberSummary(order.getId(), order.getOrderNumber()));
            }
        }
        return summaries;
    }

    private void applyOrderNumberPrefixFilter(
            List<Criteria> filters,
            String orderNumberPrefix,
            Collection<String> trieMatchedOrderIds
    ) {
        if (orderNumberPrefix == null || orderNumberPrefix.isBlank()) {
            return;
        }
        String prefixRegex = "^" + Pattern.quote(orderNumberPrefix.trim());
        Criteria regexCriteria = Criteria.where("orderNumber").regex(prefixRegex, "i");
        if (trieMatchedOrderIds != null && !trieMatchedOrderIds.isEmpty()) {
            filters.add(new Criteria().orOperator(
                    Criteria.where("_id").in(trieMatchedOrderIds),
                    regexCriteria
            ));
        } else {
            filters.add(regexCriteria);
        }
    }

    private Page<Order> executePagedQuery(List<Criteria> filters, Pageable pageable) {
        Query query = filters.isEmpty()
                ? new Query().with(pageable)
                : new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);

        List<Order> results = mongoTemplate.find(query, Order.class);
        return PageableExecutionUtils.getPage(
                results,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Order.class)
        );
    }
}
