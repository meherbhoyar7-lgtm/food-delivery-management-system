package com.fooddelivery.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.NotificationResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UnreadNotificationCountResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.NotificationService;
import java.time.Instant;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = NotificationController.class)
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
class NotificationAndErrorSanitizationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String customerId;
    private String notificationId;
    private String customerToken;

    @BeforeEach
    void setUp() {
        customerId = new ObjectId().toHexString();
        notificationId = new ObjectId().toHexString();

        User customer = User.createWithRole(
                "Aarav", "aarav@craveroute.com", "hash", "+91 9876543210", Role.CUSTOMER, true
        );
        ReflectionTestUtils.setField(customer, "id", customerId);
        UserPrincipal principal = new UserPrincipal(customer);
        when(userDetailsService.loadUserByUsername("aarav@craveroute.com")).thenReturn(principal);
        customerToken = jwtService.generateToken(principal);
    }

    @Test
    void notificationEndpointsEnforceAuthOwnershipPaginationAndSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());

        NotificationResponse dto = new NotificationResponse(
                notificationId, customerId, Role.CUSTOMER, NotificationType.ORDER_PLACED,
                "Order placed", "Your order CR-1 is placed", "ORDER", new ObjectId().toHexString(),
                false, null, Instant.now()
        );
        when(notificationService.getMyNotifications(eq(customerId), eq(false), eq(null), eq(0), eq(20)))
                .thenReturn(new PagedResponse<>(List.of(dto), 0, 20, 1L, 1, true));
        when(notificationService.getUnreadCount(customerId))
                .thenReturn(new UnreadNotificationCountResponse(4L));
        when(notificationService.markAsRead(customerId, notificationId))
                .thenReturn(new NotificationResponse(
                        notificationId, customerId, Role.CUSTOMER, NotificationType.ORDER_PLACED,
                        "Order placed", "Your order CR-1 is placed", "ORDER", dto.relatedEntityId(),
                        true, Instant.now(), dto.createdAt()
                ));
        when(notificationService.markAllAsRead(customerId)).thenReturn(4L);
        doNothing().when(notificationService).deleteNotification(customerId, notificationId);

        mockMvc.perform(get("/api/notifications")
                        .param("read", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(jsonPath("$.content[0].id").value(notificationId));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(4));

        mockMvc.perform(patch("/api/notifications/{id}/read", notificationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(patch("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(4));

        mockMvc.perform(delete("/api/notifications/{id}", notificationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isNoContent());

        // Cross-user notification access returns 403 Forbidden
        doThrow(new ForbiddenOperationException("You do not have permission to access this notification."))
                .when(notificationService).markAsRead(customerId, notificationId);
        mockMvc.perform(patch("/api/notifications/{id}/read", notificationId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void databaseAndMethodErrorsAreSanitizedWithoutLeakingInternalDetailsOrStackTraces() throws Exception {
        // Unsupported HTTP method -> 405
        mockMvc.perform(post("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));

        // MongoDB connectivity outage -> 503 sanitized without URI/cluster details
        when(notificationService.getUnreadCount(customerId))
                .thenThrow(new DataAccessResourceFailureException(
                        "mongodb+srv://food_app_user:secret@cluster0.mongodb.net timed out"));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Database service is temporarily unavailable. Please try again later."))
                .andExpect(content().string(not(containsString("mongodb+srv"))))
                .andExpect(content().string(not(containsString("food_app_user"))))
                .andExpect(content().string(not(containsString("Exception"))));

        // Non-connectivity DB failure -> 500 sanitized
        when(notificationService.markAllAsRead(customerId))
                .thenThrow(new DataRetrievalFailureException("Collection notifications query failed with internal stack"));
        mockMvc.perform(patch("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("A database operation could not be completed."))
                .andExpect(content().string(not(containsString("Collection notifications"))));
    }
}
