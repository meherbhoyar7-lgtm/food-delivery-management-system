package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.request.RestaurantRequest;
import com.fooddelivery.dto.request.RestaurantStatusRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.RestaurantService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for restaurant management (RESTAURANT role) and public restaurant discovery.
 */
@RestController
@Tag(name = "Restaurants", description = "Restaurant management and public restaurant discovery endpoints")
public class RestaurantController {

    private final RestaurantService restaurantService;

    public RestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    @PostMapping("/api/restaurant/restaurants")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Create a restaurant profile",
            description = "Creates a new active restaurant owned by the authenticated RESTAURANT user.",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Restaurant created",
                    content = @Content(schema = @Schema(implementation = RestaurantResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires RESTAURANT role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<RestaurantResponse> createRestaurant(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RestaurantRequest request
    ) {
        RestaurantResponse response = restaurantService.createRestaurant(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/api/restaurant/restaurants/my")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "List restaurants owned by the authenticated owner",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<PagedResponse<RestaurantResponse>> getMyRestaurants(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(restaurantService.getMyRestaurants(principal.getId(), page, size));
    }

    @GetMapping("/api/restaurants/{id}")
    @Operation(summary = "Get active restaurant details by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Restaurant found",
                    content = @Content(schema = @Schema(implementation = RestaurantResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid restaurant ID format",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Restaurant not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<RestaurantResponse> getRestaurantById(
            @Parameter(description = "MongoDB ObjectId of the restaurant") @PathVariable String id
    ) {
        return ResponseEntity.ok(restaurantService.getActiveRestaurantById(id));
    }

    @PutMapping("/api/restaurant/restaurants/{id}")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Update an owned restaurant profile",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<RestaurantResponse> updateRestaurant(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id,
            @Valid @RequestBody RestaurantRequest request
    ) {
        return ResponseEntity.ok(restaurantService.updateRestaurant(principal.getId(), id, request));
    }

    @PatchMapping("/api/restaurant/restaurants/{id}/status")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Update whether an owned restaurant is accepting orders",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<RestaurantResponse> updateRestaurantStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id,
            @Valid @RequestBody RestaurantStatusRequest request
    ) {
        return ResponseEntity.ok(restaurantService.updateAcceptingOrders(principal.getId(), id, request));
    }

    @DeleteMapping("/api/restaurant/restaurants/{id}")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Deactivate an owned restaurant",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<Void> deleteRestaurant(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id
    ) {
        restaurantService.deleteRestaurant(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/restaurants/search")
    @Operation(summary = "Search active restaurants scoped by location (city, state, locality) and keyword/cuisine filters")
    public ResponseEntity<PagedResponse<RestaurantResponse>> searchRestaurants(
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String locality,
            @RequestParam(required = false) String cuisine,
            @RequestParam(required = false) Boolean openNow,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        boolean hasLocation = (city != null && !city.isBlank())
                || (state != null && !state.isBlank())
                || (locality != null && !locality.isBlank());
        boolean hasFilters = (cuisine != null && !cuisine.isBlank())
                || openNow != null
                || (sort != null && !sort.isBlank());

        if (!hasLocation && !hasFilters) {
            return ResponseEntity.ok(restaurantService.searchRestaurants(keyword, page, size));
        }
        if (!hasLocation) {
            return ResponseEntity.ok(restaurantService.searchRestaurants(keyword, cuisine, openNow, sort, page, size));
        }
        return ResponseEntity.ok(restaurantService.searchRestaurants(
                keyword, city, state, locality, cuisine, openNow, sort, page, size
        ));
    }
}
