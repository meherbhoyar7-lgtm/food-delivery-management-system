package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Consolidated administrative inspection payload combining order details, payment history, and active/latest delivery assignment.
 */
@Schema(description = "Comprehensive admin order inspection overview")
public record AdminOrderDetailResponse(
        OrderResponse order,
        List<PaymentResponse> payments,
        DeliveryAssignmentResponse deliveryAssignment
) {
}
