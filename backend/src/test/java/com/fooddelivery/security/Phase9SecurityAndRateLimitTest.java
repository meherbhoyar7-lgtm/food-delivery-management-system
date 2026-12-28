package com.fooddelivery.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fooddelivery.config.DeliveryProperties;
import com.fooddelivery.config.RateLimitProperties;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Menu;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.security.InMemoryRateLimiter.RateLimitDecision;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.service.impl.DeliveryAssignmentServiceImpl;
import com.fooddelivery.service.impl.FoodItemServiceImpl;
import com.fooddelivery.service.impl.MenuServiceImpl;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

class Phase9SecurityAndRateLimitTest {

    private static final String TEST_SECRET = Base64.getEncoder()
            .encodeToString("junit-test-only-signing-secret-key-256-bits!".getBytes(StandardCharsets.UTF_8));

    @Test
    void jwtRejectsUidMismatchRoleMismatchAndOversizedTokens() {
        JjwtServiceImpl jwtService = new JjwtServiceImpl(TEST_SECRET, 3600000L);
        User user1 = User.createWithRole("Aarav", "aarav@demo.com", "hash", "+91 9876543210", Role.CUSTOMER, true);
        ReflectionTestUtils.setField(user1, "id", "uid-1");
        String token = jwtService.generateToken(new UserPrincipal(user1));

        assertThat(jwtService.isTokenValid(token, new UserPrincipal(user1))).isTrue();

        // Different userId with same email must fail
        User userDifferentId = User.createWithRole("Aarav", "aarav@demo.com", "hash", "+91 9876543210", Role.CUSTOMER, true);
        ReflectionTestUtils.setField(userDifferentId, "id", "uid-2");
        assertThat(jwtService.isTokenValid(token, new UserPrincipal(userDifferentId))).isFalse();

        // Role escalation/change in DB must invalidate older JWT with stale role claim
        User promotedOrDemoted = User.createWithRole("Aarav", "aarav@demo.com", "hash", "+91 9876543210", Role.RESTAURANT, true);
        ReflectionTestUtils.setField(promotedOrDemoted, "id", "uid-1");
        assertThat(jwtService.isTokenValid(token, new UserPrincipal(promotedOrDemoted))).isFalse();

        // Oversized bearer token (> 4096 chars) rejected cleanly
        String huge = "a".repeat(4100);
        assertThat(jwtService.isTokenValid(huge, new UserPrincipal(user1))).isFalse();
    }

