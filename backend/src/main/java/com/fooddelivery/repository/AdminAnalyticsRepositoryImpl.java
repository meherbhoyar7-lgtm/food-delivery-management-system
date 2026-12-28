package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.Payment;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.PopularFoodItemStatsResponse;
import com.mongodb.BasicDBObject;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.DateOperators;
import org.springframework.data.mongodb.core.aggregation.Fields;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * Executes MongoDB aggregation pipelines for administrative metrics without loading collections into memory.
 */
@Repository
public class AdminAnalyticsRepositoryImpl implements AdminAnalyticsRepository {

    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final List<String> VERIFIED_REVENUE_PAYMENT_STATUSES = List.of(
            PaymentLifecycleStatus.CAPTURED.name(),
            PaymentLifecycleStatus.REFUND_PENDING.name(),
            PaymentLifecycleStatus.PARTIALLY_REFUNDED.name(),
            PaymentLifecycleStatus.REFUNDED.name()
    );
    private static final List<String> EXCLUDED_POPULAR_ITEM_ORDER_STATUSES = List.of(
            OrderStatus.CANCELLED.name(),
            OrderStatus.REJECTED.name()
    );

    private final MongoTemplate mongoTemplate;

    public AdminAnalyticsRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public DirectoryCountsAggregate fetchDirectoryCounts() {
        long totalUsers = mongoTemplate.count(new Query(), User.class);
        long activeUsers = mongoTemplate.count(new Query(Criteria.where("active").is(true)), User.class);

        Map<Role, Long> usersByRole = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            usersByRole.put(role, 0L);
        }
        Aggregation roleAgg = Aggregation.newAggregation(
                Aggregation.group("role").count().as("count")
        );
        AggregationResults<Document> roleResults = mongoTemplate.aggregate(roleAgg, User.class, Document.class);
        for (Document doc : roleResults.getMappedResults()) {
            Role role = parseEnum(doc.get("_id"), Role.class);
            if (role != null) {
                usersByRole.put(role, toLong(doc.get("count")));
            }
        }

        long totalRestaurants = mongoTemplate.count(new Query(), Restaurant.class);
        long activeRestaurants = mongoTemplate.count(
                new Query(new Criteria().andOperator(
                        Criteria.where("active").is(true),
                        Criteria.where("adminSuspended").ne(true)
                )),
                Restaurant.class
        );
        long suspendedRestaurants = mongoTemplate.count(
                new Query(Criteria.where("adminSuspended").is(true)),
                Restaurant.class
        );

        long totalDeliveryPartners = mongoTemplate.count(new Query(), DeliveryPartner.class);
        long activeDeliveryPartners = mongoTemplate.count(
                new Query(Criteria.where("profileStatus").is(DeliveryPartnerProfileStatus.ACTIVE)),
                DeliveryPartner.class
        );
        long availableDeliveryPartners = mongoTemplate.count(
                new Query(new Criteria().andOperator(
                        Criteria.where("profileStatus").is(DeliveryPartnerProfileStatus.ACTIVE),
                        Criteria.where("availabilityStatus").is(DeliveryAvailabilityStatus.AVAILABLE)
                )),
                DeliveryPartner.class
        );

