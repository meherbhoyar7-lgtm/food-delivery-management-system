package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.dto.request.RefundPaymentRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.PaymentResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for platform-wide ADMIN payment governance and refund initiation.
 */
@RestController
@RequestMapping("/api/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Payments (Admin)", description = "Administrative payment oversight and Razorpay refund APIs (requires ADMIN role)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping
    @Operation(summary = "List paginated platform payments with optional filters")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payments retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<PaymentResponse>> getAllPayments(
            @Parameter(description = "Optional payment lifecycle filter") @RequestParam(required = false) PaymentLifecycleStatus status,
            @Parameter(description = "Optional order ID filter") @RequestParam(required = false) String orderId,
            @Parameter(description = "Optional customer ID filter") @RequestParam(required = false) String customerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(paymentService.getAdminPayments(status, orderId, customerId, page, size));
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Inspect full sanitized payment and refund details by payment ID")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @Parameter(description = "MongoDB ObjectId of the payment") @PathVariable String paymentId
    ) {
        return ResponseEntity.ok(paymentService.getAdminPayment(paymentId));
    }

    @PostMapping("/{paymentId}/refund")
    @Operation(
            summary = "Initiate a full or partial Razorpay refund for a captured payment",
            description = "Validates positive amount, enforces remaining refundable balance across partial and pending refunds, deduplicates using idempotencyKey, and updates payment and order refund summaries."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund initiated/processed and recorded",
                    content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid refund amount or missing reason",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Payment or order not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Payment ineligible for refund or duplicate refund key",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PaymentResponse> initiateRefund(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the payment") @PathVariable String paymentId,
            @RequestHeader(value = "Idempotency-Key", required = false) String headerIdempotencyKey,
            @Valid @RequestBody RefundPaymentRequest request
    ) {
        RefundPaymentRequest effectiveRequest = resolveIdempotencyKey(request, headerIdempotencyKey);
        return ResponseEntity.ok(paymentService.initiateRefund(principal.getId(), paymentId, effectiveRequest));
    }

    private static RefundPaymentRequest resolveIdempotencyKey(RefundPaymentRequest request, String headerKey) {
        if ((request.idempotencyKey() == null || request.idempotencyKey().isBlank())
                && headerKey != null && !headerKey.isBlank()) {
            return new RefundPaymentRequest(request.amount(), request.reason(), headerKey.trim());
        }
        return request;
    }
}
