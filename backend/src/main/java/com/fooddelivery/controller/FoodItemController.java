package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.request.FoodItemAvailabilityRequest;
import com.fooddelivery.dto.request.FoodItemRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.FoodItemResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.FoodItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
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
 * REST endpoints for food item management, public browsing, search, and multi-criteria filtering.
 */
@RestController
@Tag(name = "Food Items", description = "Food item management, discovery, search, and filtering endpoints")
public class FoodItemController {

    private final FoodItemService foodItemService;

    public FoodItemController(FoodItemService foodItemService) {
        this.foodItemService = foodItemService;
    }

    @PostMapping("/api/restaurant/menus/{menuId}/items")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Create a food item inside an owned menu",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Food item created",
                    content = @Content(schema = @Schema(implementation = FoodItemResponse.class))),
            @ApiResponse(responseCode = "400", description = "Validation error",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden or non-owner",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Menu or parent restaurant not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<FoodItemResponse> createFoodItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String menuId,
            @Valid @RequestBody FoodItemRequest request
    ) {
        FoodItemResponse response = foodItemService.createFoodItem(principal.getId(), menuId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/api/restaurants/{restaurantId}/items")
    @Operation(summary = "List food items belonging to active menus of an active restaurant")
    public ResponseEntity<PagedResponse<FoodItemResponse>> getItemsByRestaurant(
            @PathVariable String restaurantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(foodItemService.getFoodItemsByRestaurant(restaurantId, page, size));
    }

    @GetMapping("/api/food-items/{id}")
    @Operation(summary = "Get food item details by ID")
    public ResponseEntity<FoodItemResponse> getFoodItemById(@PathVariable String id) {
        return ResponseEntity.ok(foodItemService.getFoodItemById(id));
    }

    @PutMapping("/api/restaurant/food-items/{id}")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Update an owned food item",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<FoodItemResponse> updateFoodItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id,
            @Valid @RequestBody FoodItemRequest request
    ) {
        return ResponseEntity.ok(foodItemService.updateFoodItem(principal.getId(), id, request));
    }

    @PatchMapping("/api/restaurant/food-items/{id}/availability")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Update availability of an owned food item",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<FoodItemResponse> updateAvailability(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id,
            @Valid @RequestBody FoodItemAvailabilityRequest request
    ) {
        return ResponseEntity.ok(foodItemService.updateAvailability(principal.getId(), id, request));
    }

    @DeleteMapping("/api/restaurant/food-items/{id}")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Delete an owned food item",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<Void> deleteFoodItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id
    ) {
        foodItemService.deleteFoodItem(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/food-items/search")
    @Operation(summary = "Search available food items by keyword and verified parent restaurant location")
    public ResponseEntity<PagedResponse<FoodItemResponse>> searchFoodItems(
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String locality,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        boolean hasLocation = (city != null && !city.isBlank())
                || (state != null && !state.isBlank())
                || (locality != null && !locality.isBlank());
        if (!hasLocation) {
            return ResponseEntity.ok(foodItemService.searchFoodItems(keyword, page, size));
        }
        return ResponseEntity.ok(foodItemService.searchFoodItems(keyword, city, state, locality, page, size));
    }

    @GetMapping("/api/food-items/filter")
    @Operation(summary = "Filter available food items by location, keyword, category, vegetarian flag, and price range")
    public ResponseEntity<PagedResponse<FoodItemResponse>> filterFoodItems(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean vegetarian,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String locality,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        boolean hasLocation = (city != null && !city.isBlank())
                || (state != null && !state.isBlank())
                || (locality != null && !locality.isBlank());
        boolean hasExtended = (keyword != null && !keyword.isBlank()) || (sort != null && !sort.isBlank());

        if (!hasLocation && !hasExtended) {
            return ResponseEntity.ok(
                    foodItemService.filterFoodItems(category, vegetarian, minPrice, maxPrice, page, size)
            );
        }
        if (!hasLocation) {
            return ResponseEntity.ok(
                    foodItemService.filterFoodItems(keyword, category, vegetarian, minPrice, maxPrice, sort, page, size)
            );
        }
        return ResponseEntity.ok(
                foodItemService.filterFoodItems(
                        keyword, category, vegetarian, minPrice, maxPrice, sort, city, state, locality, page, size
                )
        );
    }
}