        return new DirectoryCountsAggregate(
                totalUsers,
                activeUsers,
                usersByRole,
                totalRestaurants,
                activeRestaurants,
                suspendedRestaurants,
                totalDeliveryPartners,
                activeDeliveryPartners,
                availableDeliveryPartners
        );
    }

    @Override
    public List<OrderStatusBucket> aggregateOrdersByStatus(Instant from, Instant to) {
        List<AggregationOperation> stages = new ArrayList<>();
        addCreatedAtMatch(stages, from, to);
        stages.add(Aggregation.group("orderStatus")
                .count().as("count")
                .sum("grandTotal").as("totalGrandTotal"));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), Order.class, Document.class
        );

        List<OrderStatusBucket> buckets = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            OrderStatus status = parseEnum(doc.get("_id"), OrderStatus.class);
            if (status != null) {
                buckets.add(new OrderStatusBucket(
                        status,
                        toLong(doc.get("count")),
                        toBigDecimal(doc.get("totalGrandTotal"))
                ));
            }
        }
        return buckets;
    }

    @Override
    public List<PaymentStatusBucket> aggregatePaymentsByStatus(Instant from, Instant to) {
        List<AggregationOperation> stages = new ArrayList<>();
        addCreatedAtMatch(stages, from, to);
        stages.add(Aggregation.group("status")
                .count().as("count")
                .sum("amount").as("totalAmount")
                .sum("refundedAmount").as("totalRefundedAmount"));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), Payment.class, Document.class
        );

        List<PaymentStatusBucket> buckets = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            PaymentLifecycleStatus status = parseEnum(doc.get("_id"), PaymentLifecycleStatus.class);
            if (status != null) {
                buckets.add(new PaymentStatusBucket(
                        status,
                        toLong(doc.get("count")),
                        toBigDecimal(doc.get("totalAmount")),
                        toBigDecimal(doc.get("totalRefundedAmount"))
                ));
            }
        }
        return buckets;
    }

    @Override
    public Map<DeliveryAssignmentStatus, Long> aggregateDeliveryAssignmentsByStatus(Instant from, Instant to) {
        List<AggregationOperation> stages = new ArrayList<>();
        addCreatedAtMatch(stages, from, to);
        stages.add(Aggregation.group("status").count().as("count"));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), DeliveryAssignment.class, Document.class
        );

        Map<DeliveryAssignmentStatus, Long> map = new EnumMap<>(DeliveryAssignmentStatus.class);
        for (DeliveryAssignmentStatus status : DeliveryAssignmentStatus.values()) {
            map.put(status, 0L);
        }
        for (Document doc : results.getMappedResults()) {
            DeliveryAssignmentStatus status = parseEnum(doc.get("_id"), DeliveryAssignmentStatus.class);
            if (status != null) {
                map.put(status, toLong(doc.get("count")));
            }
        }
        return map;
    }

    @Override
    public List<DailyOrderBucket> aggregateDailyOrders(Instant from, Instant to) {
        List<AggregationOperation> stages = new ArrayList<>();
        addCreatedAtMatch(stages, from, to);
        stages.add(Aggregation.project("orderStatus", "grandTotal")
                .and(DateOperators.DateToString.dateOf("createdAt")
                        .toString("%Y-%m-%d")
                        .withTimezone(DateOperators.Timezone.valueOf("UTC")))
                .as("date"));
        stages.add(Aggregation.group(Fields.from(
                        Fields.field("date", "date"),
                        Fields.field("orderStatus", "orderStatus")
                ))
                .count().as("count")
                .sum("grandTotal").as("totalGrandTotal"));
        stages.add(Aggregation.sort(Sort.Direction.ASC, "_id.date"));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), Order.class, Document.class
        );

        List<DailyOrderBucket> buckets = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            Document idDoc = doc.get("_id", Document.class);
            if (idDoc == null) {
                continue;
            }
            String date = idDoc.getString("date");
            OrderStatus status = parseEnum(idDoc.get("orderStatus"), OrderStatus.class);
            if (date != null && status != null) {
                buckets.add(new DailyOrderBucket(
                        date,
                        status,
                        toLong(doc.get("count")),
                        toBigDecimal(doc.get("totalGrandTotal"))
                ));
            }
        }
        return buckets;
    }

    @Override
    public List<DailyPaymentBucket> aggregateDailyVerifiedPayments(Instant from, Instant to) {
        List<AggregationOperation> stages = new ArrayList<>();
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("status").in(VERIFIED_REVENUE_PAYMENT_STATUSES));
        Criteria createdAtCriteria = buildCreatedAtCriteria(from, to);
        if (createdAtCriteria != null) {
            criteriaList.add(createdAtCriteria);
        }
        stages.add(Aggregation.match(new Criteria().andOperator(criteriaList.toArray(new Criteria[0]))));
        stages.add(Aggregation.project("status", "amount", "refundedAmount")
                .and(DateOperators.DateToString.dateOf("createdAt")
                        .toString("%Y-%m-%d")
                        .withTimezone(DateOperators.Timezone.valueOf("UTC")))
                .as("date"));
        stages.add(Aggregation.group(Fields.from(
                        Fields.field("date", "date"),
                        Fields.field("status", "status")
                ))
                .sum("amount").as("totalAmount")
                .sum("refundedAmount").as("totalRefundedAmount"));
        stages.add(Aggregation.sort(Sort.Direction.ASC, "_id.date"));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), Payment.class, Document.class
        );

        List<DailyPaymentBucket> buckets = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            Document idDoc = doc.get("_id", Document.class);
            if (idDoc == null) {
                continue;
            }
            String date = idDoc.getString("date");
            PaymentLifecycleStatus status = parseEnum(idDoc.get("status"), PaymentLifecycleStatus.class);
            if (date != null && status != null) {
                buckets.add(new DailyPaymentBucket(
                        date,
                        status,
                        toBigDecimal(doc.get("totalAmount")),
                        toBigDecimal(doc.get("totalRefundedAmount"))
                ));
            }
        }
        return buckets;
    }

    @Override
    public List<PopularFoodItemStatsResponse> aggregatePopularFoodItems(Instant from, Instant to, int limit) {
        List<AggregationOperation> stages = new ArrayList<>();
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("orderStatus").nin(EXCLUDED_POPULAR_ITEM_ORDER_STATUSES));
        Criteria createdAtCriteria = buildCreatedAtCriteria(from, to);
        if (createdAtCriteria != null) {
            criteriaList.add(createdAtCriteria);
        }
        stages.add(Aggregation.match(new Criteria().andOperator(criteriaList.toArray(new Criteria[0]))));
        stages.add(Aggregation.unwind("items"));
        stages.add(Aggregation.group("items.foodItemId")
                .first("items.foodItemName").as("foodItemName")
                .first("items.category").as("category")
                .first("items.vegetarian").as("vegetarian")
                .sum("items.quantity").as("totalQuantityOrdered")
                .count().as("orderLineCount")
                .sum("items.itemSubtotal").as("grossItemRevenue"));
        stages.add(Aggregation.sort(Sort.by(
                Sort.Order.desc("totalQuantityOrdered"),
                Sort.Order.desc("grossItemRevenue")
        )));
        stages.add(Aggregation.limit(limit));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), Order.class, Document.class
        );

        List<PopularFoodItemStatsResponse> items = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            String foodItemId = doc.getString("_id");
            if (foodItemId == null) {
                continue;
            }
            items.add(new PopularFoodItemStatsResponse(
                    foodItemId,
                    doc.getString("foodItemName"),
                    doc.getString("category"),
                    Boolean.TRUE.equals(doc.getBoolean("vegetarian")),
                    toLong(doc.get("totalQuantityOrdered")),
                    toLong(doc.get("orderLineCount")),
                    toBigDecimal(doc.get("grossItemRevenue"))
            ));
        }
        return items;
    }

    @Override
    public List<RestaurantOrderAggregate> aggregateTopRestaurants(Instant from, Instant to, int limit) {
        List<AggregationOperation> stages = new ArrayList<>();
        addCreatedAtMatch(stages, from, to);
        stages.add(Aggregation.group(Fields.from(
                        Fields.field("restaurantId", "restaurantId"),
                        Fields.field("orderStatus", "orderStatus")
                ))
                .first("restaurantName").as("restaurantName")
                .count().as("statusCount")
                .sum("grandTotal").as("statusValue"));
        stages.add(Aggregation.group("_id.restaurantId")
                .first("restaurantName").as("restaurantName")
                .sum("statusCount").as("totalOrders")
                .sum("statusValue").as("grossOrderValue")
                .push(new BasicDBObject("status", "$_id.orderStatus")
                        .append("count", "$statusCount")
                        .append("value", "$statusValue"))
                .as("statusBreakdown"));
        stages.add(Aggregation.sort(Sort.by(
                Sort.Order.desc("grossOrderValue"),
                Sort.Order.desc("totalOrders")
        )));
        stages.add(Aggregation.limit(limit));

        AggregationResults<Document> results = mongoTemplate.aggregate(
                Aggregation.newAggregation(stages), Order.class, Document.class
        );

        List<RestaurantOrderAggregate> list = new ArrayList<>();
        for (Document doc : results.getMappedResults()) {
            String restaurantId = doc.getString("_id");
            if (restaurantId == null) {
                continue;
            }
            long deliveredOrders = 0L;
            long cancelledOrRejectedOrders = 0L;
            BigDecimal deliveredOrderValue = ZERO_AMOUNT;

            List<Document> breakdown = doc.getList("statusBreakdown", Document.class);
            if (breakdown != null) {
                for (Document entry : breakdown) {
                    OrderStatus status = parseEnum(entry.get("status"), OrderStatus.class);
                    long count = toLong(entry.get("count"));
                    BigDecimal value = toBigDecimal(entry.get("value"));
                    if (status == OrderStatus.DELIVERED) {
                        deliveredOrders += count;
                        deliveredOrderValue = deliveredOrderValue.add(value).setScale(2, RoundingMode.HALF_UP);
                    } else if (status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED) {
                        cancelledOrRejectedOrders += count;
                    }
                }
            }

            list.add(new RestaurantOrderAggregate(
                    restaurantId,
                    doc.getString("restaurantName"),
                    toLong(doc.get("totalOrders")),
                    deliveredOrders,
                    cancelledOrRejectedOrders,
                    toBigDecimal(doc.get("grossOrderValue")),
                    deliveredOrderValue
            ));
        }
        return list;
    }

    private static void addCreatedAtMatch(List<AggregationOperation> stages, Instant from, Instant to) {
        Criteria createdAt = buildCreatedAtCriteria(from, to);
        if (createdAt != null) {
            stages.add(Aggregation.match(createdAt));
        }
    }

    private static Criteria buildCreatedAtCriteria(Instant from, Instant to) {
        if (from == null && to == null) {
            return null;
        }
        Criteria criteria = Criteria.where("createdAt");
        if (from != null) {
            criteria = criteria.gte(from);
        }
        if (to != null) {
            criteria = criteria.lte(to);
        }
        return criteria;
    }

    private static <E extends Enum<E>> E parseEnum(Object raw, Class<E> enumType) {
        if (raw == null) {
            return null;
        }
        if (enumType.isInstance(raw)) {
            return enumType.cast(raw);
        }
        try {
            return Enum.valueOf(enumType, raw.toString());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static long toLong(Object raw) {
        if (raw instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }

    private static BigDecimal toBigDecimal(Object raw) {
        if (raw == null) {
            return ZERO_AMOUNT;
        }
        if (raw instanceof Decimal128 decimal128) {
            return decimal128.bigDecimalValue().setScale(2, RoundingMode.HALF_UP);
        }
        if (raw instanceof BigDecimal bigDecimal) {
            return bigDecimal.setScale(2, RoundingMode.HALF_UP);
        }
        if (raw instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        }
        return new BigDecimal(raw.toString()).setScale(2, RoundingMode.HALF_UP);
    }
}
