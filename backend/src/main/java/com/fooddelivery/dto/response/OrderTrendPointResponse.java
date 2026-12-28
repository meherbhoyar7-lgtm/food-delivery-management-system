package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Daily aggregated order volume, gross order value, verified payment receipts, and net revenue.
 */
@Schema(description = "Daily order and revenue trend point")
public record OrderTrendPointResponse(
        String date,
        long orderCount,
        long deliveredCount,
        long cancelledOrRejectedCount,
        BigDecimal grossOrderValue,
        BigDecimal verifiedPaymentsAmount,
        BigDecimal confirmedRefundsAmount,
        BigDecimal netRevenue
) {
}
