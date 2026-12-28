package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.config.OrderPricingProperties;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Payment;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.request.AcceptOrderRequest;
import com.fooddelivery.dto.request.RejectOrderRequest;
import com.fooddelivery.dto.request.UpdateOrderStatusRequest;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantOrderSummaryResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.payment.gateway.GatewayRefundResult;
import com.fooddelivery.payment.gateway.RazorpayGatewayClient;
import com.fooddelivery.repository.CartRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.PaymentRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.WebhookEventRepository;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.PaymentService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class RestaurantOperationsServiceTest {

    private OrderRepository orderRepository;
    private CartRepository cartRepository;
    private RestaurantRepository restaurantRepository;
    private MenuRepository menuRepository;
    private FoodItemRepository foodItemRepository;
    private PaymentRepository paymentRepository;
    private RazorpayGatewayClient gatewayClient;
    private DeliveryAssignmentService deliveryAssignmentService;
    private PaymentServiceImpl realPaymentService;
    private OrderServiceImpl orderService;

    private String ownerA;
    private String ownerB;
    private String customerA;
    private String restaurantAId;
    private String orderId;
    private Restaurant restaurantA;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        cartRepository = mock(CartRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        menuRepository = mock(MenuRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        gatewayClient = mock(RazorpayGatewayClient.class);
        deliveryAssignmentService = mock(DeliveryAssignmentService.class);

        realPaymentService = new PaymentServiceImpl(
                paymentRepository, orderRepository, mock(WebhookEventRepository.class), gatewayClient
        );

        ObjectProvider<DeliveryAssignmentService> deliveryProvider = mockProvider(deliveryAssignmentService);
        ObjectProvider<PaymentService> paymentProvider = mockProvider(realPaymentService);

        orderService = new OrderServiceImpl(
                orderRepository,
                cartRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                new OrderPricingProperties(),
                new OrderNumberTrieIndex(),
                deliveryProvider,
                paymentProvider
        );

        ownerA = new ObjectId().toHexString();
        ownerB = new ObjectId().toHexString();
        customerA = new ObjectId().toHexString();
        restaurantAId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();

        restaurantA = Restaurant.create(
                ownerA, "Bombay Canteen", "Fresh coastal kitchen", List.of("Coastal"),
                "Pali Hill, Mumbai", "+91 9876543210", "bombay@demo.com",
                LocalTime.of(10, 0), LocalTime.of(23, 0), true
        );
        ReflectionTestUtils.setField(restaurantA, "id", restaurantAId);
        when(restaurantRepository.findById(restaurantAId)).thenReturn(Optional.of(restaurantA));
    }

    @Test
    void incomingFilteringAndSummaryCalculateCountsAndNetRevenueAccurately() {
        when(restaurantRepository.findByOwnerIdAndActiveTrue(eq(ownerA), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(restaurantA)));

        Order placed = orderWith(new ObjectId().toHexString(), OrderStatus.PLACED, PaymentStatus.PENDING, "500.00", "0.00");
        Order preparing = orderWith(new ObjectId().toHexString(), OrderStatus.PREPARING, PaymentStatus.PAID, "650.00", "0.00");
        Order delivered = orderWith(new ObjectId().toHexString(), OrderStatus.DELIVERED, PaymentStatus.PAID, "1000.00", "150.00");
        Order rejected = orderWith(new ObjectId().toHexString(), OrderStatus.REJECTED, PaymentStatus.REFUNDED, "400.00", "400.00");

        when(orderRepository.findOrdersForRestaurantsByStatuses(
                eq(List.of(restaurantAId)),
                eq(Set.of(OrderStatus.PLACED)),
                eq(null),
                any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(placed)));

        when(orderRepository.findOrderSummariesForRestaurants(List.of(restaurantAId)))
                .thenReturn(List.of(placed, preparing, delivered, rejected));

        PagedResponse<OrderResponse> incomingPage = orderService.getRestaurantOrders(
                ownerA, null, null, "INCOMING", null, 0, 10
        );
        assertThat(incomingPage.content()).hasSize(1);
        assertThat(incomingPage.content().get(0).orderStatus()).isEqualTo(OrderStatus.PLACED);

        RestaurantOrderSummaryResponse summary = orderService.getRestaurantOrderSummary(ownerA, restaurantAId);
        assertThat(summary.totalOrders()).isEqualTo(4);
        assertThat(summary.incomingCount()).isEqualTo(1);
        assertThat(summary.preparingCount()).isEqualTo(1);
        assertThat(summary.activeCount()).isEqualTo(2);
        assertThat(summary.deliveredCount()).isEqualTo(1);
        assertThat(summary.rejectedCount()).isEqualTo(1);
        assertThat(summary.completedRevenue()).isEqualByComparingTo("850.00");
        assertThat(summary.currency()).isEqualTo("INR");

        // Owner B blocked from viewing Owner A's summary or orders
        assertThatThrownBy(() -> orderService.getRestaurantOrderSummary(ownerB, restaurantAId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> orderService.getRestaurantOrders(ownerB, restaurantAId, null, null, null, 0, 10))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void acceptPreparingReadyFlowTriggersDeliveryOnceAndRejectsDuplicatesOrDeliveredByRestaurant() {
        Order order = orderWith(orderId, OrderStatus.PLACED, PaymentStatus.PAID, "460.00", "0.00");
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Accept PLACED -> CONFIRMED
        OrderResponse accepted = orderService.acceptOrder(ownerA, orderId, new AcceptOrderRequest("Kitchen starting prep"));
        assertThat(accepted.orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(accepted.statusHistory()).hasSize(2);
        assertThat(accepted.statusHistory().get(1).changedByRole()).isEqualTo(Role.RESTAURANT);

        // Duplicate accept rejected cleanly
        assertThatThrownBy(() -> orderService.acceptOrder(ownerA, orderId, null))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("already been accepted");

        // Invalid skip CONFIRMED -> READY_FOR_PICKUP rejected
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.READY_FOR_PICKUP, "rush")))
                .isInstanceOf(ResourceConflictException.class);

        // Advance CONFIRMED -> PREPARING -> READY_FOR_PICKUP
        orderService.updateOrderStatus(ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.PREPARING, "On stove"));
        OrderResponse ready = orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.READY_FOR_PICKUP, "Packed")
        );
        assertThat(ready.orderStatus()).isEqualTo(OrderStatus.READY_FOR_PICKUP);
        verify(deliveryAssignmentService, times(1)).tryAutoAssignOnOrderReady(any(Order.class));

        // Duplicate READY_FOR_PICKUP does NOT re-trigger delivery assignment
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.READY_FOR_PICKUP, "Again")))
                .isInstanceOf(ResourceConflictException.class);
        verify(deliveryAssignmentService, times(1)).tryAutoAssignOnOrderReady(any(Order.class));

        // Restaurant cannot mark OUT_FOR_DELIVERY or DELIVERED -> 403 Forbidden
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.OUT_FOR_DELIVERY, "fake")))
                .isInstanceOf(ForbiddenOperationException.class);

        // Delivery partner moves to OUT_FOR_DELIVERY -> restaurant still blocked from DELIVERED -> 403 Forbidden
        orderService.synchronizeDeliveryStatusTransition(
                orderId, OrderStatus.OUT_FOR_DELIVERY, new ObjectId().toHexString(), Role.DELIVERY_PARTNER, Instant.now(), "Picked up"
        );
        assertThatThrownBy(() -> orderService.updateOrderStatus(
                ownerA, orderId, new UpdateOrderStatusRequest(OrderStatus.DELIVERED, "restaurant bypass")))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void rejectPaidOrderValidatesReasonRefundsViaGatewayCancelsDeliveryAndBlocksDuplicates() {
        AtomicReference<Order> storedOrder = new AtomicReference<>(
                orderWith(orderId, OrderStatus.PLACED, PaymentStatus.PAID, "550.00", "0.00")
        );
        when(orderRepository.findById(orderId)).thenAnswer(inv -> Optional.of(storedOrder.get()));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order saved = inv.getArgument(0);
            storedOrder.set(saved);
            return saved;
        });

        Payment capturedPayment = Payment.createAttempt(
                "PAY-REJ-01", orderId, "CR-20261220-REJ1", customerA, "order_Rzp01",
                new BigDecimal("550.00"), "INR", "created", "PAY-REJ-01"
        );
        ReflectionTestUtils.setField(capturedPayment, "id", new ObjectId().toHexString());
        capturedPayment.markCaptured("pay_Rzp01", "upi", "paid", "rrn_1", Instant.now());

        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(List.of(capturedPayment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gatewayClient.createRefund(eq("pay_Rzp01"), eq(55000L), anyString(), anyString()))
                .thenReturn(new GatewayRefundResult("rfnd_Rzp01", "pay_Rzp01", 55000L, "INR", "processed", "arn_01", null));

        // Blank or trivial reason rejected cleanly -> 400 InvalidRequestException
        assertThatThrownBy(() -> orderService.rejectOrder(ownerA, orderId, new RejectOrderRequest("no")))
                .isInstanceOf(InvalidRequestException.class);
        verify(gatewayClient, never()).createRefund(anyString(), eq(55000L), anyString(), anyString());

        // Cross-restaurant owner blocked -> 403 Forbidden
        assertThatThrownBy(() -> orderService.rejectOrder(ownerB, orderId, new RejectOrderRequest("Kitchen closed early")))
                .isInstanceOf(ForbiddenOperationException.class);

        // Valid rejection initiates real gateway refund, marks REFUNDED + REJECTED, cancels delivery assignment
        OrderResponse rejected = orderService.rejectOrder(
                ownerA, orderId, new RejectOrderRequest("Main tandoor oven under emergency repair")
        );
        assertThat(rejected.orderStatus()).isEqualTo(OrderStatus.REJECTED);
        assertThat(rejected.paymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(rejected.refundedAmount()).isEqualByComparingTo("550.00");
        assertThat(rejected.statusHistory().get(1).note()).isEqualTo("Main tandoor oven under emergency repair");
        verify(gatewayClient, times(1)).createRefund(eq("pay_Rzp01"), eq(55000L), anyString(), anyString());
        verify(deliveryAssignmentService, times(1)).cancelActiveAssignmentForOrder(
                eq(orderId), eq(ownerA), eq(Role.RESTAURANT), eq("Main tandoor oven under emergency repair")
        );

        // Duplicate reject blocked without issuing second refund
        assertThatThrownBy(() -> orderService.rejectOrder(
                ownerA, orderId, new RejectOrderRequest("Duplicate click")))
                .isInstanceOf(ResourceConflictException.class);
        verify(gatewayClient, times(1)).createRefund(anyString(), eq(55000L), anyString(), anyString());
    }

    @Test
    void rejectPaidOrderDoesNotFakeRefundSuccessWhenGatewayPendingOrDeclined() {
        AtomicReference<Order> storedOrder = new AtomicReference<>(
                orderWith(orderId, OrderStatus.CONFIRMED, PaymentStatus.PAID, "320.00", "0.00")
        );
        when(orderRepository.findById(orderId)).thenAnswer(inv -> Optional.of(storedOrder.get()));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order saved = inv.getArgument(0);
            storedOrder.set(saved);
            return saved;
        });

        Payment capturedPayment = Payment.createAttempt(
                "PAY-PEND-01", orderId, "CR-20261220-P1", customerA, "order_Pend01",
                new BigDecimal("320.00"), "INR", "created", "PAY-PEND-01"
        );
        ReflectionTestUtils.setField(capturedPayment, "id", new ObjectId().toHexString());
        capturedPayment.markCaptured("pay_Pend01", "card", "paid", "rrn_p1", Instant.now());

        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(List.of(capturedPayment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gatewayClient.createRefund(eq("pay_Pend01"), eq(32000L), anyString(), anyString()))
                .thenReturn(new GatewayRefundResult("rfnd_Pend01", "pay_Pend01", 32000L, "INR", "pending", null, null));

        OrderResponse rejected = orderService.rejectOrder(
                ownerA, orderId, new RejectOrderRequest("Chef unavailable for late shift")
        );
        assertThat(rejected.orderStatus()).isEqualTo(OrderStatus.REJECTED);
        // Gateway returned pending -> PaymentLifecycleStatus is REFUND_PENDING, Order MUST NOT pretend REFUNDED yet!
        assertThat(rejected.paymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(rejected.refundedAmount()).isEqualByComparingTo("0.00");
        assertThat(capturedPayment.getStatus()).isEqualTo(PaymentLifecycleStatus.REFUND_PENDING);

        // When gateway declines refund for an eligible paid order, rejectOrder aborts cleanly without faking refund
        String declinedOrderId = new ObjectId().toHexString();
        Order declinedOrder = orderWith(declinedOrderId, OrderStatus.PLACED, PaymentStatus.PAID, "280.00", "0.00");
        when(orderRepository.findById(declinedOrderId)).thenReturn(Optional.of(declinedOrder));
        Payment declinedPayment = Payment.createAttempt(
                "PAY-DEC-01", declinedOrderId, "CR-20261220-DEC1", customerA, "order_Dec01",
                new BigDecimal("280.00"), "INR", "created", "PAY-DEC-01"
        );
        ReflectionTestUtils.setField(declinedPayment, "id", new ObjectId().toHexString());
        declinedPayment.markCaptured("pay_Dec01", "upi", "paid", "rrn_d1", Instant.now());
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(declinedOrderId)).thenReturn(List.of(declinedPayment));
        when(gatewayClient.createRefund(eq("pay_Dec01"), eq(28000L), anyString(), anyString()))
                .thenReturn(new GatewayRefundResult("rfnd_Dec01", "pay_Dec01", 28000L, "INR", "failed", null, "Bank error"));

        assertThatThrownBy(() -> orderService.rejectOrder(
                ownerA, declinedOrderId, new RejectOrderRequest("Ingredients out of stock")))
                .isInstanceOf(ResourceConflictException.class);
        assertThat(declinedOrder.getOrderStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(declinedOrder.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(declinedOrder.getRefundedAmount()).isEqualByComparingTo("0.00");
    }

    private Order orderWith(
            String id,
            OrderStatus status,
            PaymentStatus paymentStatus,
            String grandTotal,
            String refundedAmount
    ) {
        FoodItem dish = FoodItem.create(
                restaurantAId, new ObjectId().toHexString(), "Biryani", "Spiced",
                "Biryani", new BigDecimal(grandTotal), null, false, true, 20
        );
        ReflectionTestUtils.setField(dish, "id", new ObjectId().toHexString());

        Order o = Order.place(
                "CR-20261220-" + id.substring(0, 6).toUpperCase(),
                customerA,
                restaurantAId,
                "Bombay Canteen",
                null,
                List.of(OrderItem.snapshotFrom(dish, 1)),
                new BigDecimal(grandTotal),
                BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2),
                new BigDecimal(grandTotal),
                "INR",
                DeliveryAddress.snapshot("Aarav", "+91 9876543210", "Flat 101", "", "Bandra", "Mumbai", "Maharashtra", "400050", "India"),
                "",
                Instant.now()
        );
        ReflectionTestUtils.setField(o, "id", id);
        if (paymentStatus == PaymentStatus.PAID || paymentStatus == PaymentStatus.REFUNDED) {
            o.recordPaymentCapture(new ObjectId().toHexString(), "pay_test", Instant.now());
        }
        if (new BigDecimal(refundedAmount).compareTo(BigDecimal.ZERO) > 0) {
            o.recordRefundSummary(new BigDecimal(refundedAmount), Instant.now());
        }
        if (status != OrderStatus.PLACED) {
            if (status == OrderStatus.PREPARING || status == OrderStatus.READY_FOR_PICKUP || status == OrderStatus.OUT_FOR_DELIVERY || status == OrderStatus.DELIVERED) {
                o.applyStatusTransition(OrderStatus.CONFIRMED, ownerA, Role.RESTAURANT, Instant.now(), "ok");
            }
            if (status == OrderStatus.READY_FOR_PICKUP || status == OrderStatus.OUT_FOR_DELIVERY || status == OrderStatus.DELIVERED) {
                o.applyStatusTransition(OrderStatus.PREPARING, ownerA, Role.RESTAURANT, Instant.now(), "prep");
            }
            if (status == OrderStatus.OUT_FOR_DELIVERY || status == OrderStatus.DELIVERED) {
                o.applyStatusTransition(OrderStatus.READY_FOR_PICKUP, ownerA, Role.RESTAURANT, Instant.now(), "ready");
            }
            if (status == OrderStatus.DELIVERED) {
                o.applyStatusTransition(OrderStatus.OUT_FOR_DELIVERY, ownerA, Role.DELIVERY_PARTNER, Instant.now(), "out");
            }
            o.applyStatusTransition(status, ownerA, Role.RESTAURANT, Instant.now(), "init");
        }
        return o;
    }

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> mockProvider(T instance) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(instance);
        provider.getClass();
        org.mockito.Mockito.doAnswer(inv -> {
            java.util.function.Consumer<T> consumer = inv.getArgument(0);
            consumer.accept(instance);
            return null;
        }).when(provider).ifAvailable(any());
        return provider;
    }
}
