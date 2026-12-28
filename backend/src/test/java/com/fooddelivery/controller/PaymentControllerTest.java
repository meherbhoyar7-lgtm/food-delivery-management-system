package com.fooddelivery.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.CreatePaymentOrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.PaymentResponse;
import com.fooddelivery.dto.response.WebhookAckResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidPaymentSignatureException;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.PaymentService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
        PaymentController.class,
        PaymentWebhookController.class,
        AdminPaymentController.class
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
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String customerId;
    private String ownerId;
    private String adminId;
    private String orderId;
    private String paymentId;
    private String customerToken;
    private String restaurantToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        customerId = new ObjectId().toHexString();
        ownerId = new ObjectId().toHexString();
        adminId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        paymentId = new ObjectId().toHexString();

        customerToken = issueToken(customerId, "cust@example.com", Role.CUSTOMER);
        restaurantToken = issueToken(ownerId, "owner@example.com", Role.RESTAURANT);
        adminToken = issueToken(adminId, "admin@example.com", Role.ADMIN);
    }

    @Test
    void paymentEndpointsEnforceJwtRolesOwnershipAndValidation() throws Exception {
        CreatePaymentOrderResponse createdOrder = new CreatePaymentOrderResponse(
                paymentId, "PAY-20261220-001", orderId, "CR-20261220-001",
                "order_Rzp1", new BigDecimal("499.50"), 49950L, "INR",
                "rzp_test_CraveRoute123", PaymentLifecycleStatus.CREATED, "RAZORPAY", false
        );
        PaymentResponse captured = samplePayment(PaymentLifecycleStatus.CAPTURED);

        when(paymentService.createRazorpayOrder(eq(customerId), any())).thenReturn(createdOrder);
        when(paymentService.verifyPayment(eq(customerId), any())).thenReturn(captured);
        when(paymentService.getCustomerPayment(customerId, paymentId)).thenReturn(captured);
        when(paymentService.getCustomerOrderPayments(customerId, orderId)).thenReturn(List.of(captured));

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/payments/create-order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + orderId + "\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payments/" + paymentId))
                .andExpect(status().isUnauthorized());

        // Restaurant role blocked from customer payments -> 403
        mockMvc.perform(post("/api/payments/create-order")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + orderId + "\"}"))
                .andExpect(status().isForbidden());

        // Customer create-order -> 201 Created without secret
        mockMvc.perform(post("/api/payments/create-order")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + orderId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.keyId").value("rzp_test_CraveRoute123"))
                .andExpect(jsonPath("$.amountPaise").value(49950));

        // Customer verify -> 200 OK
        mockMvc.perform(post("/api/payments/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayOrderId\":\"order_Rzp1\",\"razorpayPaymentId\":\"pay_Rzp1\",\"razorpaySignature\":\"sig_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CAPTURED"));

        // Customer reads own payment & order payments
        mockMvc.perform(get("/api/payments/" + paymentId).header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paymentId));
        mockMvc.perform(get("/api/orders/" + orderId + "/payments").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(paymentId));

        // Cross-customer access forbidden -> 403
        when(paymentService.getCustomerPayment(customerId, paymentId))
                .thenThrow(new ForbiddenOperationException("Forbidden"));
        mockMvc.perform(get("/api/payments/" + paymentId).header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void webhookAllowsNoJwtPreservesExactRawBodyAndRejectsInvalidSignatures() throws Exception {
        String exactRawPayload = "{\"event\":\"payment.captured\",\n  \"payload\":{}}\n";
        when(paymentService.processWebhook(eq(exactRawPayload), eq("valid_wh_sig"), eq("evt_001")))
                .thenReturn(new WebhookAckResponse("PROCESSED", "hdr:evt_001", "payment.captured", true));
        when(paymentService.processWebhook(any(), eq("bad_wh_sig"), any()))
                .thenThrow(new InvalidPaymentSignatureException("Invalid webhook signature"));

        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "valid_wh_sig")
                        .header("X-Razorpay-Event-Id", "evt_001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exactRawPayload.getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(true));

        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "bad_wh_sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"payment.captured\"}".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void adminPaymentListingAndRefundEndpointsEnforceAdminRoleAndValidation() throws Exception {
        PaymentResponse refunded = samplePayment(PaymentLifecycleStatus.PARTIALLY_REFUNDED);
        when(paymentService.getAdminPayments(null, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(refunded), 0, 10, 1, 1, true));
        when(paymentService.getAdminPayment(paymentId)).thenReturn(refunded);
        when(paymentService.initiateRefund(eq(adminId), eq(paymentId), any())).thenReturn(refunded);

        // Customer blocked from admin endpoints -> 403
        mockMvc.perform(get("/api/admin/payments").header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/payments/" + paymentId + "/refund")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100.00,\"reason\":\"Need refund\"}"))
                .andExpect(status().isForbidden());

        // Validation error on negative refund amount -> 400
        mockMvc.perform(post("/api/admin/payments/" + paymentId + "/refund")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":-5.00,\"reason\":\"Negative check\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.amount").exists());

        // Admin access & refund succeed -> 200
        mockMvc.perform(get("/api/admin/payments").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(paymentId));
        mockMvc.perform(get("/api/admin/payments/" + paymentId).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/payments/" + paymentId + "/refund")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .header("Idempotency-Key", "ref-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":150.00,\"reason\":\"Partial item out of stock\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIALLY_REFUNDED"));
    }

    private String issueToken(String userId, String email, Role role) {
        User user = User.createWithRole(role.name(), email, "$2a$10$hash", "+91 9000000000", role, true);
        ReflectionTestUtils.setField(user, "id", userId);
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
        return jwtService.generateToken(principal);
    }

    private PaymentResponse samplePayment(PaymentLifecycleStatus status) {
        return new PaymentResponse(
                paymentId,
                "PAY-20261220-001",
                orderId,
                "CR-20261220-001",
                customerId,
                "order_Rzp1",
                "pay_Rzp1",
                null,
                new BigDecimal("499.50"),
                49950L,
                BigDecimal.ZERO.setScale(2),
                "INR",
                status,
                "upi",
                "RAZORPAY",
                "RRN123",
                null,
                null,
                List.of(),
                Instant.now(),
                Instant.now(),
                Instant.now()
        );
    }
}
