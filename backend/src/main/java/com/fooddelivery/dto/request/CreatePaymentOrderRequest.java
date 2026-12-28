package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Request payload to initiate a Razorpay payment order for an existing unpaid CraveRoute order.
 * Amount and currency are always derived from the authoritative saved order on the server.
 */
@Schema(description = "Create Razorpay payment order request")
public record CreatePaymentOrderRequest(
        @Schema(description = "MongoDB ObjectId of the placed order to pay for", example = "675320ab9c8412f1a8901234")
        @NotBlank(message = "Order ID is required")
        String orderId
) {
}
