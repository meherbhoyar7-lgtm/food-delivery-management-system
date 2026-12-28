package com.fooddelivery.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.DeliveryAddressResponse;
import com.fooddelivery.dto.response.OrderItemResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.OrderStatusHistoryResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantOrderSummaryResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.OrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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

@WebMvcTest(controllers = RestaurantOrderController.class)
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
class RestaurantOperationsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String ownerId;
    private String orderId;
    private String restaurantId;
    private String restaurantToken;
    private String customerToken;
    private String deliveryPartnerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        ownerId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();

        restaurantToken = issueToken(ownerId, "owner@craveroute.demo", Role.RESTAURANT);
        customerToken = issueToken(new ObjectId().toHexString(), "cust@craveroute.demo", Role.CUSTOMER);
        deliveryPartnerToken = issueToken(new ObjectId().toHexString(), "rider@craveroute.demo", Role.DELIVERY_PARTNER);
        adminToken = issueToken(new ObjectId().toHexString(), "admin@craveroute.demo", Role.ADMIN);
    }

    @Test
    void enforcesRoleSecurityAcrossRestaurantOrderEndpoints() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/restaurant/orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/restaurant/orders/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/accept")).andExpect(status().isUnauthorized());

        // Non-RESTAURANT roles blocked -> 403 Forbidden
        for (String token : List.of(customerToken, deliveryPartnerToken, adminToken)) {
            mockMvc.perform(get("/api/restaurant/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/restaurant/orders/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/accept")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/reject")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"Kitchen closed for maintenance\"}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void summaryGroupFilterAcceptRejectValidationAndConflictErrorsReturnExpectedStatusCodes() throws Exception {
        RestaurantOrderSummaryResponse summary = new RestaurantOrderSummaryResponse(
                restaurantId, 5, 2, 1, 1, 0, 0, 4, 1, 0, 0, new BigDecimal("627.90"), "INR"
        );
        when(orderService.getRestaurantOrderSummary(ownerId, restaurantId)).thenReturn(summary);
        when(orderService.getRestaurantOrders(ownerId, null, null, "INCOMING", null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(sampleOrder(OrderStatus.PLACED)), 0, 10, 1, 1, true));
        when(orderService.acceptOrder(eq(ownerId), eq(orderId), any()))
                .thenReturn(sampleOrder(OrderStatus.CONFIRMED));
        when(orderService.rejectOrder(eq(ownerId), eq(orderId), any()))
                .thenReturn(sampleOrder(OrderStatus.REJECTED));

        mockMvc.perform(get("/api/restaurant/orders/summary")
                        .param("restaurantId", restaurantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomingCount").value(2))
                .andExpect(jsonPath("$.completedRevenue").value(627.90));

        mockMvc.perform(get("/api/restaurant/orders")
                        .param("group", "INCOMING")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].orderStatus").value("PLACED"));

        // Accept with empty body works
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"));

        // Reject missing/short reason -> 400 validation error
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"no\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.reason").exists());

        // Reject with valid reason -> 200 REJECTED
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Tandoor oven offline tonight\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("REJECTED"));

        // Ownership forbidden -> 403, Transition conflict -> 409
        when(orderService.acceptOrder(eq(ownerId), eq(orderId), any()))
                .thenThrow(new ForbiddenOperationException("Not owner"));
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isForbidden());

        when(orderService.updateOrderStatus(eq(ownerId), eq(orderId), any()))
                .thenThrow(new ResourceConflictException("Invalid transition"));
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READY_FOR_PICKUP\",\"note\":\"done\"}"))
                .andExpect(status().isConflict());
    }

    private String issueToken(String userId, String email, Role role) {
        User user = User.createWithRole(role.name(), email, "$2a$10$hash", "+91 9000000000", role, true);
        ReflectionTestUtils.setField(user, "id", userId);
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
        return jwtService.generateToken(principal);
    }

    private OrderResponse sampleOrder(OrderStatus status) {
        return new OrderResponse(
                orderId,
                "CR-20261220-RESTOP",
                new ObjectId().toHexString(),
                restaurantId,
                "Bombay Canteen",
                List.of(new OrderItemResponse(new ObjectId().toHexString(), "Biryani", "Biryani", false,
                        new BigDecimal("299.00"), 2, new BigDecimal("598.00"))),
                new BigDecimal("598.00"),
                BigDecimal.ZERO.setScale(2),
                new BigDecimal("29.90"),
                new BigDecimal("627.90"),
                "INR",
                new DeliveryAddressResponse("Aarav", "+91 9876543210", "Flat 101", "", "Bandra", "Mumbai", "Maharashtra", "400050", "India"),
                "",
                PaymentStatus.PENDING,
                status,
                List.of(new OrderStatusHistoryResponse(null, status, ownerId, Role.RESTAURANT, Instant.now(), "Updated")),
                0L,
                Instant.now(),
                Instant.now()
        );
    }
}