    @Test
    void inMemoryRateLimiterEnforcesWindowEvictionAndReturns429WithRetryAfter() throws Exception {
        AtomicLong nowMillis = new AtomicLong(1_700_000_000_000L);
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochMilli(nowMillis.get());
            }
        };

        InMemoryRateLimiter limiter = new InMemoryRateLimiter(3, mutableClock);
        RateLimitDecision d1 = limiter.tryAcquire("k1", 2, 10_000L);
        RateLimitDecision d2 = limiter.tryAcquire("k1", 2, 10_000L);
        RateLimitDecision d3 = limiter.tryAcquire("k1", 2, 10_000L);
        assertThat(d1.allowed()).isTrue();
        assertThat(d2.allowed()).isTrue();
        assertThat(d3.allowed()).isFalse();
        assertThat(d3.remaining()).isZero();

        // Bound check: exceeding maxTrackedBuckets triggers eviction instead of unbounded growth
        limiter.tryAcquire("k2", 2, 10_000L);
        limiter.tryAcquire("k3", 2, 10_000L);
        limiter.tryAcquire("k4", 2, 10_000L);
        assertThat(limiter.trackedBucketCount()).isLessThanOrEqualTo(3);

        // Window resets cleanly after windowMillis
        nowMillis.addAndGet(11_000L);
        assertThat(limiter.tryAcquire("k1", 2, 10_000L).allowed()).isTrue();

        // Servlet Filter integration test via standalone MockMvc
        RateLimitProperties props = new RateLimitProperties();
        props.setAuthMaxRequests(2);
        props.setWindowSeconds(60);
        RateLimitingFilter filter = new RateLimitingFilter(
                props, new InMemoryRateLimiter(100, mutableClock), new ObjectMapper().findAndRegisterModules()
        );
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new DummyAuthEndpoint())
                .addFilters(filter)
                .build();

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "2"))
                .andExpect(header().string("X-RateLimit-Remaining", "1"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "0"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Too many requests")));
    }

    @Test
    void autoAssignUsesBatchFindAllByIdEliminatingPerCandidateUserLookups() {
        DeliveryAssignmentRepository assignmentRepo = mock(DeliveryAssignmentRepository.class);
        DeliveryPartnerRepository partnerRepo = mock(DeliveryPartnerRepository.class);
        OrderRepository orderRepo = mock(OrderRepository.class);
        RestaurantRepository restRepo = mock(RestaurantRepository.class);
        UserRepository userRepo = mock(UserRepository.class);

        DeliveryAssignmentServiceImpl service = new DeliveryAssignmentServiceImpl(
                assignmentRepo, partnerRepo, orderRepo, restRepo, userRepo,
                mock(OrderService.class), new DeliveryProperties(), mock(ApplicationEventPublisher.class)
        );

        String restId = new ObjectId().toHexString();
        String custId = new ObjectId().toHexString();
        String orderId = new ObjectId().toHexString();
        String u1 = new ObjectId().toHexString();
        String u2 = new ObjectId().toHexString();
        String p1Id = new ObjectId().toHexString();
        String p2Id = new ObjectId().toHexString();

        FoodItem dish = FoodItem.create(restId, "m1", "Dosa", "Desc", "South", new BigDecimal("150.00"), null, true, true, 12);
        ReflectionTestUtils.setField(dish, "id", "i1");
        Order order = Order.place(
                "CR-20261220-BATCH1", custId, restId, "Spice", null,
                List.of(OrderItem.snapshotFrom(dish, 1)), new BigDecimal("150.00"), new BigDecimal("40.00"),
                new BigDecimal("7.50"), new BigDecimal("197.50"), "INR",
                DeliveryAddress.snapshot("A", "+91 9000000000", "L1", "", "BLR", "Bengaluru", "KA", "560001", "India"),
                "", Instant.now()
        );
        ReflectionTestUtils.setField(order, "id", orderId);
        order.applyStatusTransition(OrderStatus.CONFIRMED, "o1", Role.RESTAURANT, Instant.now(), "ok");
        order.applyStatusTransition(OrderStatus.PREPARING, "o1", Role.RESTAURANT, Instant.now(), "ok");
        order.applyStatusTransition(OrderStatus.READY_FOR_PICKUP, "o1", Role.RESTAURANT, Instant.now(), "ok");

        DeliveryPartner dp1 = DeliveryPartner.registerProfile(u1, "Rider 1", "+91 9000000001", VehicleType.BIKE, "KA01", "Bengaluru");
        ReflectionTestUtils.setField(dp1, "id", p1Id);
        dp1.updateProfileStatusByAdmin(DeliveryPartnerProfileStatus.ACTIVE, "ok");
        dp1.updateSelfAvailability(DeliveryAvailabilityStatus.AVAILABLE);

        DeliveryPartner dp2 = DeliveryPartner.registerProfile(u2, "Rider 2", "+91 9000000002", VehicleType.SCOOTER, "KA02", "Bengaluru");
        ReflectionTestUtils.setField(dp2, "id", p2Id);
        dp2.updateProfileStatusByAdmin(DeliveryPartnerProfileStatus.ACTIVE, "ok");
        dp2.updateSelfAvailability(DeliveryAvailabilityStatus.AVAILABLE);

        User usr1 = User.createWithRole("Rider 1", "r1@demo.com", "h", "+91 9000000001", Role.DELIVERY_PARTNER, true);
        ReflectionTestUtils.setField(usr1, "id", u1);
        User usr2 = User.createWithRole("Rider 2", "r2@demo.com", "h", "+91 9000000002", Role.DELIVERY_PARTNER, true);
        ReflectionTestUtils.setField(usr2, "id", u2);

        when(assignmentRepo.findFirstByOrderIdAndActiveTrue(orderId)).thenReturn(Optional.empty());
        when(partnerRepo.findByProfileStatusAndAvailabilityStatusAndCurrentAssignedOrderIdIsNull(
                DeliveryPartnerProfileStatus.ACTIVE, DeliveryAvailabilityStatus.AVAILABLE))
                .thenReturn(List.of(dp1, dp2));
        when(userRepo.findAllById(any())).thenReturn(List.of(usr1, usr2));
        when(partnerRepo.atomicallyReserveIfAvailable(eq(p1Id), eq(orderId), any())).thenReturn(Optional.of(dp1));
        when(assignmentRepo.save(any(DeliveryAssignment.class))).thenAnswer(inv -> {
            DeliveryAssignment a = inv.getArgument(0);
            ReflectionTestUtils.setField(a, "id", new ObjectId().toHexString());
            return a;
        });

        assertThat(service.tryAutoAssignOnOrderReady(order)).isPresent();
        verify(userRepo).findAllById(any());
        verify(userRepo, never()).findById(anyString());
    }

    @Test
    void foodItemsAndMenusAreHiddenWhenParentRestaurantIsAdminSuspended() {
        FoodItemRepository foodRepo = mock(FoodItemRepository.class);
        MenuRepository menuRepo = mock(MenuRepository.class);
        RestaurantRepository restRepo = mock(RestaurantRepository.class);

        FoodItemServiceImpl foodService = new FoodItemServiceImpl(foodRepo, menuRepo, restRepo);
        MenuServiceImpl menuService = new MenuServiceImpl(menuRepo, restRepo, foodRepo);

        String restId = new ObjectId().toHexString();
        String menuId = new ObjectId().toHexString();
        String itemId = new ObjectId().toHexString();

        Restaurant suspended = Restaurant.create(
                "owner1", "Suspended Kitchen", "Desc", List.of("Indian"),
                "Indiranagar", "+91 9000000000", "rest@demo.com", LocalTime.of(9, 0), LocalTime.of(22, 0), true
        );
        ReflectionTestUtils.setField(suspended, "id", restId);
        suspended.suspendByAdmin("admin", "Hygiene hold", Instant.now());

        Menu menu = Menu.create(restId, "Mains", "Main dishes");
        ReflectionTestUtils.setField(menu, "id", menuId);
        FoodItem item = FoodItem.create(restId, menuId, "Paneer Curry", "Desc", "Main", new BigDecimal("220.00"), null, true, true, 15);
        ReflectionTestUtils.setField(item, "id", itemId);

        when(restRepo.findByIdAndActiveTrue(restId)).thenReturn(Optional.of(suspended));
        when(menuRepo.findByIdAndActiveTrue(menuId)).thenReturn(Optional.of(menu));
        when(foodRepo.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> menuService.getActiveMenusByRestaurant(restId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> foodService.getFoodItemsByRestaurant(restId, 0, 10))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> foodService.getFoodItemById(itemId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @RestController
    static class DummyAuthEndpoint {
        @PostMapping("/api/auth/login")
        public String login() {
            return "ok";
        }
    }
}
