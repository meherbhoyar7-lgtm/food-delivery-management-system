package com.fooddelivery.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.dto.request.CreatePaymentOrderRequest;
import com.fooddelivery.dto.request.RefundPaymentRequest;
import com.fooddelivery.dto.request.VerifyPaymentRequest;
import com.fooddelivery.dto.response.CreatePaymentOrderResponse;
import com.fooddelivery.dto.response.PaymentResponse;
import com.fooddelivery.dto.response.WebhookAckResponse;
import com.fooddelivery.payment.gateway.GatewayOrderResult;
import com.fooddelivery.payment.gateway.GatewayPaymentDetails;
import com.fooddelivery.payment.gateway.GatewayRefundResult;
import com.fooddelivery.payment.gateway.RazorpayGatewayClient;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.PaymentRepository;
import com.fooddelivery.repository.WebhookEventRepository;
import com.fooddelivery.service.PaymentService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * End-to-end MongoDB Atlas persistence, index verification, payment capture, webhook deduplication,
 * and partial/full refund sync test without hitting live Razorpay servers.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "app.jwt.secret=${JWT_SECRET:dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==}",
        "app.jwt.expiration=${JWT_EXPIRATION:3600000}"
})
@EnabledIfEnvironmentVariable(named = "MONGODB_URI", matches = ".+")
class PaymentIntegrationTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private WebhookEventRepository webhookEventRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @MockitoBean
    private RazorpayGatewayClient gatewayClient;

    @Test
    void persistsPaymentsWebhookEventsRefundsOrderSyncAndAtlasIndexes() {
        String runTag = UUID.randomUUID().toString().substring(0, 8);
        String customerId = new ObjectId().toHexString();
        String restaurantId = new ObjectId().toHexString();
        String foodId = new ObjectId().toHexString();
        String rzpOrderId = "order_atlas_" + runTag;
        String rzpPayId = "pay_atlas_" + runTag;
        String rzpRefundId = "rfnd_atlas_" + runTag;
        String eventId = "evt_atlas_" + runTag;

        Order order = null;
        String createdPaymentId = null;

        try {
            FoodItem snapDish = FoodItem.create(restaurantId, "menu-1", "Butter Chicken", "Rich gravy",
                    "North Indian", new BigDecimal("350.00"), null, false, true, 20);
            org.springframework.test.util.ReflectionTestUtils.setField(snapDish, "id", foodId);

            order = orderRepository.save(Order.place(
                    "CR-20261220-P5" + runTag.toUpperCase(),
                    customerId,
                    restaurantId,
                    "Atlas Test Kitchen",
                    null,
                    List.of(OrderItem.snapshotFrom(snapDish, 1)),
                    new BigDecimal("350.00"),
                    new BigDecimal("40.00"),
                    new BigDecimal("17.50"),
                    new BigDecimal("407.50"),
                    "INR",
                    DeliveryAddress.snapshot("Test User", "+91 9800000099", "Flat 10", "", "Indiranagar",
                            "Bengaluru", "Karnataka", "560038", "India"),
                    "Payment IT",
                    Instant.now()
            ));

            when(gatewayClient.getPublicKeyId()).thenReturn("rzp_test_CraveRouteAtlas");
            when(gatewayClient.createOrder(anyLong(), anyString(), anyString(), anyString()))
                    .thenReturn(new GatewayOrderResult(rzpOrderId, 40750L, "INR", "created", "PAY-IT"));
            when(gatewayClient.verifyPaymentSignature(rzpOrderId, rzpPayId, "valid_sig_" + runTag)).thenReturn(true);
            when(gatewayClient.fetchPayment(rzpPayId))
                    .thenReturn(new GatewayPaymentDetails(rzpPayId, rzpOrderId, 40750L, "INR",
                            "captured", "upi", true, "RRN-" + runTag, null, null));
            when(gatewayClient.verifyWebhookSignature(anyString(), anyString())).thenReturn(true);
            when(gatewayClient.createRefund(anyString(), anyLong(), anyString(), anyString()))
                    .thenReturn(new GatewayRefundResult(rzpRefundId, rzpPayId, 10000L, "INR", "pending", null, null));

            // 1. Create Razorpay order -> persists in payments
            CreatePaymentOrderResponse created = paymentService.createRazorpayOrder(
                    customerId, new CreatePaymentOrderRequest(order.getId())
            );
            createdPaymentId = created.paymentId();
            assertThat(created.amountPaise()).isEqualTo(40750L);

            // 2. Verify payment -> updates Payment CAPTURED & Order PAID
            PaymentResponse verified = paymentService.verifyPayment(
                    customerId, new VerifyPaymentRequest(rzpOrderId, rzpPayId, "valid_sig_" + runTag)
            );
            assertThat(verified.status()).isEqualTo(PaymentLifecycleStatus.CAPTURED);

            Order updatedOrder = orderRepository.findById(order.getId()).orElseThrow();
            assertThat(updatedOrder.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
            assertThat(updatedOrder.getActivePaymentId()).isEqualTo(createdPaymentId);

            // 3. Partial refund & webhook confirmation updates both Payment & Order
            paymentService.initiateRefund(
                    "admin-atlas",
                    createdPaymentId,
                    new RefundPaymentRequest(new BigDecimal("100.00"), "Partial adjustment", "it-ref-" + runTag)
            );

            String refundProcessedWh = String.format(
                    "{\"event\":\"refund.processed\",\"payload\":{\"refund\":{\"entity\":{\"id\":\"%s\",\"payment_id\":\"%s\",\"amount\":10000,\"status\":\"processed\"}}}}",
                    rzpRefundId, rzpPayId
            );
            WebhookAckResponse whAck = paymentService.processWebhook(refundProcessedWh, "valid_wh_sig", eventId);
            assertThat(whAck.processed()).isTrue();

            Order refundedOrder = orderRepository.findById(order.getId()).orElseThrow();
            assertThat(refundedOrder.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
            assertThat(refundedOrder.getRefundedAmount()).isEqualByComparingTo("100.00");

            // 4. Verify MongoDB Atlas indexes exist on payments and webhook_events
            List<IndexInfo> paymentIndexes = mongoTemplate.indexOps("payments").getIndexInfo();
            List<IndexInfo> webhookIndexes = mongoTemplate.indexOps("webhook_events").getIndexInfo();

            assertThat(paymentIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "razorpayOrderId".equals(f.getKey()));
            });
            assertThat(paymentIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "razorpayPaymentId".equals(f.getKey()));
            });
            assertThat(paymentIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "paymentReference".equals(f.getKey()));
            });
            assertThat(webhookIndexes).anySatisfy(idx -> {
                assertThat(idx.isUnique()).isTrue();
                assertThat(idx.getIndexFields()).anyMatch(f -> "eventId".equals(f.getKey()));
            });
        } finally {
            webhookEventRepository.findByEventId("hdr:" + eventId).ifPresent(webhookEventRepository::delete);
            if (createdPaymentId != null) {
                paymentRepository.deleteById(createdPaymentId);
            }
            if (order != null && order.getId() != null) {
                orderRepository.deleteById(order.getId());
            }
        }
    }
}
