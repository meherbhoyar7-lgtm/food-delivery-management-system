package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.config.DeliveryProperties;
import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.DeliveryAvailabilityStatus;
import com.fooddelivery.domain.enums.DeliveryEventType;
import com.fooddelivery.domain.enums.DeliveryPartnerProfileStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.request.ManualDeliveryAssignmentRequest;
import com.fooddelivery.dto.request.ReassignDeliveryRequest;
import com.fooddelivery.dto.request.RejectDeliveryAssignmentRequest;
import com.fooddelivery.dto.response.DeliveryAssignmentResponse;
import com.fooddelivery.dto.response.OrderDeliveryTrackingResponse;
import com.fooddelivery.event.DeliveryLifecycleEvent;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.OrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

class DeliveryAssignmentServiceImplTest {

    private DeliveryAssignmentRepository assignmentRepository;
    private DeliveryPartnerRepository partnerRepository;
    private OrderRepository orderRepository;
    private RestaurantRepository restaurantRepository;
    private UserRepository userRepository;
    private OrderService orderService;
    private DeliveryProperties deliveryProperties;
    private ApplicationEventPublisher eventPublisher;
    private DeliveryAssignmentServiceImpl assignmentService;

    private String customerId;
    private String ownerId;
    private String adminId;
    private String restaurantId;
    private String orderId;
    private String partner1Id;
    private String partner1UserId;
    private String partner2Id;
    private String partner2UserId;
    private String assignmentId;

    @BeforeEach
    void setUp() {
        assignmentRepository = mock(DeliveryAssignmentRepository.class);
        partnerRepository = mock(DeliveryPartnerRepository.class);
        orderRepository = mock(OrderRepository.class);
        restaurantRepository = mock(RestaurantRepository.class);
        userRepository = mock(UserRepository.class);
        orderService = mock(OrderService.class);
        deliveryProperties = new DeliveryProperties();
        eventPublisher = mock(ApplicationEventPublisher.class);

        assignmentService = new DeliveryAssignmentServiceImpl(
                assignmentRepository, partnerRepository, orderRepository, restaurantRepository,
                userRepository, orderService, deliveryProperties, eventPublisher
        );

        customerId = new ObjectId().toHexString();
        ownerId = new ObjectId().toHexString();
        adminId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        partner1Id = "675320ab9c8412f1a8900001";
        partner1UserId = new ObjectId().toHexString();
        partner2Id = "675320ab9c8412f1a8900002";
        partner2UserId = new ObjectId().toHexString();
        assignmentId = new ObjectId().toHexString();

        when(assignmentRepository.save(any(DeliveryAssignment.class))).thenAnswer(inv -> {
            DeliveryAssignment a = inv.getArgument(0);
            if (a.getId() == null) {
                ReflectionTestUtils.setField(a, "id", assignmentId);
            }
            return a;
        });
    }

    @Test
    void autoAssignSelectsLeastRecentlyAssignedHandlesRaceFallbackNoPartnerAndCompensation() {
        Order readyOrder = orderInStatus(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PAID);
        DeliveryPartner recentPartner = partner(partner2Id, partner2UserId, Instant.now().minusSeconds(60));
        DeliveryPartner neverAssignedPartner = partner(partner1Id, partner1UserId, null);

        stubActivePartnerUser(partner1UserId);
        stubActivePartnerUser(partner2UserId);

        when(assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId)).thenReturn(Optional.empty());
        when(partnerRepository.findByProfileStatusAndAvailabilityStatusAndCurrentAssignedOrderIdIsNull(
                DeliveryPartnerProfileStatus.ACTIVE, DeliveryAvailabilityStatus.AVAILABLE))
                .thenReturn(List.of(recentPartner, neverAssignedPartner));

        // Concurrent racer grabs neverAssignedPartner first -> heap falls back deterministically to recentPartner!
        when(partnerRepository.atomicallyReserveIfAvailable(eq(partner1Id), eq(orderId), any()))
                .thenReturn(Optional.empty());
        when(partnerRepository.atomicallyReserveIfAvailable(eq(partner2Id), eq(orderId), any()))
                .thenReturn(Optional.of(recentPartner));

        Optional<DeliveryAssignmentResponse> assigned = assignmentService.tryAutoAssignOnOrderReady(readyOrder);
        assertThat(assigned).isPresent();
        assertThat(assigned.get().status()).isEqualTo(DeliveryAssignmentStatus.ASSIGNED);
        assertThat(assigned.get().deliveryPartnerId()).isEqualTo(partner2Id);

