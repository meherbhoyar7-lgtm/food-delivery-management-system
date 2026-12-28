package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.dto.request.CancelOrderRequest;
import com.fooddelivery.dto.request.PlaceOrderRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.OrderTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
 * REST endpoints for authenticated CUSTOMER checkout, order history, tracking, and cancellation.
 */
@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Orders (Customer)", description = "Customer checkout, order history, tracking, and cancellation APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class CustomerOrderController {

    private final OrderService orderService;

    public CustomerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(
            summary = "Checkout active cart and place a new order",
            description = "Recalculates authoritative item prices, delivery fee, and tax from MongoDB before saving an immutable order snapshot and clearing the cart."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order placed",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "400", description = "Empty cart or invalid delivery address",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires CUSTOMER role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Unavailable item, inactive restaurant, duplicate checkout, or concurrent cart modification",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> placeOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String headerIdempotencyKey,
            @Valid @RequestBody PlaceOrderRequest request
    ) {
        PlaceOrderRequest effectiveRequest = resolveIdempotencyKey(request, headerIdempotencyKey);
        OrderResponse created = orderService.placeOrder(principal.getId(), effectiveRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "List authenticated customer's paginated order history")
    public ResponseEntity<PagedResponse<OrderResponse>> getMyOrders(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Optional status filter") @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(orderService.getCustomerOrders(principal.getId(), status, page, size));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Get full details of an order belonging to the authenticated customer")
    public ResponseEntity<OrderResponse> getMyOrderById(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(orderService.getCustomerOrderById(principal.getId(), orderId));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Cancel an eligible order owned by the authenticated customer (PLACED or CONFIRMED)")
    public ResponseEntity<OrderResponse> cancelOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId,
            @Valid @RequestBody(required = false) CancelOrderRequest request
    ) {
        return ResponseEntity.ok(orderService.cancelOrder(principal.getId(), orderId, request));
    }

    @GetMapping("/{orderId}/track")
    @Operation(summary = "Track current order status and status transition history")
    public ResponseEntity<OrderTrackingResponse> trackOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(orderService.trackCustomerOrder(principal.getId(), orderId));
    }

    private static PlaceOrderRequest resolveIdempotencyKey(PlaceOrderRequest request, String headerKey) {
        if ((request.idempotencyKey() == null || request.idempotencyKey().isBlank())
                && headerKey != null && !headerKey.isBlank()) {
            return new PlaceOrderRequest(request.deliveryAddress(), request.customerNotes(), headerKey.trim());
        }
        return request;
    }
}
