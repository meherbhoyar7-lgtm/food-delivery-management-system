package com.fooddelivery.repository;

import com.fooddelivery.domain.model.WebhookEvent;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB Atlas repository tracking processed Razorpay webhook event IDs.
 */
public interface WebhookEventRepository extends MongoRepository<WebhookEvent, String> {

    Optional<WebhookEvent> findByEventId(String eventId);
}