        ArgumentCaptor<DeliveryLifecycleEvent> eventCaptor = ArgumentCaptor.forClass(DeliveryLifecycleEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().eventType()).isEqualTo(DeliveryEventType.PARTNER_ASSIGNED);

        // No eligible partner -> creates PENDING_ASSIGNMENT & preserves READY_FOR_PICKUP without faking assignment
        when(partnerRepository.findByProfileStatusAndAvailabilityStatusAndCurrentAssignedOrderIdIsNull(
                DeliveryPartnerProfileStatus.ACTIVE, DeliveryAvailabilityStatus.AVAILABLE))
                .thenReturn(List.of());
        Optional<DeliveryAssignmentResponse> pending = assignmentService.tryAutoAssignOnOrderReady(readyOrder);
        assertThat(pending).isPresent();
        assertThat(pending.get().status()).isEqualTo(DeliveryAssignmentStatus.PENDING_ASSIGNMENT);
        assertThat(pending.get().deliveryPartnerId()).isNull();
        assertThat(readyOrder.getOrderStatus()).isEqualTo(OrderStatus.READY_FOR_PICKUP);

        // Admin manual assignment compensating rollback if duplicate order index fires after reserving partner
        Order readyOrder2 = orderInStatus(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PAID);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(readyOrder2));
        when(partnerRepository.findById(partner1Id)).thenReturn(Optional.of(neverAssignedPartner));
        when(partnerRepository.atomicallyReserveIfAvailable(eq(partner1Id), eq(orderId), any()))
                .thenReturn(Optional.of(neverAssignedPartner));
        when(assignmentRepository.save(any())).thenThrow(new DuplicateKeyException("uniq_active_assignment_per_order"));

        assertThatThrownBy(() -> assignmentService.assignByAdmin(
                adminId, new ManualDeliveryAssignmentRequest(orderId, partner1Id, "Manual")))
                .isInstanceOf(ResourceConflictException.class);
        verify(partnerRepository).atomicallyReleasePartner(eq(partner1Id), eq(orderId), any(), eq(false));
    }

    @Test
    void enforcesPartnerWorkflowOrderSyncRejectionAndReassignment() {
        Order readyOrder = orderInStatus(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PAID);
        Order preparingOrder = orderInStatus(OrderStatus.PREPARING, PaymentStatus.PAID);
        DeliveryPartner partner1 = partner(partner1Id, partner1UserId, null);
        DeliveryPartner partner2 = partner(partner2Id, partner2UserId, Instant.now().minusSeconds(120));
        ReflectionTestUtils.setField(partner1, "id", new ObjectId().toHexString());
        ReflectionTestUtils.setField(partner2, "id", new ObjectId().toHexString());

        stubActivePartnerUser(partner1UserId);
        stubActivePartnerUser(partner2UserId);

        when(partnerRepository.findByUserId(partner1UserId)).thenReturn(Optional.of(partner1));
        when(partnerRepository.findByUserId(partner2UserId)).thenReturn(Optional.of(partner2));
        when(partnerRepository.findById(partner1.getId())).thenReturn(Optional.of(partner1));
        when(partnerRepository.findById(partner2.getId())).thenReturn(Optional.of(partner2));

        DeliveryAssignment assignment = DeliveryAssignment.createAssigned(
                readyOrder, partner1, adminId, Role.ADMIN, Instant.now(), "Dispatched"
        );
        ReflectionTestUtils.setField(assignment, "id", assignmentId);
        when(assignmentRepository.findById(assignmentId)).thenReturn(Optional.of(assignment));

        // 1. Another partner cannot accept or touch this assignment
        assertThatThrownBy(() -> assignmentService.acceptAssignment(partner2UserId, assignmentId))
                .isInstanceOf(ForbiddenOperationException.class);

        // 2. Pickup before acceptance must be rejected!
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(readyOrder));
        assertThatThrownBy(() -> assignmentService.markPickedUp(partner1UserId, assignmentId))
                .isInstanceOf(ResourceConflictException.class);

        // 3. Accept -> verify ACCEPTED, then block pickup if order is still PREPARING
        DeliveryAssignmentResponse accepted = assignmentService.acceptAssignment(partner1UserId, assignmentId);
        assertThat(accepted.status()).isEqualTo(DeliveryAssignmentStatus.ACCEPTED);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(preparingOrder));
        assertThatThrownBy(() -> assignmentService.markPickedUp(partner1UserId, assignmentId))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("READY_FOR_PICKUP");

        // 4. Admin reassigns ACCEPTED assignment to partner2 cleanly
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(readyOrder));
        when(partnerRepository.atomicallyReserveIfAvailable(eq(partner2.getId()), eq(orderId), any()))
                .thenReturn(Optional.of(partner2));
        DeliveryAssignmentResponse reassigned = assignmentService.reassignByAdmin(
                adminId, assignmentId, new ReassignDeliveryRequest(partner2.getId(), "Partner requested switch")
        );
        assertThat(reassigned.deliveryPartnerId()).isEqualTo(partner2.getId());
        assertThat(reassigned.status()).isEqualTo(DeliveryAssignmentStatus.ASSIGNED);
        verify(partnerRepository).atomicallyReleasePartner(eq(partner1.getId()), eq(orderId), any(), eq(false));

        // 5. Partner2 accepts -> picks up (Order -> OUT_FOR_DELIVERY) -> delivers (Order -> DELIVERED)
        assignmentService.acceptAssignment(partner2UserId, assignmentId);
        DeliveryAssignmentResponse pickedUp = assignmentService.markPickedUp(partner2UserId, assignmentId);
        assertThat(pickedUp.status()).isEqualTo(DeliveryAssignmentStatus.PICKED_UP);
        verify(orderService).synchronizeDeliveryStatusTransition(
                eq(orderId), eq(OrderStatus.OUT_FOR_DELIVERY), eq(partner2UserId), eq(Role.DELIVERY_PARTNER), any(), any()
        );

        // Cannot reassign after pickup
        assertThatThrownBy(() -> assignmentService.reassignByAdmin(
                adminId, assignmentId, new ReassignDeliveryRequest(partner1.getId(), "Too late")))
                .isInstanceOf(ResourceConflictException.class);

        Order outForDeliveryOrder = orderInStatus(OrderStatus.OUT_FOR_DELIVERY, PaymentStatus.PAID);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(outForDeliveryOrder));
        DeliveryAssignmentResponse delivered = assignmentService.markDelivered(partner2UserId, assignmentId);
        assertThat(delivered.status()).isEqualTo(DeliveryAssignmentStatus.DELIVERED);
        assertThat(delivered.active()).isFalse();
        verify(orderService).synchronizeDeliveryStatusTransition(
                eq(orderId), eq(OrderStatus.DELIVERED), eq(partner2UserId), eq(Role.DELIVERY_PARTNER), any(), any()
        );
        verify(partnerRepository).atomicallyReleasePartner(eq(partner2.getId()), eq(orderId), any(), eq(true));

        // Delivered assignment cannot be reopened/accepted/delivered again
        assertThatThrownBy(() -> assignmentService.acceptAssignment(partner2UserId, assignmentId))
                .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void enforcesPartnerRejectionPrepaymentGateAndTrackingAuthorization() {
        Order readyOrder = orderInStatus(OrderStatus.READY_FOR_PICKUP, PaymentStatus.PENDING);
        deliveryProperties.setRequirePrepayment(true);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(readyOrder));

        // Unpaid order rejected when prepayment required
        assertThatThrownBy(() -> assignmentService.assignByAdmin(
                adminId, new ManualDeliveryAssignmentRequest(orderId, null, "Assign")))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("payment");

        // Reject releases partner back to AVAILABLE
        DeliveryPartner partner1 = partner(new ObjectId().toHexString(), partner1UserId, null);
        stubActivePartnerUser(partner1UserId);
        when(partnerRepository.findByUserId(partner1UserId)).thenReturn(Optional.of(partner1));
        DeliveryAssignment assignment = DeliveryAssignment.createAssigned(
                readyOrder, partner1, adminId, Role.ADMIN, Instant.now(), "Assigned"
        );
        ReflectionTestUtils.setField(assignment, "id", assignmentId);
        when(assignmentRepository.findById(assignmentId)).thenReturn(Optional.of(assignment));

        DeliveryAssignmentResponse rejected = assignmentService.rejectAssignment(
                partner1UserId, assignmentId, new RejectDeliveryAssignmentRequest("Flat tire")
        );
        assertThat(rejected.status()).isEqualTo(DeliveryAssignmentStatus.REJECTED);
        assertThat(rejected.active()).isFalse();
        verify(partnerRepository, times(1)).atomicallyReleasePartner(eq(partner1.getId()), eq(orderId), any(), eq(false));

        // Cancelled/rejected assignments cannot be marked delivered
        assertThatThrownBy(() -> assignmentService.markDelivered(partner1UserId, assignmentId))
                .isInstanceOf(ResourceConflictException.class);

        // Tracking authorization across CUSTOMER, RESTAURANT, DELIVERY_PARTNER, ADMIN
        Restaurant rest = Restaurant.create(ownerId, "Kitchen", "Desc", List.of("Indian"),
                "Addr", "+91 9876543210", "k@test.com", LocalTime.of(9, 0), LocalTime.of(22, 0), true);
        ReflectionTestUtils.setField(rest, "id", restaurantId);
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(rest));
        when(assignmentRepository.findFirstByOrderIdAndActiveTrue(orderId)).thenReturn(Optional.of(assignment));
        when(partnerRepository.findById(partner1.getId())).thenReturn(Optional.of(partner1));

        OrderDeliveryTrackingResponse custTrack = assignmentService.getDeliveryTrackingForOrder(
                customerId, Role.CUSTOMER, orderId
        );
        assertThat(custTrack.liveTrackingAvailable()).isFalse();
        assertThat(custTrack.partner().fullName()).isEqualTo("Partner " + partner1.getId());

        String otherUser = new ObjectId().toHexString();
        assertThatThrownBy(() -> assignmentService.getDeliveryTrackingForOrder(otherUser, Role.CUSTOMER, orderId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> assignmentService.getDeliveryTrackingForOrder(otherUser, Role.RESTAURANT, orderId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> assignmentService.getDeliveryTrackingForOrder(otherUser, Role.DELIVERY_PARTNER, orderId))
                .isInstanceOf(ForbiddenOperationException.class);

        assertThat(assignmentService.getDeliveryTrackingForOrder(ownerId, Role.RESTAURANT, orderId).orderId())
                .isEqualTo(orderId);
        assertThat(assignmentService.getDeliveryTrackingForOrder(adminId, Role.ADMIN, orderId).assignmentId())
                .isEqualTo(assignmentId);
    }

    private void stubActivePartnerUser(String userId) {
        User u = User.createWithRole("Partner", userId + "@del.com", "hash", "+91 9800000001",
                Role.DELIVERY_PARTNER, true);
        ReflectionTestUtils.setField(u, "id", userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
    }

    private DeliveryPartner partner(String id, String userId, Instant lastAssignedAt) {
        DeliveryPartner p = DeliveryPartner.registerProfile(
                userId, "Partner " + id, "+91 9811111111", VehicleType.BIKE, "KA01XX0001", "Bengaluru"
        );
        ReflectionTestUtils.setField(p, "id", id);
        p.updateProfileStatusByAdmin(DeliveryPartnerProfileStatus.ACTIVE, "Approved");
        p.updateSelfAvailability(DeliveryAvailabilityStatus.AVAILABLE);
        if (lastAssignedAt != null) {
            ReflectionTestUtils.setField(p, "lastAssignedAt", lastAssignedAt);
        }
        return p;
    }

    private Order orderInStatus(OrderStatus status, PaymentStatus payStatus) {
        FoodItem f = FoodItem.create(restaurantId, "m1", "Biryani", "Desc", "Biryani",
                new BigDecimal("250.00"), null, false, true, 15);
        ReflectionTestUtils.setField(f, "id", new ObjectId().toHexString());
        Order o = Order.place(
                "CR-20261220-DEL01", customerId, restaurantId, "Kitchen", null,
                List.of(OrderItem.snapshotFrom(f, 1)), new BigDecimal("250.00"),
                new BigDecimal("40.00"), new BigDecimal("12.50"), new BigDecimal("302.50"), "INR",
                DeliveryAddress.snapshot("Buyer", "+91 9800000001", "Flat 10", "", "Indiranagar",
                        "Bengaluru", "Karnataka", "560038", "India"),
                "", Instant.now()
        );
        ReflectionTestUtils.setField(o, "id", orderId);
        ReflectionTestUtils.setField(o, "orderStatus", status);
        ReflectionTestUtils.setField(o, "paymentStatus", payStatus);
        return o;
    }
}
