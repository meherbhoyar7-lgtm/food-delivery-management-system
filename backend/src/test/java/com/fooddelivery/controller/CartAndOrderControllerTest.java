package com.fooddelivery.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.CartItemResponse;
import com.fooddelivery.dto.response.CartResponse;
import com.fooddelivery.dto.response.DeliveryAddressResponse;
import com.fooddelivery.dto.response.OrderItemResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.OrderStatusHistoryResponse;
import com.fooddelivery.dto.response.OrderTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.CartService;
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

@WebMvcTest(controllers = {
        CartController.class,
        CustomerOrderController.class,
        RestaurantOrderController.class,
        AdminOrderController.class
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
class CartAndOrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String customerId;
    private String ownerId;
    private String adminId;
    private String restaurantId;
    private String foodItemId;
    private String orderId;
    private String customerToken;
    private String restaurantToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        customerId = new ObjectId().toHexString();
        ownerId = new ObjectId().toHexString();
        adminId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        foodItemId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();

        customerToken = issueToken(customerId, "cust@example.com", Role.CUSTOMER);
        restaurantToken = issueToken(ownerId, "owner@example.com", Role.RESTAURANT);
        adminToken = issueToken(adminId, "admin@example.com", Role.ADMIN);
    }

    @Test
    void cartEndpointsRequireCustomerRoleValidatePayloadsAndHandle409Conflicts() throws Exception {
        CartResponse sampleCart = sampleCartResponse();
        when(cartService.getCart(customerId)).thenReturn(sampleCart);
        when(cartService.addItem(eq(customerId), any())).thenReturn(sampleCart);
        when(cartService.updateItemQuantity(eq(customerId), eq(foodItemId), any())).thenReturn(sampleCart);
        when(cartService.removeItem(customerId, foodItemId)).thenReturn(sampleCart);
        when(cartService.clearCart(customerId)).thenReturn(CartResponse.emptyForCustomer(customerId));

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());

        // Non-customer role -> 403
        mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isForbidden());

        // Customer gets cart -> 200
        mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(customerId));

        // Zero quantity validation -> 400
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foodItemId\":\"" + foodItemId + "\",\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.quantity").exists());

        // Valid add / update / delete / clear -> 200
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foodItemId\":\"" + foodItemId + "\",\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(598.0));

        mockMvc.perform(patch("/api/cart/items/" + foodItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/cart/items/" + foodItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/cart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItemCount").value(0));

        // Different restaurant conflict -> 409
        when(cartService.addItem(eq(customerId), any()))
                .thenThrow(new ResourceConflictException("Different restaurant conflict"));
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"foodItemId\":\"" + foodItemId + "\",\"quantity\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void customerOrderCheckoutTrackingCancellationAndValidationWork() throws Exception {
        OrderResponse order = sampleOrderResponse(OrderStatus.PLACED);
        when(orderService.placeOrder(eq(customerId), any())).thenReturn(order);
        when(orderService.getCustomerOrders(customerId, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(order), 0, 10, 1, 1, true));
        when(orderService.getCustomerOrderById(customerId, orderId)).thenReturn(order);
        when(orderService.cancelOrder(eq(customerId), eq(orderId), any()))
                .thenReturn(sampleOrderResponse(OrderStatus.CANCELLED));
        when(orderService.trackCustomerOrder(customerId, orderId))
                .thenReturn(new OrderTrackingResponse(
                        orderId, "CR-20261220-ABCDEF", restaurantId, "Spice Garden",
                        OrderStatus.PLACED, PaymentStatus.PENDING, List.of(), Instant.now(), Instant.now()
                ));

        // Restaurant user blocked from customer checkout -> 403
        String checkoutPayload = """
                {
                  "deliveryAddress": {
                    "recipientName": "Aarav Sharma",
                    "contactPhone": "+91 9876543210",
                    "addressLine1": "Flat 402, Sea Breeze, Pali Hill",
                    "city": "Mumbai",
                    "state": "Maharashtra",
                    "postalCode": "400050"
                  },
                  "customerNotes": "Leave at door"
                }
                """;
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkoutPayload))
                .andExpect(status().isForbidden());

        // Customer checkout -> 201
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .header("Idempotency-Key", "req-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkoutPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value("CR-20261220-ABCDEF"));

        // Malformed empty delivery address -> 400
        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryAddress\":{\"recipientName\":\"\",\"city\":\"\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").exists());

        mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderId));

        mockMvc.perform(get("/api/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/orders/" + orderId + "/track").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStatus").value("PLACED"));

        // Cancel works cleanly even with empty body
        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("CANCELLED"));
    }

    @Test
    void restaurantAndAdminOrderEndpointsEnforceRoleAuthorization() throws Exception {
        OrderResponse order = sampleOrderResponse(OrderStatus.CONFIRMED);
        when(orderService.getRestaurantOrders(ownerId, null, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(order), 0, 10, 1, 1, true));
        when(orderService.getRestaurantOrderById(ownerId, orderId)).thenReturn(order);
        when(orderService.updateOrderStatus(eq(ownerId), eq(orderId), any())).thenReturn(order);

        when(orderService.getAdminOrders(null, null, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(order), 0, 10, 1, 1, true));
        when(orderService.getAdminOrderById(orderId)).thenReturn(order);

        // Customer blocked from restaurant/admin endpoints -> 403
        mockMvc.perform(get("/api/restaurant/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isForbidden());

        // Restaurant endpoints succeed
        mockMvc.perform(get("/api/restaurant/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderId));
        mockMvc.perform(get("/api/restaurant/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/restaurant/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\",\"note\":\"Accepted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"));

        // Admin endpoints succeed
        mockMvc.perform(get("/api/admin/orders").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(orderId));
        mockMvc.perform(get("/api/admin/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private String issueToken(String userId, String email, Role role) {
        User user = User.createWithRole(role.name(), email, "$2a$10$hash", "+91 9000000000", role, true);
        ReflectionTestUtils.setField(user, "id", userId);
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
        return jwtService.generateToken(principal);
    }

    private CartResponse sampleCartResponse() {
        return new CartResponse(
                new ObjectId().toHexString(),
                customerId,
                restaurantId,
                "Spice Garden",
                List.of(new CartItemResponse(foodItemId, "Biryani", 2, new BigDecimal("299.00"), new BigDecimal("598.00"))),
                new BigDecimal("598.00"),
                2,
                new BigDecimal("598.00"),
                1L,
                Instant.now(),
                Instant.now()
        );
    }

    private OrderResponse sampleOrderResponse(OrderStatus status) {
        return new OrderResponse(
                orderId,
                "CR-20261220-ABCDEF",
                customerId,
                restaurantId,
                "Spice Garden",
                List.of(new OrderItemResponse(foodItemId, "Biryani", "Biryani", false, new BigDecimal("299.00"), 2, new BigDecimal("598.00"))),
                new BigDecimal("598.00"),
                BigDecimal.ZERO.setScale(2),
                new BigDecimal("29.90"),
                new BigDecimal("627.90"),
                "INR",
                new DeliveryAddressResponse("Aarav Sharma", "+91 9876543210", "Flat 402", "", "Bandra West", "Mumbai", "Maharashtra", "400050", "India"),
                "Leave at door",
                PaymentStatus.PENDING,
                status,
                List.of(new OrderStatusHistoryResponse(null, status, customerId, Role.CUSTOMER, Instant.now(), "Order placed")),
                0L,
                Instant.now(),
                Instant.now()
        );
    }
}
