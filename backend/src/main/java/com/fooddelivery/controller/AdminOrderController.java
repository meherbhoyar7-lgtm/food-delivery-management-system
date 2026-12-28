package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.dto.request.AdminOrderOverrideRequest;
import com.fooddelivery.dto.response.AdminOrderDetailResponse;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.OrderResponse;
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
import java.time.Instant;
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
 * REST endpoints for platform-wide ADMIN order auditing and lookup.
 */
@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Orders (Admin)", description = "Platform-wide administrative order oversight APIs (requires ADMIN role)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @Operation(summary = "List paginated platform-wide orders with optional filters, date range, and order ID/number search")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orders retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<OrderResponse>> getAllOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String restaurantId,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String orderNumberPrefix,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        if (from == null && to == null && (query == null || query.isBlank())) {
            return ResponseEntity.ok(orderService.getAdminOrders(
                    status, restaurantId, customerId, orderNumberPrefix, page, size
            ));
        }
        String effectiveOrderQuery = (query != null && !query.isBlank()) ? query : orderNumberPrefix;
        return ResponseEntity.ok(orderService.getAdminOrders(
                status, restaurantId, customerId, effectiveOrderQuery, from, to, page, size
        ));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Inspect any platform order by ID")
    public ResponseEntity<OrderResponse> getOrderById(
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(orderService.getAdminOrderById(orderId));
    }

    @GetMapping("/{orderId}/overview")
    @Operation(summary = "Inspect consolidated order, payment history, and delivery assignment details")
    public ResponseEntity<AdminOrderDetailResponse> getOrderDetailOverview(
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(orderService.getAdminOrderDetailOverview(orderId));
    }

    @PatchMapping("/{orderId}/override-status")
    @Operation(
            summary = "Perform a validated and audited administrative order status override",
            description = "Enforces strict lifecycle rules (no stage skipping or escaping terminal states), triggers refunds if cancelling paid orders, cancels active deliveries, and records an AdminAuditLog."
    )
    public ResponseEntity<OrderResponse> overrideOrderStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId,
            @Valid @RequestBody AdminOrderOverrideRequest request
    ) {
        String adminId = principal != null ? principal.getId() : "SYSTEM";
        return ResponseEntity.ok(orderService.overrideAdminOrderStatus(adminId, orderId, request));
    }
}
