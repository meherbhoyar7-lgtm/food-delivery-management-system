package com.fooddelivery.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.DeliveryPartnerResponse;
import com.fooddelivery.dto.response.DeliveryPartnerSummaryResponse;
import com.fooddelivery.dto.response.OrderDeliveryTrackingResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.DeliveryPartnerService;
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
        DeliveryPartnerController.class,
        DeliveryAssignmentController.class,
        AdminDeliveryController.class,
        RestaurantDeliveryController.class,
        DeliveryTrackingController.class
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
class DeliveryControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private DeliveryPartnerService partnerService;

    @MockitoBean
    private DeliveryAssignmentService assignmentService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String customerId;
    private String ownerId;
    private String partnerUserId;
    private String adminId;
    private String partnerId;
    private String orderId;
    private String assignmentId;

    private String customerToken;
    private String restaurantToken;
    private String partnerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        customerId = new ObjectId().toHexString();
        ownerId = new ObjectId().toHexString();
        partnerUserId = new ObjectId().toHexString();
        adminId = new ObjectId().toHexString();
        partnerId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        assignmentId = new ObjectId().toHexString();

        customerToken = issueToken(customerId, "cust@example.com", Role.CUSTOMER);
        restaurantToken = issueToken(ownerId, "owner@example.com", Role.RESTAURANT);
        partnerToken = issueToken(partnerUserId, "rider@example.com", Role.DELIVERY_PARTNER);
        adminToken = issueToken(adminId, "admin@example.com", Role.ADMIN);
    }

    @Test
    void enforcesRoleMatrixAcrossDeliveryPartnerAdminAndRestaurantEndpoints() throws Exception {
        DeliveryPartnerResponse partnerDto = new DeliveryPartnerResponse(
                partnerId, partnerUserId, "Vikram Rider", "+91 9811111111", VehicleType.BIKE,
                "KA01AB1234", "Bengaluru", DeliveryPartnerProfileStatus.ACTIVE,
                DeliveryAvailabilityStatus.AVAILABLE, null, null, 0L, null, Instant.now(), Instant.now()
        );
        DeliveryAssignmentResponse assignDto = new DeliveryAssignmentResponse(
                assignmentId, orderId, "CR-20261220-DEL1", new ObjectId().toHexString(), customerId,
                partnerId, DeliveryAssignmentStatus.ASSIGNED, true, Instant.now(), null, null, null,
                null, List.of(), 0L, Instant.now(), Instant.now()
        );

        when(partnerService.createProfile(eq(partnerUserId), any())).thenReturn(partnerDto);
        when(partnerService.updateAvailability(eq(partnerUserId), any())).thenReturn(partnerDto);
        when(assignmentService.acceptAssignment(partnerUserId, assignmentId)).thenReturn(assignDto);
        when(assignmentService.getRestaurantAssignments(ownerId, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(assignDto), 0, 10, 1, 1, true));
        when(assignmentService.assignByAdmin(eq(adminId), any())).thenReturn(assignDto);
        when(assignmentService.reassignByAdmin(eq(adminId), eq(assignmentId), any())).thenReturn(assignDto);
        when(partnerService.updatePartnerProfileStatus(eq(partnerId), any())).thenReturn(partnerDto);

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/delivery/profile")).andExpect(status().isUnauthorized());

        // Customer blocked from delivery partner, restaurant, and admin delivery APIs -> 403
        mockMvc.perform(post("/api/delivery/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleType\":\"BIKE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/delivery-partners")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/restaurant/delivery-assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Delivery partner endpoints succeed -> 201 / 200
        mockMvc.perform(post("/api/delivery/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleType\":\"BIKE\",\"vehicleNumber\":\"KA01AB1234\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(partnerId));

        mockMvc.perform(patch("/api/delivery/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"availabilityStatus\":\"AVAILABLE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/delivery/assignments/" + assignmentId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assignmentId));

        // Restaurant endpoint succeeds -> 200
        mockMvc.perform(get("/api/restaurant/delivery-assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(assignmentId));

        // Admin endpoints succeed -> 200 / 201
        mockMvc.perform(patch("/api/admin/delivery-partners/" + partnerId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"profileStatus\":\"ACTIVE\",\"reason\":\"Approved\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/delivery-assignments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + orderId + "\",\"partnerId\":\"" + partnerId + "\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/admin/delivery-assignments/" + assignmentId + "/reassign")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Reassigning rider\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void multiRoleOrderDeliveryTrackingEnforcesOwnershipPerRole() throws Exception {
        OrderDeliveryTrackingResponse tracking = new OrderDeliveryTrackingResponse(
                orderId, "CR-20261220-DEL1", OrderStatus.OUT_FOR_DELIVERY, assignmentId,
                DeliveryAssignmentStatus.PICKED_UP,
                new DeliveryPartnerSummaryResponse(partnerId, "Vikram Rider", "+91 9811111111",
                        VehicleType.BIKE, "KA01AB1234", "Bengaluru"),
                Instant.now(), Instant.now(), Instant.now(), null,
                false, OrderDeliveryTrackingResponse.LIVE_TRACKING_UNAVAILABLE_MESSAGE, List.of()
        );

        when(assignmentService.getDeliveryTrackingForOrder(customerId, Role.CUSTOMER, orderId)).thenReturn(tracking);
        when(assignmentService.getDeliveryTrackingForOrder(ownerId, Role.RESTAURANT, orderId)).thenReturn(tracking);
        when(assignmentService.getDeliveryTrackingForOrder(partnerUserId, Role.DELIVERY_PARTNER, orderId)).thenReturn(tracking);
        when(assignmentService.getDeliveryTrackingForOrder(adminId, Role.ADMIN, orderId)).thenReturn(tracking);

        mockMvc.perform(get("/api/orders/" + orderId + "/delivery").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveTrackingAvailable").value(false));
        mockMvc.perform(get("/api/orders/" + orderId + "/delivery").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/orders/" + orderId + "/delivery").header(HttpHeaders.AUTHORIZATION, "Bearer " + partnerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/orders/" + orderId + "/delivery").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        when(assignmentService.getDeliveryTrackingForOrder(customerId, Role.CUSTOMER, orderId))
                .thenThrow(new ForbiddenOperationException("Forbidden"));
        mockMvc.perform(get("/api/orders/" + orderId + "/delivery").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    private String issueToken(String userId, String email, Role role) {
        User user = User.createWithRole(role.name(), email, "$2a$10$hash", "+91 9000000000", role, true);
        ReflectionTestUtils.setField(user, "id", userId);
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
        return jwtService.generateToken(principal);
    }
}
