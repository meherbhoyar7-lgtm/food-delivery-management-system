package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Top-ordered dish statistics computed from non-cancelled/non-rejected order item snapshots.
 */
@Schema(description = "Popular food item analytics entry")
public record PopularFoodItemStatsResponse(
        String foodItemId,
        String foodItemName,
        String category,
        boolean vegetarian,
        long totalQuantityOrdered,
        long orderLineCount,
        BigDecimal grossItemRevenue
) {
}
