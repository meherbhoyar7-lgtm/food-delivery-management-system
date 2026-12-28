package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Checkout payload containing only validated delivery destination, optional customer notes,
 * and an optional duplicate-submission idempotency key.
 * All item IDs, quantities, prices, and totals are sourced from MongoDB on the server.
 */
@Schema(description = "Order checkout request")
public record PlaceOrderRequest(
        @Schema(description = "Validated delivery address")
        @NotNull(message = "Delivery address is required")
        @Valid
        DeliveryAddressRequest deliveryAddress,

        @Schema(description = "Optional delivery or kitchen notes", example = "Leave at reception desk")
        @Size(max = 500, message = "Customer notes must not exceed 500 characters")
        String customerNotes,

        @Schema(description = "Optional client idempotency key to prevent duplicate checkout retries", example = "chk-982341-01")
        @Size(max = 100, message = "Idempotency key must not exceed 100 characters")
        String idempotencyKey
) {
}
