package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Administrative refund request payload supporting full (omitted amount) or partial refunds.
 */
@Schema(description = "Admin payment refund initiation request")
public record RefundPaymentRequest(
        @Schema(description = "Partial refund amount in INR (omit to refund full remaining balance)", example = "150.00")
        @DecimalMin(value = "0.01", message = "Refund amount must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Refund amount must have at most 2 decimal places")
        BigDecimal amount,

        @Schema(description = "Reason for initiating refund", example = "Customer cancelled before kitchen preparation")
        @NotBlank(message = "Refund reason is required")
        @Size(min = 3, max = 300, message = "Refund reason must be between 3 and 300 characters")
        String reason,

        @Schema(description = "Optional idempotency key to prevent duplicate refund submission", example = "rfnd-req-101")
        @Size(max = 100, message = "Idempotency key must not exceed 100 characters")
        String idempotencyKey
) {
}
