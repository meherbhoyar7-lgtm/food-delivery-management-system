package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.config.DeliveryProperties;
import com.fooddelivery.config.OrderPricingProperties;
import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.AdminAuditLog;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Payment;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.AdminOrderOverrideRequest;
import com.fooddelivery.dto.request.ManualDeliveryAssignmentRequest;
import com.fooddelivery.dto.request.ReassignDeliveryRequest;
import com.fooddelivery.dto.response.AdminAuditLogResponse;
import com.fooddelivery.dto.response.AdminOrderDetailResponse;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.OrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.PaymentResponse;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.repository.AdminAuditLogRepository;
import com.fooddelivery.repository.CartRepository;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.FoodItemRepository;
import com.fooddelivery.repository.MenuRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.DeliveryAssignmentService;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.service.PaymentService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class AdminOrdersDeliveryAndAuditServiceTest {

    private OrderRepository orderRepository;
    private CartRepository cartRepository;
    private RestaurantRepository restaurantRepository;
    private MenuRepository menuRepository;
    private FoodItemRepository foodItemRepository;
    private DeliveryAssignmentRepository assignmentRepository;
    private DeliveryPartnerRepository partnerRepository;
    private UserRepository userRepository;
    private AdminAuditLogRepository auditLogRepository;
    private PaymentService paymentService;
    private AdminAuditService auditService;

    private OrderServiceImpl orderService;
    private DeliveryAssignmentServiceImpl deliveryAssignmentService;
    private AdminAuditServiceImpl adminAuditServiceImpl;

    private String adminId;
    private String customerId;
    private String restaurantId;
    private String orderId;
    private String partnerId;
    private String partnerUserId;
    private String assignmentId;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        cartRepository = mock(CartRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        menuRepository = mock(MenuRepository.class);
        foodItemRepository = mock(FoodItemRepository.class);
        assignmentRepository = mock(DeliveryAssignmentRepository.class);
        partnerRepository = mock(DeliveryPartnerRepository.class);
        userRepository = mock(UserRepository.class);
        auditLogRepository = mock(AdminAuditLogRepository.class);
        paymentService = mock(PaymentService.class);
        auditService = mock(AdminAuditService.class);

        deliveryAssignmentService = new DeliveryAssignmentServiceImpl(
                assignmentRepository,
                partnerRepository,
                orderRepository,
                restaurantRepository,
                userRepository,
                mock(OrderService.class),
                new DeliveryProperties(),
                mock(ApplicationEventPublisher.class),
                singleBeanProvider(auditService)
        );

        orderService = new OrderServiceImpl(
                orderRepository,
                cartRepository,
                restaurantRepository,
                menuRepository,
                foodItemRepository,
                new OrderPricingProperties(),
                new OrderNumberTrieIndex(),
                singleBeanProvider(deliveryAssignmentService),
                singleBeanProvider(paymentService),
                singleBeanProvider(auditService)
        );

        adminAuditServiceImpl = new AdminAuditServiceImpl(auditLogRepository);

        adminId = new ObjectId().toHexString();
        customerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        partnerId = new ObjectId().toHexString();
        partnerUserId = new ObjectId().toHexString();
        assignmentId = new ObjectId().toHexString();
    }

    @Test
    void adminOrdersSupportDateFilterAndConsolidatedOverview() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-31T23:59:59Z");
        Order order = sampleOrder(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PAID);

        assertThatThrownBy(() -> orderService.getAdminOrders(
                null, null, null, null, to, from, 0, 10
        )).isInstanceOf(InvalidRequestException.class);

        when(orderRepository.findOrdersForAdmin(
                eq(OrderStatus.READY_FOR_PICKUP), eq(restaurantId), eq(customerId),
                eq("CR-2026"), eq(from), eq(to), any(), any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(order)));

        PagedResponse<OrderResponse> filtered = orderService.getAdminOrders(
                OrderStatus.READY_FOR_PICKUP, restaurantId, customerId, "CR-2026", from, to, 0, 10
        );
        assertThat(filtered.content()).hasSize(1);
        assertThat(filtered.content().get(0).orderNumber()).isEqualTo("CR-20261220-ADMIN1");

        Payment payment = Payment.createAttempt(
                "PAY_REF_1", order.getId(), order.getOrderNumber(), customerId,
                "order_rzp_1", new BigDecimal("407.50"), "INR", "created", "rcpt_1"
        );
        ReflectionTestUtils.setField(payment, "id", new ObjectId().toHexString());
        payment.markCaptured("pay_rzp_1", "upi", "paid", "sig", Instant.now());

        DeliveryPartner partner = activePartner(partnerId, partnerUserId);
        DeliveryAssignment assignment = DeliveryAssignment.createAssigned(
                order, partner, adminId, Role.ADMIN, Instant.now(), "Assigned"
        );
        ReflectionTestUtils.setField(assignment, "id", assignmentId);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(paymentService.getAdminOrderPayments(orderId)).thenReturn(List.of(PaymentResponse.from(payment)));
        when(assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId)).thenReturn(Optional.of(assignment));

        AdminOrderDetailResponse overview = orderService.getAdminOrderDetailOverview(orderId);
        assertThat(overview.order().id()).isEqualTo(orderId);
        assertThat(overview.payments()).hasSize(1);
        assertThat(overview.payments().get(0).status()).isEqualTo(PaymentLifecycleStatus.CAPTURED);
        assertThat(overview.deliveryAssignment()).isNotNull();
        assertThat(overview.deliveryAssignment().deliveryPartnerId()).isEqualTo(partnerId);
    }

    @Test
    void adminOrderOverrideValidatesStateMachineTriggersRefundCancelsDeliveryAndAudits() {
        Order paidConfirmedOrder = sampleOrder(OrderStatus.CONFIRMED, PaymentStatus.PAID);
        DeliveryPartner partner = activePartner(partnerId, partnerUserId);
        DeliveryAssignment activeAssignment = DeliveryAssignment.createAssigned(
                paidConfirmedOrder, partner, adminId, Role.ADMIN, Instant.now(), "Assigned"
        );
        ReflectionTestUtils.setField(activeAssignment, "id", assignmentId);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(paidConfirmedOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId)).thenReturn(Optional.of(activeAssignment));
        when(assignmentRepository.save(any(DeliveryAssignment.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. Disallowed jump PLACED/CONFIRMED -> DELIVERED rejected and failure audited
        assertThatThrownBy(() -> orderService.overrideAdminOrderStatus(
                adminId,
                orderId,
                new AdminOrderOverrideRequest(OrderStatus.DELIVERED, "Trying to bypass workflow stages")
        )).isInstanceOf(ResourceConflictException.class);
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.ORDER_STATUS_OVERRIDDEN), eq("ORDER"), eq(orderId),
                eq(false), any(), any()
        );

        // 2. Valid override CONFIRMED -> CANCELLED on paid order triggers refund + cancels delivery + logs audit
        OrderResponse cancelled = orderService.overrideAdminOrderStatus(
                adminId,
                orderId,
                new AdminOrderOverrideRequest(OrderStatus.CANCELLED, "Verified kitchen equipment failure for this order")
        );
        assertThat(cancelled.orderStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.statusHistory().get(cancelled.statusHistory().size() - 1).note())
                .startsWith("[ADMIN OVERRIDE]");
        verify(paymentService).initiateOrderRejectionRefund(
                eq(adminId), eq(orderId), eq("Verified kitchen equipment failure for this order")
        );
        verify(partnerRepository).atomicallyReleasePartner(eq(partnerId), eq(orderId), any(), eq(false));
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.ORDER_STATUS_OVERRIDDEN), eq("ORDER"), eq(orderId),
                eq(true), any(), any()
        );

        // 3. Cannot escape terminal CANCELLED state
        assertThatThrownBy(() -> orderService.overrideAdminOrderStatus(
                adminId,
                orderId,
                new AdminOrderOverrideRequest(OrderStatus.PREPARING, "Attempting to reopen terminal order")
        )).isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void adminDeliveryAssignmentPreventsSuspendedPartnerAndRecordsAuditAndLookup() {
        Order readyOrder = sampleOrder(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PAID);
        DeliveryPartner suspended = DeliveryPartner.registerProfile(
                partnerUserId, "Ravi Kumar", "+91 9876500000", VehicleType.BIKE, "KA01AB1234", "Bengaluru"
        );
        ReflectionTestUtils.setField(suspended, "id", partnerId);
        suspended.updateProfileStatusByAdmin(DeliveryPartnerProfileStatus.SUSPENDED, "Compliance check");

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(readyOrder));
        when(partnerRepository.findById(partnerId)).thenReturn(Optional.of(suspended));

        // Suspended partner rejected + failure audited
        assertThatThrownBy(() -> deliveryAssignmentService.assignByAdmin(
                adminId, new ManualDeliveryAssignmentRequest(orderId, partnerId, "Attempt suspended partner")
        )).isInstanceOf(ResourceConflictException.class);
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.DELIVERY_PARTNER_ASSIGNED), eq("ORDER"), eq(orderId),
                eq(false), any(), any()
        );

        // Valid partner assignment + active/history lookup
        DeliveryPartner active = activePartner(partnerId, partnerUserId);
        User partnerUser = User.createWithRole("Ravi Kumar", "ravi@partner.com", "hash", "+91 9876500000", Role.DELIVERY_PARTNER, true);
        ReflectionTestUtils.setField(partnerUser, "id", partnerUserId);

        when(partnerRepository.findById(partnerId)).thenReturn(Optional.of(active));
        when(userRepository.findById(partnerUserId)).thenReturn(Optional.of(partnerUser));
        when(partnerRepository.atomicallyReserveIfAvailable(eq(partnerId), eq(orderId), any())).thenReturn(Optional.of(active));
        when(assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId)).thenReturn(Optional.empty());
        when(assignmentRepository.save(any(DeliveryAssignment.class))).thenAnswer(inv -> {
            DeliveryAssignment saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", assignmentId);
            return saved;
        });

        DeliveryAssignmentResponse assigned = deliveryAssignmentService.assignByAdmin(
                adminId, new ManualDeliveryAssignmentRequest(orderId, partnerId, "Priority assignment")
        );
        assertThat(assigned.status()).isEqualTo(DeliveryAssignmentStatus.ASSIGNED);
        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.DELIVERY_PARTNER_ASSIGNED), eq("ORDER"), eq(orderId),
                eq(true), any(), any()
        );

        // Partner active & history queries
        DeliveryAssignment activeEntity = DeliveryAssignment.createAssigned(
                readyOrder, active, adminId, Role.ADMIN, Instant.now(), "Assigned"
        );
        ReflectionTestUtils.setField(activeEntity, "id", assignmentId);
        when(assignmentRepository.findFirstByDeliveryPartnerIdAndActiveTrue(partnerId))
                .thenReturn(Optional.of(activeEntity));
        when(assignmentRepository.findByDeliveryPartnerIdOrderByCreatedAtDesc(eq(partnerId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(activeEntity)));

        assertThat(deliveryAssignmentService.getActiveAssignmentByPartnerIdForAdmin(partnerId).id()).isEqualTo(assignmentId);
        assertThat(deliveryAssignmentService.getPartnerAssignmentsByPartnerIdForAdmin(partnerId, null, 0, 10).content())
                .hasSize(1);
    }

    @Test
    void adminAuditLogStripsSensitiveKeysAndValidatesQueryParams() {
        when(auditLogRepository.save(any(AdminAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

        adminAuditServiceImpl.recordAction(
                adminId,
                AdminAuditActionType.USER_STATUS_UPDATED,
                "user",
                customerId,
                true,
                "Deactivated user account safely",
                Map.of(
                        "previousActive", "true",
                        "password", "should-never-persist",
                        "jwtToken", "eyJhbGci...",
                        "razorpaySecret", "secret-val",
                        "authorizationHeader", "Bearer abc"
                )
        );

        var logCaptor = org.mockito.ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());
        AdminAuditLog persisted = logCaptor.getValue();
        assertThat(persisted.getTargetEntity()).isEqualTo("USER");
        assertThat(persisted.getMetadata())
                .containsEntry("previousActive", "true")
                .doesNotContainKeys("password", "jwtToken", "razorpaySecret", "authorizationHeader");

        Instant from = Instant.parse("2026-12-10T00:00:00Z");
        Instant to = Instant.parse("2026-12-01T00:00:00Z");
        assertThatThrownBy(() -> adminAuditServiceImpl.getAuditLogs(
                adminId, null, null, null, from, to, 0, 20
        )).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> adminAuditServiceImpl.getAuditLogs(
                "invalid-id", null, null, null, null, null, 0, 20
        )).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void reassignByAdminRejectsSamePartnerAndRecordsFailureAudit() {
        Order readyOrder = sampleOrder(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PAID);
        DeliveryPartner active = activePartner(partnerId, partnerUserId);
        DeliveryAssignment assignment = DeliveryAssignment.createAssigned(
                readyOrder, active, adminId, Role.ADMIN, Instant.now(), "Assigned"
        );
        ReflectionTestUtils.setField(assignment, "id", assignmentId);

        when(assignmentRepository.findById(assignmentId)).thenReturn(Optional.of(assignment));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(readyOrder));

        assertThatThrownBy(() -> deliveryAssignmentService.reassignByAdmin(
                adminId, assignmentId, new ReassignDeliveryRequest(partnerId, "Switch to another partner")
        )).isInstanceOf(InvalidRequestException.class);

        verify(auditService).recordAction(
                eq(adminId), eq(AdminAuditActionType.DELIVERY_PARTNER_REASSIGNED),
                eq("DELIVERY_ASSIGNMENT"), eq(assignmentId), eq(false), any(), any()
        );
        verify(partnerRepository, never()).atomicallyReserveIfAvailable(any(), any(), any());
    }

    private Order sampleOrder(OrderStatus targetStatus, PaymentStatus paymentStatus) {
        FoodItem item = FoodItem.create(
                restaurantId, new ObjectId().toHexString(), "Butter Chicken", "Rich", "Curries",
                new BigDecimal("350.00"), null, false, true, 20
        );
        ReflectionTestUtils.setField(item, "id", new ObjectId().toHexString());
        Order o = Order.place(
                "CR-20261220-ADMIN1",
                customerId,
                restaurantId,
                "Royal Kitchen",
                null,
                List.of(OrderItem.snapshotFrom(item, 1)),
                new BigDecimal("350.00"),
                new BigDecimal("40.00"),
                new BigDecimal("17.50"),
                new BigDecimal("407.50"),
                "INR",
                DeliveryAddress.snapshot("Customer", "+91 9876543210", "Line 1", "", "Indiranagar", "Bengaluru", "Karnataka", "560038", "India"),
                "Leave at reception",
                Instant.now()
        );
        ReflectionTestUtils.setField(o, "id", orderId);
        if (paymentStatus == PaymentStatus.PAID) {
            o.recordPaymentCapture(new ObjectId().toHexString(), "pay_rzp_1", Instant.now());
        }
        if (targetStatus != OrderStatus.PLACED) {
            o.applyStatusTransition(OrderStatus.CONFIRMED, new ObjectId().toHexString(), Role.RESTAURANT, Instant.now(), "Accepted");
        }
        if (targetStatus == OrderStatus.PREPARING || targetStatus == OrderStatus.READY_FOR_PICKUP) {
            o.applyStatusTransition(OrderStatus.PREPARING, new ObjectId().toHexString(), Role.RESTAURANT, Instant.now(), "Cooking");
        }
        if (targetStatus == OrderStatus.READY_FOR_PICKUP) {
            o.applyStatusTransition(OrderStatus.READY_FOR_PICKUP, new ObjectId().toHexString(), Role.RESTAURANT, Instant.now(), "Ready");
        }
        return o;
    }

    private DeliveryPartner activePartner(String id, String userId) {
        DeliveryPartner partner = DeliveryPartner.registerProfile(
                userId, "Ravi Kumar", "+91 9876500000", VehicleType.BIKE, "KA01AB1234", "Bengaluru"
        );
        ReflectionTestUtils.setField(partner, "id", id);
        partner.updateProfileStatusByAdmin(DeliveryPartnerProfileStatus.ACTIVE, "Approved");
        partner.updateSelfAvailability(DeliveryAvailabilityStatus.AVAILABLE);
        return partner;
    }

    private static <T> ObjectProvider<T> singleBeanProvider(T bean) {
        return new ObjectProvider<>() {
            @Override
            public T getObject(Object... args) throws BeansException {
                return bean;
            }

            @Override
            public T getIfAvailable() throws BeansException {
                return bean;
            }

            @Override
            public void ifAvailable(Consumer<T> dependencyConsumer) throws BeansException {
                dependencyConsumer.accept(bean);
            }

            @Override
            public T getIfUnique() throws BeansException {
                return bean;
            }

            @Override
            public Iterator<T> iterator() {
                return List.of(bean).iterator();
            }
        };
    }
}
