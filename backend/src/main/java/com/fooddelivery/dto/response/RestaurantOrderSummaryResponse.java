package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Aggregated real-time order metrics and revenue summary for a restaurant owner's kitchens.
 */
@Schema(description = "Restaurant operational order summary response")
public record RestaurantOrderSummaryResponse(
        @Schema(description = "Scoped restaurant ID if filtered, otherwise null across all owned kitchens")
        String restaurantId,
        long totalOrders,
        long incomingCount,
        long acceptedCount,
        long preparingCount,
        long readyForPickupCount,
        long outForDeliveryCount,
        long activeCount,
        long deliveredCount,
        long rejectedCount,
        long cancelledCount,
        @Schema(description = "Net revenue from DELIVERED orders after confirmed refunds", example = "2450.00")
        BigDecimal completedRevenue,
        @Schema(description = "ISO currency code", example = "INR")
        String currency
) {
}
