package com.fooddelivery.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.dto.response.HealthResponse;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.JwtService;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.service.HealthService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthService healthService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void getHealthReturns200WhenDatabaseIsUp() throws Exception {
        HealthResponse upResponse = new HealthResponse(
                "UP",
                "food-delivery-backend",
                "food_delivery_db",
                "UP",
                12L,
                Instant.parse("2026-12-06T09:30:00Z")
        );
        when(healthService.checkHealth()).thenReturn(upResponse);

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("food_delivery_db"))
                .andExpect(jsonPath("$.databaseStatus").value("UP"))
                .andExpect(jsonPath("$.pingLatencyMs").value(12));
    }

    @Test
    void getHealthReturns503WhenDatabaseIsDown() throws Exception {
        HealthResponse downResponse = new HealthResponse(
                "DOWN",
                "food-delivery-backend",
                "food_delivery_db",
                "DOWN",
                250L,
                Instant.parse("2026-12-06T09:30:00Z")
        );
        when(healthService.checkHealth()).thenReturn(downResponse);

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.database").value("food_delivery_db"))
                .andExpect(jsonPath("$.databaseStatus").value("DOWN"));
    }

    @Test
    void getHealthSanitizesUnexpectedExceptions() throws Exception {
        when(healthService.checkHealth()).thenThrow(new IllegalStateException("internal sensitive message"));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected internal error occurred."))
                .andExpect(jsonPath("$.path").value("/api/health"));
    }
}
