package com.fooddelivery.domain.model;

import java.time.Instant;
import java.util.Objects;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Processed Razorpay webhook event marker stored in {@code webhook_events} for idempotent deduplication.
 */
@Document(collection = "webhook_events")
public class WebhookEvent extends BaseDocument {

    @Indexed(unique = true)
    private String eventId;

    @Indexed
    private String eventType;

    private String razorpayOrderId;

    private String razorpayPaymentId;

    private String razorpayRefundId;

    private Instant processedAt;

    protected WebhookEvent() {
    }

    private WebhookEvent(
            String eventId,
            String eventType,
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpayRefundId,
            Instant processedAt
    ) {
        this.eventId = Objects.requireNonNull(eventId, "eventId must not be null");
        this.eventType = Objects.requireNonNull(eventType, "eventType must not be null");
        this.razorpayOrderId = razorpayOrderId;
        this.razorpayPaymentId = razorpayPaymentId;
        this.razorpayRefundId = razorpayRefundId;
        this.processedAt = Objects.requireNonNull(processedAt, "processedAt must not be null");
    }

    public static WebhookEvent processed(
            String eventId,
            String eventType,
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpayRefundId,
            Instant processedAt
    ) {
        return new WebhookEvent(
                eventId,
                eventType,
                razorpayOrderId,
                razorpayPaymentId,
                razorpayRefundId,
                processedAt
        );
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayPaymentId() {
        return razorpayPaymentId;
    }

    public String getRazorpayRefundId() {
        return razorpayRefundId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
