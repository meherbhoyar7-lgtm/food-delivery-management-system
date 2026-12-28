package com.fooddelivery.controller;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse.DeliverySummary;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse.PaymentSummary;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse.RevenueSummary;
import com.fooddelivery.dto.response.AdminAuditLogResponse;
import com.fooddelivery.dto.response.AdminOrderDetailResponse;
import com.fooddelivery.dto.response.AdminRestaurantResponse;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.AdminAnalyticsService;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.AdminRestaurantService;
import com.fooddelivery.service.AdminUserService;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.DeliveryPartnerService;
import com.fooddelivery.service.OrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
        AdminUserController.class,
        AdminRestaurantController.class,
        AdminOrderController.class,
        AdminDeliveryController.class,
        AdminAnalyticsController.class,
        AdminAuditLogController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        JjwtServiceImpl.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==",
        "app.jwt.expiration=3600000"
})
class AdminPhase8ControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private AdminUserService adminUserService;

    @MockitoBean
    private AdminRestaurantService adminRestaurantService;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private DeliveryPartnerService deliveryPartnerService;

    @MockitoBean
    private DeliveryAssignmentService deliveryAssignmentService;

    @MockitoBean
    private AdminAnalyticsService adminAnalyticsService;

    @MockitoBean
    private AdminAuditService adminAuditService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String adminId;
    private String customerId;
    private String restaurantId;
    private String orderId;
    private String partnerId;

    private String adminToken;
    private String customerToken;
    private String restaurantToken;
    private String partnerToken;

    @BeforeEach
    void setUp() {
        adminId = new ObjectId().toHexString();
        customerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        partnerId = new ObjectId().toHexString();

        User adminUser = User.createWithRole("Super Admin", "admin@craveroute.com", "secret-hash-ignored", "+91 9000000000", Role.ADMIN, true);
        ReflectionTestUtils.setField(adminUser, "id", adminId);
        UserPrincipal adminPrincipal = new UserPrincipal(adminUser);

        User customerUser = User.createWithRole("Customer One", "cust@craveroute.com", "hash", "+91 9000000001", Role.CUSTOMER, true);
        ReflectionTestUtils.setField(customerUser, "id", customerId);
        UserPrincipal customerPrincipal = new UserPrincipal(customerUser);

        User ownerUser = User.createWithRole("Owner One", "owner@craveroute.com", "hash", "+91 9000000002", Role.RESTAURANT, true);
        ReflectionTestUtils.setField(ownerUser, "id", new ObjectId().toHexString());
        UserPrincipal ownerPrincipal = new UserPrincipal(ownerUser);

        User partnerUser = User.createWithRole("Partner One", "partner@craveroute.com", "hash", "+91 9000000003", Role.DELIVERY_PARTNER, true);
        ReflectionTestUtils.setField(partnerUser, "id", new ObjectId().toHexString());
        UserPrincipal partnerPrincipal = new UserPrincipal(partnerUser);

        when(userDetailsService.loadUserByUsername("admin@craveroute.com")).thenReturn(adminPrincipal);
        when(userDetailsService.loadUserByUsername("cust@craveroute.com")).thenReturn(customerPrincipal);
        when(userDetailsService.loadUserByUsername("owner@craveroute.com")).thenReturn(ownerPrincipal);
        when(userDetailsService.loadUserByUsername("partner@craveroute.com")).thenReturn(partnerPrincipal);

        adminToken = jwtService.generateToken(adminPrincipal);
        customerToken = jwtService.generateToken(customerPrincipal);
        restaurantToken = jwtService.generateToken(ownerPrincipal);
        partnerToken = jwtService.generateToken(partnerPrincipal);
    }

    @Test
    void nonAdminAndAnonymousRequestsAreRejectedWith401And403() throws Exception {
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/analytics/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/audit-logs")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/restaurants").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/analytics/overview").header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit-logs").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminUsersAndRestaurantsEndpointsWorkAndNeverExposePasswords() throws Exception {
        UserResponse safeUser = new UserResponse(
                customerId, "Customer One", "cust@craveroute.com", "+91 9000000001",
                Role.CUSTOMER, false, Instant.now(), Instant.now()
        );
        when(adminUserService.getUsers("cust", Role.CUSTOMER, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(safeUser), 0, 10, 1L, 1, true));
        when(adminUserService.updateUserActiveStatus(eq(adminId), eq(customerId), any()))
                .thenReturn(safeUser);

        mockMvc.perform(get("/api/admin/users")
                        .param("keyword", "cust")
                        .param("role", "CUSTOMER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("cust@craveroute.com"))
                .andExpect(content().string(not(containsString("password"))));

        mockMvc.perform(patch("/api/admin/users/{id}/status", customerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false,\"reason\":\"Verified user request\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Validation 400 when suspension reason is too short
        mockMvc.perform(patch("/api/admin/restaurants/{id}/suspend", restaurantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"No\"}"))
                .andExpect(status().isBadRequest());

        AdminRestaurantResponse suspendedRest = new AdminRestaurantResponse(
                restaurantId, new ObjectId().toHexString(), "Biryani House", "Desc", List.of("Biryani"),
                "Indiranagar", "Indiranagar", "Bengaluru", "Karnataka", "India", "560038",
                "+91 9811112222", "owner@biryani.com", LocalTime.of(9, 0), LocalTime.of(23, 0),
                4.5, true, false, true, "Hygiene review", Instant.now(), adminId, Instant.now(), Instant.now()
        );
        when(adminRestaurantService.suspendRestaurant(eq(adminId), eq(restaurantId), any()))
                .thenReturn(suspendedRest);

        mockMvc.perform(patch("/api/admin/restaurants/{id}/suspend", restaurantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Pending kitchen hygiene verification\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminSuspended").value(true))
                .andExpect(jsonPath("$.acceptingOrders").value(false));
    }

    @Test
    void adminOrdersDeliveryAnalyticsAndAuditLogEndpointsRespondCleanly() throws Exception {
        OrderResponse orderDto = new OrderResponse(
                orderId, "CR-20261220-OVR001", customerId, restaurantId, "Royal Kitchen",
                List.of(), new BigDecimal("350.00"), new BigDecimal("40.00"), new BigDecimal("17.50"),
                new BigDecimal("407.50"), "INR", null, null, PaymentStatus.PAID, OrderStatus.CANCELLED,
                List.of(), 1L, Instant.now(), Instant.now()
        );
        when(orderService.getAdminOrderDetailOverview(orderId))
                .thenReturn(new AdminOrderDetailResponse(orderDto, List.of(), null));
        when(orderService.overrideAdminOrderStatus(eq(adminId), eq(orderId), any()))
                .thenReturn(orderDto);

        mockMvc.perform(get("/api/admin/orders/{id}/overview", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.orderNumber").value("CR-20261220-OVR001"));

        mockMvc.perform(patch("/api/admin/orders/{id}/override-status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"CANCELLED\",\"reason\":\"Merchant closed due to power outage\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("CANCELLED"));

        DeliveryPartnerResponse partnerDto = new DeliveryPartnerResponse(
                partnerId, new ObjectId().toHexString(), "Ravi Kumar", "+91 9876500000",
                VehicleType.BIKE, "KA01AB1234", "Bengaluru", DeliveryPartnerProfileStatus.ACTIVE,
                DeliveryAvailabilityStatus.BUSY, orderId, Instant.now(), 14L, "Active", Instant.now(), Instant.now()
        );
        when(deliveryPartnerService.getAllPartners(eq("Ravi"), eq(DeliveryPartnerProfileStatus.ACTIVE), eq(null), eq(0), eq(10)))
                .thenReturn(new PagedResponse<>(List.of(partnerDto), 0, 10, 1L, 1, true));
        DeliveryAssignmentResponse assignmentDto = new DeliveryAssignmentResponse(
                new ObjectId().toHexString(), orderId, "CR-20261220-OVR001", restaurantId, customerId,
                partnerId, DeliveryAssignmentStatus.ASSIGNED, true, Instant.now(), null, null, null, null,
                List.of(), 0L, Instant.now(), Instant.now()
        );
        when(deliveryAssignmentService.getActiveAssignmentByPartnerIdForAdmin(partnerId))
                .thenReturn(assignmentDto);

        mockMvc.perform(get("/api/admin/delivery-partners")
                        .param("keyword", "Ravi")
                        .param("profileStatus", "ACTIVE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Ravi Kumar"));

        mockMvc.perform(get("/api/admin/delivery-partners/{partnerId}/active-assignment", partnerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryPartnerId").value(partnerId));

        AdminAnalyticsOverviewResponse analyticsDto = new AdminAnalyticsOverviewResponse(
                null, null, 200L, 195L, Map.of(Role.CUSTOMER, 150L),
                100L, 98L, 1L, 20L, 18L, 10L, 12L, Map.of(OrderStatus.DELIVERED, 10L),
                new BigDecimal("4800.00"), new BigDecimal("4000.00"),
                new RevenueSummary("INR", new BigDecimal("4800.00"), new BigDecimal("4000.00"), new BigDecimal("250.00"), new BigDecimal("3750.00")),
                new PaymentSummary(15L, 10L, 2L, 3L, 0L, 1L, new BigDecimal("600.00"), new BigDecimal("16.67")),
                new DeliverySummary(10L, 1L, 8L, 1L, 0L, new BigDecimal("80.00"), Map.of())
        );
        when(adminAnalyticsService.getOverview(any(), any())).thenReturn(analyticsDto);

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revenue.netRevenue").value(3750.00));

        AdminAuditLogResponse auditDto = new AdminAuditLogResponse(
                new ObjectId().toHexString(), adminId, AdminAuditActionType.ORDER_STATUS_OVERRIDDEN,
                "ORDER", orderId, Instant.now(), true, "Override recorded", Map.of("targetStatus", "CANCELLED")
        );
        when(adminAuditService.getAuditLogs(any(), any(), any(), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PagedResponse<>(List.of(auditDto), 0, 20, 1L, 1, true));

        mockMvc.perform(get("/api/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].actionType").value("ORDER_STATUS_OVERRIDDEN"));
    }
}
