package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.request.AdminReinstateRestaurantRequest;
import com.fooddelivery.dto.request.AdminSuspendRestaurantRequest;
import com.fooddelivery.dto.request.AdminUpdateRestaurantStatusRequest;
import com.fooddelivery.dto.response.AdminRestaurantResponse;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.AdminRestaurantService;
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
 * REST endpoints for administrative restaurant oversight, activation/deactivation, and suspension governance.
 */
@RestController
@RequestMapping("/api/admin/restaurants")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Restaurants (Admin)", description = "Administrative restaurant search, activation, suspension, and reinstatement APIs")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminRestaurantController {

    private final AdminRestaurantService adminRestaurantService;

    public AdminRestaurantController(AdminRestaurantService adminRestaurantService) {
        this.adminRestaurantService = adminRestaurantService;
    }

    @GetMapping
    @Operation(summary = "List paginated restaurants across all states with search and governance filters")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Restaurants retrieved"),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<PagedResponse<AdminRestaurantResponse>> getRestaurants(
            @Parameter(description = "Search by restaurant name, email, locality, or city") @RequestParam(required = false) String keyword,
            @Parameter(description = "Optional city filter") @RequestParam(required = false) String city,
            @Parameter(description = "Optional active status filter") @RequestParam(required = false) Boolean active,
            @Parameter(description = "Optional acceptingOrders filter") @RequestParam(required = false) Boolean acceptingOrders,
            @Parameter(description = "Optional administrative suspension filter") @RequestParam(required = false) Boolean suspended,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(adminRestaurantService.getRestaurants(
                keyword, city, active, acceptingOrders, suspended, page, size
        ));
    }

    @GetMapping("/{restaurantId}")
    @Operation(summary = "Inspect restaurant profile and administrative governance details by ID")
    public ResponseEntity<AdminRestaurantResponse> getRestaurantById(
            @Parameter(description = "MongoDB ObjectId of the restaurant") @PathVariable String restaurantId
    ) {
        return ResponseEntity.ok(adminRestaurantService.getRestaurantById(restaurantId));
    }

    @PatchMapping("/{restaurantId}/status")
    @Operation(summary = "Activate or deactivate a restaurant profile without deleting historical records")
    public ResponseEntity<AdminRestaurantResponse> updateRestaurantStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String restaurantId,
            @Valid @RequestBody AdminUpdateRestaurantStatusRequest request
    ) {
        return ResponseEntity.ok(
                adminRestaurantService.updateRestaurantStatus(principal.getId(), restaurantId, request)
        );
    }

    @PatchMapping("/{restaurantId}/suspend")
    @Operation(
            summary = "Administratively suspend a restaurant with mandatory reason",
            description = "Blocks customer cart/orders, hides from discovery, and prevents the restaurant owner from reopening orders until reinstated."
    )
    public ResponseEntity<AdminRestaurantResponse> suspendRestaurant(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String restaurantId,
            @Valid @RequestBody AdminSuspendRestaurantRequest request
    ) {
        return ResponseEntity.ok(
                adminRestaurantService.suspendRestaurant(principal.getId(), restaurantId, request)
        );
    }

    @PatchMapping("/{restaurantId}/reinstate")
    @Operation(summary = "Lift administrative suspension from a restaurant")
    public ResponseEntity<AdminRestaurantResponse> reinstateRestaurant(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String restaurantId,
            @Valid @RequestBody(required = false) AdminReinstateRestaurantRequest request
    ) {
        return ResponseEntity.ok(
                adminRestaurantService.reinstateRestaurant(principal.getId(), restaurantId, request)
        );
    }
}
