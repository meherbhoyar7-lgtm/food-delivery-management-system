package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.DeliveryAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints enabling authenticated {@code RESTAURANT} owners to monitor delivery assignments
 * for orders placed at restaurants they own.
 */
@RestController
@RequestMapping("/api/restaurant/delivery-assignments")
@PreAuthorize("hasRole('RESTAURANT')")
@Tag(name = "Delivery Assignments (Restaurant)", description = "Restaurant owner delivery dispatch visibility APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class RestaurantDeliveryController {

    private final DeliveryAssignmentService deliveryAssignmentService;

    public RestaurantDeliveryController(DeliveryAssignmentService deliveryAssignmentService) {
        this.deliveryAssignmentService = deliveryAssignmentService;
    }

    @GetMapping
    @Operation(summary = "View paginated delivery assignments belonging to owned restaurants")
    public ResponseEntity<PagedResponse<DeliveryAssignmentResponse>> getRestaurantAssignments(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Optional owned restaurant ID filter") @RequestParam(required = false) String restaurantId,
            @Parameter(description = "Optional assignment status filter") @RequestParam(required = false) DeliveryAssignmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(deliveryAssignmentService.getRestaurantAssignments(
                principal.getId(), restaurantId, status, page, size
        ));
    }
}
