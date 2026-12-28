package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.request.CreatePaymentOrderRequest;
import com.fooddelivery.dto.request.VerifyPaymentRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.CreatePaymentOrderResponse;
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
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for authenticated CUSTOMER Razorpay checkout initialization,
 * server-side verification, and customer-owned payment retrieval.
 */
@RestController
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Payments (Customer)", description = "Customer Razorpay payment initiation, cryptographic verification, and history APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/api/payments/create-order")
    @Operation(
            summary = "Create a Razorpay order for an unpaid customer order",
            description = "Derives the authoritative payable amount directly from the persisted order, converts rupees to paise without floating-point math, creates a Razorpay order, and returns only public Checkout configuration."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Razorpay order created",
                    content = @Content(schema = @Schema(implementation = CreatePaymentOrderResponse.class))),
            @ApiResponse(responseCode = "200", description = "Existing active Razorpay payment order reused idempotently",
                    content = @Content(schema = @Schema(implementation = CreatePaymentOrderResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid order ID",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Order belongs to another customer or role mismatch",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order already paid or ineligible status",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "502", description = "Razorpay gateway error",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<CreatePaymentOrderResponse> createPaymentOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePaymentOrderRequest request
    ) {
        CreatePaymentOrderResponse response = paymentService.createRazorpayOrder(principal.getId(), request);
        HttpStatus status = response.reusedExistingAttempt() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @PostMapping("/api/payments/verify")
    @Operation(
            summary = "Verify Razorpay Checkout payment signature and settle order payment status",
            description = "Validates Razorpay HMAC-SHA256 signature and confirms payment order, amount, currency, and captured state directly against the Razorpay Payments API before marking the order as PAID."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment verified and synchronized",
                    content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
            @ApiResponse(responseCode = "400", description = "Malformed or missing verification fields",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Missing JWT or invalid Razorpay payment signature",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Payment belongs to another customer",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Payment or order not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Amount/order mismatch, failed payment, or replay conflict",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PaymentResponse> verifyPayment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody VerifyPaymentRequest request
    ) {
        return ResponseEntity.ok(paymentService.verifyPayment(principal.getId(), request));
    }

    @GetMapping("/api/payments/{paymentId}")
    @Operation(summary = "Retrieve details of a payment owned by the authenticated customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment retrieved",
                    content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
            @ApiResponse(responseCode = "403", description = "Payment belongs to another customer",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Payment not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PaymentResponse> getPaymentById(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the payment") @PathVariable String paymentId
    ) {
        return ResponseEntity.ok(paymentService.getCustomerPayment(principal.getId(), paymentId));
    }

    @GetMapping("/api/orders/{orderId}/payments")
    @Operation(summary = "List all payment attempts associated with a customer-owned order")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment attempts retrieved"),
            @ApiResponse(responseCode = "403", description = "Order belongs to another customer",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<PaymentResponse>> getPaymentsForOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(paymentService.getCustomerOrderPayments(principal.getId(), orderId));
    }
}
