package com.fooddelivery.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.UserService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Verifies real JWT filter authentication, 401 unauthorized handling,
 * protected /api/users/me response safety, and RBAC rules across all 4 roles.
 */
@WebMvcTest(controllers = {UserController.class, SecurityAndUserControllerTest.RoleProbeController.class})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        JjwtServiceImpl.class,
        SecurityAndUserControllerTest.RoleProbeController.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==",
        "app.jwt.expiration=3600000"
})
class SecurityAndUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    /**
     * Test-only probe endpoints validating SecurityConfig URL authorization rules
     * for all four roles without adding premature production modules.
     */
    @RestController
    static class RoleProbeController {
        @GetMapping("/api/customer/probe")
        public String customerProbe() {
            return "customer-ok";
        }

        @GetMapping("/api/restaurant/probe")
        public String restaurantProbe() {
            return "restaurant-ok";
        }

        @GetMapping("/api/delivery/probe")
        public String deliveryProbe() {
            return "delivery-ok";
        }

        @GetMapping("/api/admin/probe")
        public String adminProbe() {
            return "admin-ok";
        }
    }

    @Test
    void getCurrentUserRequiresAuthenticationAndReturns401WithoutToken() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication is required to access this resource."));
    }

    @Test
    void getCurrentUserRejectsMalformedJwtWith401() throws Exception {
        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getCurrentUserRejectsDeactivatedUserTokenWith401() throws Exception {
        User inactiveUser = User.createWithRole(
                "Inactive User",
                "inactive@example.com",
                "$2a$10$secretHash",
                "+91 9876543210",
                Role.CUSTOMER,
                false
        );
        ReflectionTestUtils.setField(inactiveUser, "id", "u-inactive");
        UserPrincipal inactivePrincipal = new UserPrincipal(inactiveUser);

        String token = jwtService.generateToken(inactivePrincipal);
        when(userDetailsService.loadUserByUsername("inactive@example.com")).thenReturn(inactivePrincipal);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCurrentUserWithValidJwtReturnsProfileWithoutPasswordHash() throws Exception {
        String bcryptHash = "$2a$10$abcdefghijklmnopqrstuvABCDEFGH12345678901234567890";
        User user = User.createCustomer("Aarav Sharma", "aarav@example.com", bcryptHash, "+91 9876543210");
        ReflectionTestUtils.setField(user, "id", "u-101");
        UserPrincipal principal = new UserPrincipal(user);

        String token = jwtService.generateToken(principal);
        when(userDetailsService.loadUserByUsername("aarav@example.com")).thenReturn(principal);
        when(userService.getCurrentUser("aarav@example.com")).thenReturn(new UserResponse(
                "u-101",
                "Aarav Sharma",
                "aarav@example.com",
                "+91 9876543210",
                Role.CUSTOMER,
                true,
                Instant.now(),
                Instant.now()
        ));

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("u-101"))
                .andExpect(jsonPath("$.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(content().string(not(containsString(bcryptHash))));
    }

    @Test
    void roleBasedAuthorizationEnforcesAccessAcrossAllFourRoles() throws Exception {
        String customerToken = registerPrincipalForRole("cust@example.com", Role.CUSTOMER);
        String restaurantToken = registerPrincipalForRole("rest@example.com", Role.RESTAURANT);
        String deliveryToken = registerPrincipalForRole("driver@example.com", Role.DELIVERY_PARTNER);
        String adminToken = registerPrincipalForRole("admin@example.com", Role.ADMIN);

        // Customer access vs forbidden routes
        mockMvc.perform(get("/api/customer/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/restaurant/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mockMvc.perform(get("/api/delivery/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Restaurant access vs forbidden routes
        mockMvc.perform(get("/api/restaurant/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isForbidden());

        // Delivery partner access vs forbidden routes
        mockMvc.perform(get("/api/delivery/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + deliveryToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/customer/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + deliveryToken))
                .andExpect(status().isForbidden());

        // Admin access vs forbidden routes
        mockMvc.perform(get("/api/admin/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/customer/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    private String registerPrincipalForRole(String email, Role role) {
        User user = User.createWithRole(role.name(), email, "$2a$10$hash", "+91 9000000000", role, true);
        ReflectionTestUtils.setField(user, "id", "id-" + role.name());
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
        return jwtService.generateToken(principal);
    }
}
