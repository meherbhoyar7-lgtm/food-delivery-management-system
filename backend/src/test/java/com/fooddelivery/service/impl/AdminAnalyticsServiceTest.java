package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse;
import com.fooddelivery.dto.response.OrderTrendPointResponse;
import com.fooddelivery.dto.response.PopularFoodItemStatsResponse;
import com.fooddelivery.dto.response.RestaurantPerformanceResponse;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.repository.AdminAnalyticsRepository;
import com.fooddelivery.repository.AdminAnalyticsRepository.DailyOrderBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.DailyPaymentBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.DirectoryCountsAggregate;
import com.fooddelivery.repository.AdminAnalyticsRepository.OrderStatusBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.PaymentStatusBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.RestaurantOrderAggregate;
import com.fooddelivery.repository.RestaurantRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AdminAnalyticsServiceTest {

    private AdminAnalyticsRepository analyticsRepository;
    private RestaurantRepository restaurantRepository;
    private AdminAnalyticsServiceImpl analyticsService;

    @BeforeEach
    void setUp() {
        analyticsRepository = mock(AdminAnalyticsRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        analyticsService = new AdminAnalyticsServiceImpl(analyticsRepository, restaurantRepository);
    }

    @Test
    void overviewExcludesPendingAndFailedPaymentsFromRevenueAndCalculatesBigDecimalNetRevenue() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-20T23:59:59Z");

        when(analyticsRepository.fetchDirectoryCounts()).thenReturn(new DirectoryCountsAggregate(
                250L, 240L,
                Map.of(Role.CUSTOMER, 150L, Role.RESTAURANT, 80L, Role.DELIVERY_PARTNER, 18L, Role.ADMIN, 2L),
                100L, 95L, 2L,
                18L, 15L, 9L
        ));

        when(analyticsRepository.aggregateOrdersByStatus(from, to)).thenReturn(List.of(
                new OrderStatusBucket(OrderStatus.DELIVERED, 3L, new BigDecimal("1500.50")),
                new OrderStatusBucket(OrderStatus.PLACED, 1L, new BigDecimal("500.00")),
                new OrderStatusBucket(OrderStatus.CANCELLED, 1L, new BigDecimal("300.00"))
        ));

        // Revenue includes ONLY CAPTURED + PARTIALLY_REFUNDED + REFUNDED + REFUND_PENDING;
        // CREATED, PENDING, AUTHORIZED, and FAILED must NEVER inflate verified revenue.
        when(analyticsRepository.aggregatePaymentsByStatus(from, to)).thenReturn(List.of(
                new PaymentStatusBucket(PaymentLifecycleStatus.CAPTURED, 2L, new BigDecimal("1000.50"), BigDecimal.ZERO),
                new PaymentStatusBucket(PaymentLifecycleStatus.PARTIALLY_REFUNDED, 1L, new BigDecimal("500.00"), new BigDecimal("125.25")),
                new PaymentStatusBucket(PaymentLifecycleStatus.REFUNDED, 1L, new BigDecimal("300.00"), new BigDecimal("300.00")),
                new PaymentStatusBucket(PaymentLifecycleStatus.CREATED, 4L, new BigDecimal("9999.00"), BigDecimal.ZERO),
                new PaymentStatusBucket(PaymentLifecycleStatus.PENDING, 2L, new BigDecimal("2500.00"), BigDecimal.ZERO),
                new PaymentStatusBucket(PaymentLifecycleStatus.AUTHORIZED, 1L, new BigDecimal("800.00"), BigDecimal.ZERO),
                new PaymentStatusBucket(PaymentLifecycleStatus.FAILED, 1L, new BigDecimal("400.00"), BigDecimal.ZERO)
        ));

        Map<DeliveryAssignmentStatus, Long> assignmentMap = new EnumMap<>(DeliveryAssignmentStatus.class);
        assignmentMap.put(DeliveryAssignmentStatus.DELIVERED, 3L);
        assignmentMap.put(DeliveryAssignmentStatus.PICKED_UP, 1L);
        assignmentMap.put(DeliveryAssignmentStatus.REJECTED, 1L);
        when(analyticsRepository.aggregateDeliveryAssignmentsByStatus(from, to)).thenReturn(assignmentMap);

        AdminAnalyticsOverviewResponse overview = analyticsService.getOverview(from, to);

        assertThat(overview.totalUsers()).isEqualTo(250L);
        assertThat(overview.suspendedRestaurants()).isEqualTo(2L);
        assertThat(overview.totalOrders()).isEqualTo(5L);
        assertThat(overview.grossOrderValue()).isEqualByComparingTo("2300.50");
        assertThat(overview.deliveredOrderValue()).isEqualByComparingTo("1500.50");

        // Verified payments = 1000.50 + 500.00 + 300.00 = 1800.50 (ignores CREATED/PENDING/AUTHORIZED/FAILED)
        assertThat(overview.revenue().verifiedSuccessfulPaymentsAmount()).isEqualByComparingTo("1800.50");
        // Confirmed refunds = 125.25 + 300.00 = 425.25
        assertThat(overview.revenue().confirmedRefundsAmount()).isEqualByComparingTo("425.25");
        // Net revenue = 1800.50 - 425.25 = 1375.25
        assertThat(overview.revenue().netRevenue()).isEqualByComparingTo("1375.25");

        assertThat(overview.payments().totalAttempts()).isEqualTo(12L);
        assertThat(overview.payments().successfulPaymentsCount()).isEqualTo(4L);
        assertThat(overview.payments().failedPaymentsCount()).isEqualTo(1L);
        assertThat(overview.payments().pendingOrAuthorizedCount()).isEqualTo(7L);
        assertThat(overview.payments().failureRatePercent()).isEqualByComparingTo("20.00");

        assertThat(overview.deliveries().totalAssignments()).isEqualTo(5L);
        assertThat(overview.deliveries().completionRatePercent()).isEqualByComparingTo("60.00");
    }

    @Test
    void zeroDataReturnsZeroAmountsAndNullRatesWithoutFabrication() {
        when(analyticsRepository.fetchDirectoryCounts()).thenReturn(new DirectoryCountsAggregate(
                0L, 0L, Map.of(), 0L, 0L, 0L, 0L, 0L, 0L
        ));
        when(analyticsRepository.aggregateOrdersByStatus(null, null)).thenReturn(List.of());
        when(analyticsRepository.aggregatePaymentsByStatus(null, null)).thenReturn(List.of());
        when(analyticsRepository.aggregateDeliveryAssignmentsByStatus(null, null)).thenReturn(Map.of());
        when(analyticsRepository.aggregateTopRestaurants(null, null, 10)).thenReturn(List.of());

        AdminAnalyticsOverviewResponse emptyOverview = analyticsService.getOverview(null, null);

        assertThat(emptyOverview.totalOrders()).isZero();
        assertThat(emptyOverview.revenue().verifiedSuccessfulPaymentsAmount()).isEqualByComparingTo("0.00");
        assertThat(emptyOverview.revenue().netRevenue()).isEqualByComparingTo("0.00");
        assertThat(emptyOverview.payments().failureRatePercent()).isNull();
        assertThat(emptyOverview.deliveries().completionRatePercent()).isNull();
        assertThat(analyticsService.getRestaurantPerformance(null, null, 10)).isEmpty();
    }

    @Test
    void orderTrendsMergeDailyOrderAndVerifiedPaymentBucketsInAscendingOrder() {
        when(analyticsRepository.aggregateDailyOrders(null, null)).thenReturn(List.of(
                new DailyOrderBucket("2026-12-02", OrderStatus.DELIVERED, 2L, new BigDecimal("900.00")),
                new DailyOrderBucket("2026-12-01", OrderStatus.DELIVERED, 1L, new BigDecimal("450.00")),
                new DailyOrderBucket("2026-12-01", OrderStatus.CANCELLED, 1L, new BigDecimal("200.00"))
        ));
        when(analyticsRepository.aggregateDailyVerifiedPayments(null, null)).thenReturn(List.of(
                new DailyPaymentBucket("2026-12-01", PaymentLifecycleStatus.REFUNDED, new BigDecimal("200.00"), new BigDecimal("200.00")),
                new DailyPaymentBucket("2026-12-01", PaymentLifecycleStatus.CAPTURED, new BigDecimal("450.00"), BigDecimal.ZERO),
                new DailyPaymentBucket("2026-12-02", PaymentLifecycleStatus.CAPTURED, new BigDecimal("900.00"), BigDecimal.ZERO)
        ));

        List<OrderTrendPointResponse> trends = analyticsService.getOrderTrends(null, null);

        assertThat(trends).hasSize(2);
        assertThat(trends.get(0).date()).isEqualTo("2026-12-01");
        assertThat(trends.get(0).orderCount()).isEqualTo(2L);
        assertThat(trends.get(0).deliveredCount()).isEqualTo(1L);
        assertThat(trends.get(0).cancelledOrRejectedCount()).isEqualTo(1L);
        assertThat(trends.get(0).grossOrderValue()).isEqualByComparingTo("650.00");
        assertThat(trends.get(0).verifiedPaymentsAmount()).isEqualByComparingTo("650.00");
        assertThat(trends.get(0).confirmedRefundsAmount()).isEqualByComparingTo("200.00");
        assertThat(trends.get(0).netRevenue()).isEqualByComparingTo("450.00");

        assertThat(trends.get(1).date()).isEqualTo("2026-12-02");
        assertThat(trends.get(1).netRevenue()).isEqualByComparingTo("900.00");
    }

    @Test
    void popularItemsAndRestaurantPerformanceClampLimitsAndValidateDates() {
        Instant later = Instant.parse("2026-12-20T00:00:00Z");
        Instant earlier = Instant.parse("2026-12-01T00:00:00Z");

        assertThatThrownBy(() -> analyticsService.getOverview(later, earlier))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> analyticsService.getPopularFoodItems(later, earlier, 10))
                .isInstanceOf(InvalidRequestException.class);

        when(analyticsRepository.aggregatePopularFoodItems(null, null, 50)).thenReturn(List.of(
                new PopularFoodItemStatsResponse("f1", "Masala Dosa", "South Indian", true, 42L, 30L, new BigDecimal("5040.00"))
        ));
        List<PopularFoodItemStatsResponse> popular = analyticsService.getPopularFoodItems(null, null, 200);
        assertThat(popular).hasSize(1);
        verify(analyticsRepository).aggregatePopularFoodItems(null, null, 50);

        String restId = new ObjectId().toHexString();
        Restaurant r = Restaurant.create(
                new ObjectId().toHexString(), "Spice Route", "Desc", List.of("South Indian"),
                "MG Road", "+91 9811111111", "spice@demo.com", LocalTime.of(8, 0), LocalTime.of(22, 0), true
        );
        ReflectionTestUtils.setField(r, "id", restId);
        r.suspendByAdmin("admin", "Test", Instant.now());

        when(analyticsRepository.aggregateTopRestaurants(null, null, 10)).thenReturn(List.of(
                new RestaurantOrderAggregate(restId, "Spice Route", 10L, 8L, 1L, new BigDecimal("4200.00"), new BigDecimal("3500.00"))
        ));
        when(restaurantRepository.findAllById(List.of(restId))).thenReturn(List.of(r));

        List<RestaurantPerformanceResponse> perf = analyticsService.getRestaurantPerformance(null, null, 0);
        assertThat(perf).hasSize(1);
        assertThat(perf.get(0).adminSuspended()).isTrue();
        assertThat(perf.get(0).fulfillmentRatePercent()).isEqualByComparingTo("80.00");
        verify(analyticsRepository).aggregateTopRestaurants(null, null, 10);
    }
}
