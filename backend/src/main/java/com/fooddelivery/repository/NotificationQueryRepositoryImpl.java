package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.model.Notification;
import com.mongodb.client.result.UpdateResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

/**
 * {@link MongoTemplate}-backed paginated queries and atomic bulk read updates for {@link Notification}.
 */
@Repository
public class NotificationQueryRepositoryImpl implements NotificationQueryRepository {

    private final MongoTemplate mongoTemplate;

    public NotificationQueryRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<Notification> findNotificationsForRecipient(
            String recipientUserId,
            Boolean read,
            NotificationType type,
            Pageable pageable
    ) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("recipientUserId").is(recipientUserId));
        if (read != null) {
            filters.add(Criteria.where("read").is(read));
        }
        if (type != null) {
            filters.add(Criteria.where("type").is(type));
        }

        Query query = new Query(new Criteria().andOperator(filters.toArray(new Criteria[0]))).with(pageable);
        List<Notification> content = mongoTemplate.find(query, Notification.class);
        return PageableExecutionUtils.getPage(
                content,
                pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Notification.class)
        );
    }

    @Override
    public long markAllAsReadForRecipient(String recipientUserId, Instant readAt) {
        Query query = new Query(new Criteria().andOperator(
                Criteria.where("recipientUserId").is(recipientUserId),
                Criteria.where("read").is(false)
        ));
        Update update = new Update()
                .set("read", true)
                .set("readAt", readAt != null ? readAt : Instant.now());
        UpdateResult result = mongoTemplate.updateMulti(query, update, Notification.class);
        return result.getModifiedCount();
    }
}
