package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.request.MenuRequest;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.MenuResponse;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.MenuService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for managing and viewing restaurant menus.
 */
@RestController
@Tag(name = "Menus", description = "Restaurant menu management and viewing endpoints")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @PostMapping("/api/restaurant/restaurants/{restaurantId}/menus")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Create a menu for an owned restaurant",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Menu created",
                    content = @Content(schema = @Schema(implementation = MenuResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden or non-owner",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Restaurant not found",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<MenuResponse> createMenu(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String restaurantId,
            @Valid @RequestBody MenuRequest request
    ) {
        MenuResponse response = menuService.createMenu(principal.getId(), restaurantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/api/restaurants/{restaurantId}/menus")
    @Operation(summary = "List active menus for an active restaurant")
    public ResponseEntity<List<MenuResponse>> getRestaurantMenus(@PathVariable String restaurantId) {
        return ResponseEntity.ok(menuService.getActiveMenusByRestaurant(restaurantId));
    }

    @PutMapping("/api/restaurant/menus/{menuId}")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Update an owned menu",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<MenuResponse> updateMenu(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String menuId,
            @Valid @RequestBody MenuRequest request
    ) {
        return ResponseEntity.ok(menuService.updateMenu(principal.getId(), menuId, request));
    }

    @DeleteMapping("/api/restaurant/menus/{menuId}")
    @PreAuthorize("hasRole('RESTAURANT')")
    @Operation(
            summary = "Deactivate an owned menu",
            security = @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    )
    public ResponseEntity<Void> deleteMenu(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String menuId
    ) {
        menuService.deleteMenu(principal.getId(), menuId);
        return ResponseEntity.noContent().build();
    }
}
