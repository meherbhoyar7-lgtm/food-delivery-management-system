package com.fooddelivery.controller;

import com.fooddelivery.config.OpenApiConfig;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse;
import com.fooddelivery.dto.response.ApiErrorResponse;
import com.fooddelivery.dto.response.OrderTrendPointResponse;
import com.fooddelivery.dto.response.PopularFoodItemStatsResponse;
import com.fooddelivery.dto.response.RestaurantPerformanceResponse;
import com.fooddelivery.service.AdminAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative analytics endpoints powered by MongoDB aggregations with strict BigDecimal accounting.
 */
@RestController
@RequestMapping("/api/admin/analytics")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Analytics (Admin)", description = "Platform-wide administrative KPI, revenue, trend, and performance APIs (requires ADMIN role)")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class AdminAnalyticsController {

    private final AdminAnalyticsService adminAnalyticsService;

    public AdminAnalyticsController(AdminAnalyticsService adminAnalyticsService) {
        this.adminAnalyticsService = adminAnalyticsService;
    }

    @GetMapping("/overview")
    @Operation(
            summary = "Get platform KPI overview with optional date filters",
            description = "Distinguishes gross order value, verified successful payments, confirmed refunds, and net revenue. Pending and failed payments are excluded from realized revenue."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Analytics overview computed"),
            @ApiResponse(responseCode = "400", description = "Invalid date range",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Requires ADMIN role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AdminAnalyticsOverviewResponse> getOverview(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return ResponseEntity.ok(adminAnalyticsService.getOverview(from, to));
    }

    @GetMapping("/trends")
    @Operation(summary = "Get daily order volume, gross order value, verified payment receipts, and net revenue trends")
    public ResponseEntity<List<OrderTrendPointResponse>> getOrderTrends(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return ResponseEntity.ok(adminAnalyticsService.getOrderTrends(from, to));
    }

    @GetMapping("/popular-items")
    @Operation(summary = "Get top-ordered food items excluding cancelled and rejected orders")
    public ResponseEntity<List<PopularFoodItemStatsResponse>> getPopularItems(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(adminAnalyticsService.getPopularFoodItems(from, to, limit));
    }

    @GetMapping("/restaurants")
    @Operation(summary = "Get restaurant order fulfillment and gross order value performance summaries")
    public ResponseEntity<List<RestaurantPerformanceResponse>> getRestaurantPerformance(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(adminAnalyticsService.getRestaurantPerformance(from, to, limit));
    }
}
