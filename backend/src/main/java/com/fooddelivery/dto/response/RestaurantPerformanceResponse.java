package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Restaurant order fulfillment and gross order value performance summary.
 */
@Schema(description = "Restaurant performance summary")
public record RestaurantPerformanceResponse(
        String restaurantId,
        String restaurantName,
        Boolean active,
        Boolean adminSuspended,
        Double averageRating,
        long totalOrders,
        long deliveredOrders,
        long cancelledOrRejectedOrders,
        BigDecimal grossOrderValue,
        BigDecimal deliveredOrderValue,
        BigDecimal fulfillmentRatePercent
) {
}
