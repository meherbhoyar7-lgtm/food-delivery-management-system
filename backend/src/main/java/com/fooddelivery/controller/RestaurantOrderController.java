package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.dto.request.AcceptOrderRequest;
import com.fooddelivery.dto.request.RejectOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantOrderSummaryResponse;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for authenticated RESTAURANT owners to inspect, accept, reject,
 * prepare, mark ready for pickup, and summarize orders for owned kitchens.
 */
@RestController
@RequestMapping("/api/restaurant/orders")
@PreAuthorize("hasRole('RESTAURANT')")
@Tag(name = "Orders (Restaurant)", description = "Restaurant owner order management and status transition APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class RestaurantOrderController {

    private final OrderService orderService;

    public RestaurantOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @Operation(summary = "List paginated orders for restaurants owned by the authenticated partner")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orders retrieved"),
            @ApiResponse(responseCode = "400", description = "Invalid restaurant ID or filter group",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires RESTAURANT role or restaurant ownership",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<OrderResponse>> getRestaurantOrders(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Optional owned restaurant ID filter") @RequestParam(required = false) String restaurantId,
            @Parameter(description = "Optional exact order status filter") @RequestParam(required = false) OrderStatus status,
            @Parameter(description = "Optional workflow group filter (ALL, INCOMING, ACTIVE, COMPLETED, REJECTED, CANCELLED)")
            @RequestParam(required = false) String group,
            @Parameter(description = "Optional order number prefix lookup") @RequestParam(required = false) String orderNumberPrefix,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        if (group != null && !group.isBlank()) {
            return ResponseEntity.ok(orderService.getRestaurantOrders(
                    principal.getId(), restaurantId, status, group, orderNumberPrefix, page, size
            ));
        }
        return ResponseEntity.ok(orderService.getRestaurantOrders(
                principal.getId(), restaurantId, status, orderNumberPrefix, page, size
        ));
    }

    @GetMapping("/summary")
    @Operation(summary = "Summarize order counts and completed net revenue across owned restaurants")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Summary computed",
                    content = @Content(schema = @Schema(implementation = RestaurantOrderSummaryResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires RESTAURANT role or restaurant ownership",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<RestaurantOrderSummaryResponse> getRestaurantOrderSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Optional owned restaurant ID filter") @RequestParam(required = false) String restaurantId
    ) {
        return ResponseEntity.ok(orderService.getRestaurantOrderSummary(principal.getId(), restaurantId));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "View details of an order belonging to an owned restaurant")
    public ResponseEntity<OrderResponse> getRestaurantOrderById(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(orderService.getRestaurantOrderById(principal.getId(), orderId));
    }

    @PatchMapping("/{orderId}/accept")
    @Operation(summary = "Accept a newly placed order belonging to an owned restaurant (PLACED -> CONFIRMED)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order accepted",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "403", description = "Order belongs to another owner's restaurant",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order is already accepted or cannot transition to CONFIRMED",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> acceptOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId,
            @Valid @RequestBody(required = false) AcceptOrderRequest request
    ) {
        return ResponseEntity.ok(orderService.acceptOrder(principal.getId(), orderId, request));
    }

    @PatchMapping("/{orderId}/reject")
    @Operation(
            summary = "Reject an eligible order with a mandatory reason (PLACED or CONFIRMED -> REJECTED)",
            description = "Validates rejection reason, synchronizes refund when captured payment exists, and cancels active delivery assignments."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order rejected",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "400", description = "Missing or too-short rejection reason",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Order belongs to another owner's restaurant",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order cannot be rejected in its current lifecycle stage",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> rejectOrder(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId,
            @Valid @RequestBody RejectOrderRequest request
    ) {
        return ResponseEntity.ok(orderService.rejectOrder(principal.getId(), orderId, request));
    }

    @PatchMapping("/{orderId}/status")
    @Operation(summary = "Advance or reject an owned restaurant's order using restaurant-allowed transitions")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated",
                    content = @Content(schema = @Schema(implementation = OrderResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid order ID or validation error",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Order belongs to another owner or transition restricted to delivery partner",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Invalid lifecycle transition",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        return ResponseEntity.ok(orderService.updateOrderStatus(principal.getId(), orderId, request));
    }
}
