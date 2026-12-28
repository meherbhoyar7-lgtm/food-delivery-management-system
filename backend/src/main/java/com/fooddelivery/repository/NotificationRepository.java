package com.fooddelivery.repository;

import com.fooddelivery.domain.model.Notification;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas persistence repository for {@link Notification} records.
 */
public interface NotificationRepository extends MongoRepository<Notification, String>, NotificationQueryRepository {

    long countByRecipientUserIdAndReadFalse(String recipientUserId);

    boolean existsByDedupKey(String dedupKey);
}
