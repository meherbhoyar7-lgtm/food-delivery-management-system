package com.fooddelivery.controller;

import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.WebhookAckResponse;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Unauthenticated (signature-verified) receiver endpoint for Razorpay asynchronous webhooks.
 * Reads the exact unmodified raw request bytes before verifying {@code X-Razorpay-Signature}.
 */
@RestController
@RequestMapping("/api/payments/webhook")
@Tag(name = "Payments (Webhook)", description = "Razorpay HMAC-SHA256 webhook receiver (authenticates via X-Razorpay-Signature header, no JWT required)")
public class PaymentWebhookController {

    private static final int MAX_WEBHOOK_BYTES = 1_048_576;

    private final PaymentService paymentService;

    public PaymentWebhookController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @Operation(
            summary = "Process Razorpay payment and refund webhook events",
            description = "Verifies X-Razorpay-Signature against the exact unmodified raw JSON body using the configured RAZORPAY_WEBHOOK_SECRET, deduplicates retries via X-Razorpay-Event-Id or payload digest, and reconciles payment/order/refund state idempotently."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Webhook verified and processed/deduplicated",
                    content = @Content(schema = @Schema(implementation = WebhookAckResponse.class))),
            @ApiResponse(responseCode = "400", description = "Malformed or oversized webhook payload",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid X-Razorpay-Signature header",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Webhook secret not configured",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<WebhookAckResponse> receiveWebhook(
            HttpServletRequest request,
            @Parameter(description = "HMAC-SHA256 hex digest computed by Razorpay over the raw body")
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @Parameter(description = "Unique Razorpay webhook event ID used for retry deduplication")
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId
    ) {
        String rawPayload = readRawBodyUtf8(request);
        return ResponseEntity.ok(paymentService.processWebhook(rawPayload, signature, eventId));
    }

    private static String readRawBodyUtf8(HttpServletRequest request) {
        try {
            byte[] bytes = request.getInputStream().readNBytes(MAX_WEBHOOK_BYTES + 1);
            if (bytes.length > MAX_WEBHOOK_BYTES) {
                throw new InvalidRequestException("Webhook payload exceeds maximum allowed size.");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new InvalidRequestException("Unable to read webhook request payload.");
        }
    }
}
