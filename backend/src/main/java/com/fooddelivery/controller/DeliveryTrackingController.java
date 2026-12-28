package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.OrderDeliveryTrackingResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.DeliveryAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Multi-role delivery tracking endpoint enforcing ownership isolation per caller role.
 */
@RestController
@PreAuthorize("hasAnyRole('CUSTOMER', 'RESTAURANT', 'DELIVERY_PARTNER', 'ADMIN')")
@Tag(name = "Delivery Tracking", description = "Role-authorized order delivery tracking endpoint")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class DeliveryTrackingController {

    private final DeliveryAssignmentService deliveryAssignmentService;

    public DeliveryTrackingController(DeliveryAssignmentService deliveryAssignmentService) {
        this.deliveryAssignmentService = deliveryAssignmentService;
    }

    @GetMapping("/api/orders/{orderId}/delivery")
    @Operation(
            summary = "Get authorized delivery assignment details and milestone timeline for an order",
            description = "CUSTOMER sees own order only; RESTAURANT sees owned restaurant orders only; DELIVERY_PARTNER sees assigned orders only; ADMIN sees all."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Delivery details retrieved",
                    content = @Content(schema = @Schema(implementation = OrderDeliveryTrackingResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Caller is not authorized to view delivery details for this order",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<OrderDeliveryTrackingResponse> getOrderDelivery(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "MongoDB ObjectId of the order") @PathVariable String orderId
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.getDeliveryTrackingForOrder(
                principal.getId(),
                principal.getRole(),
                orderId
        ));
    }
}
