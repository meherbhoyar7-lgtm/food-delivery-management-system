package com.fooddelivery.service;

import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse;
import com.fooddelivery.dto.response.OrderTrendPointResponse;
import com.fooddelivery.dto.response.PopularFoodItemStatsResponse;
import com.fooddelivery.dto.response.RestaurantPerformanceResponse;
import java.time.Instant;
import java.util.List;

/**
 * Service contract computing BigDecimal-safe administrative platform analytics from aggregated MongoDB data.
 */
public interface AdminAnalyticsService {

    AdminAnalyticsOverviewResponse getOverview(Instant from, Instant to);

    List<OrderTrendPointResponse> getOrderTrends(Instant from, Instant to);

    List<PopularFoodItemStatsResponse> getPopularFoodItems(Instant from, Instant to, int limit);

    List<RestaurantPerformanceResponse> getRestaurantPerformance(Instant from, Instant to, int limit);
}
