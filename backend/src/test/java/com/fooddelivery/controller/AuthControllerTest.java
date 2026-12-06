package com.fooddelivery.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.request.LoginRequest;
import com.fooddelivery.dto.response.AuthResponse;
import com.fooddelivery.dto.response.UserResponse;
import com.fooddelivery.exception.DuplicateEmailException;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.JwtService;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.service.AuthService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void registerReturns201ForcesCustomerRoleAndNeverExposesPassword() throws Exception {
        UserResponse safeUser = new UserResponse(
                "u-101",
                "Aarav Sharma",
                "aarav@example.com",
                "+91 9876543210",
                Role.CUSTOMER,
                true,
                Instant.parse("2026-12-06T10:00:00Z"),
                Instant.parse("2026-12-06T10:00:00Z")
        );
        when(authService.register(any()))
                .thenReturn(new AuthResponse("jwt.token.value", "Bearer", 86400000L, safeUser));

        // Intentionally attempt privilege escalation with "role": "ADMIN" in JSON
        String payloadWithAttemptedAdminRole = """
                {
                  "fullName": "Aarav Sharma",
                  "email": "aarav@example.com",
                  "password": "StrongPass#2026",
                  "phoneNumber": "+91 9876543210",
                  "role": "ADMIN"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithAttemptedAdminRole))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("jwt.token.value"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("aarav@example.com"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(content().string(not(containsString("StrongPass#2026"))));
    }

    @Test
    void registerRejectsInvalidInputWith400ValidationErrors() throws Exception {
        String invalidPayload = """
                {
                  "fullName": "",
                  "email": "not-an-email",
                  "password": "short",
                  "phoneNumber": "bad"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.fullName").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists())
                .andExpect(jsonPath("$.validationErrors.phoneNumber").exists());
    }

    @Test
    void registerReturns409OnDuplicateEmail() throws Exception {
        when(authService.register(any()))
                .thenThrow(new DuplicateEmailException("An account with this email already exists."));

        String validPayload = """
                {
                  "fullName": "Aarav Sharma",
                  "email": "aarav@example.com",
                  "password": "StrongPass#2026",
                  "phoneNumber": "+91 9876543210"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("An account with this email already exists."));
    }

    @Test
    void loginReturns200WithJwtAndSafeUser() throws Exception {
        UserResponse safeUser = new UserResponse(
                "u-101",
                "Aarav Sharma",
                "aarav@example.com",
                "+91 9876543210",
                Role.CUSTOMER,
                true,
                Instant.now(),
                Instant.now()
        );
        when(authService.login(any()))
                .thenReturn(new AuthResponse("login.jwt.token", "Bearer", 86400000L, safeUser));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("aarav@example.com", "StrongPass#2026"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("login.jwt.token"))
                .andExpect(jsonPath("$.user.password").doesNotExist());
    }

    @Test
    void loginReturns401OnBadCredentials() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Invalid credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("aarav@example.com", "wrong"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void loginReturns403ForInactiveAccount() throws Exception {
        when(authService.login(any())).thenThrow(new DisabledException("Account is disabled"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("aarav@example.com", "StrongPass#2026"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Account is inactive. Please contact support."));
    }
}
