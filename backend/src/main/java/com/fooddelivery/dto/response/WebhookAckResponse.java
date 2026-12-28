package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Acknowledgment payload returned to Razorpay webhook dispatcher.
 */
@Schema(description = "Webhook acknowledgment response")
public record WebhookAckResponse(
        String status,
        String eventId,
        String eventType,
        boolean processed
) {
}
