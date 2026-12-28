package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.config.NotificationEmailProperties;
import com.fooddelivery.domain.enums.DeliveryEventType;
import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentNotificationEventType;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.enums.VehicleType;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.Notification;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.NotificationResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.UnreadNotificationCountResponse;
import com.fooddelivery.event.DeliveryLifecycleEvent;
import com.fooddelivery.event.OrderPlacedEvent;
import com.fooddelivery.event.OrderStatusChangedEvent;
import com.fooddelivery.event.PaymentLifecycleNotificationEvent;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.NotificationRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.EmailNotificationService;
import com.fooddelivery.service.NotificationService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class NotificationServiceAndListenerTest {

    private NotificationRepository notificationRepository;
    private EmailNotificationService emailNotificationService;
    private NotificationServiceImpl notificationService;

    private RestaurantRepository restaurantRepository;
    private DeliveryPartnerRepository deliveryPartnerRepository;
    private DeliveryAssignmentRepository deliveryAssignmentRepository;
    private OrderRepository orderRepository;
    private UserRepository userRepository;
    private DomainNotificationEventListener listener;

    private String customerId;
    private String ownerId;
    private String partnerId;
    private String partnerUserId;
    private String adminId;
    private String restaurantId;
    private String orderId;
    private String assignmentId;
    private String paymentId;
    private String notificationId;

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        emailNotificationService = mock(EmailNotificationService.class);
        notificationService = new NotificationServiceImpl(notificationRepository, singleBeanProvider(emailNotificationService));

        restaurantRepository = mock(RestaurantRepository.class);
        deliveryPartnerRepository = mock(DeliveryPartnerRepository.class);
        deliveryAssignmentRepository = mock(DeliveryAssignmentRepository.class);
        orderRepository = mock(OrderRepository.class);
        userRepository = mock(UserRepository.class);

        listener = new DomainNotificationEventListener(
                notificationService,
                restaurantRepository,
                deliveryPartnerRepository,
                deliveryAssignmentRepository,
                orderRepository,
                userRepository
        );

        customerId = new ObjectId().toHexString();
        ownerId = new ObjectId().toHexString();
        partnerId = new ObjectId().toHexString();
        partnerUserId = new ObjectId().toHexString();
        adminId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        assignmentId = new ObjectId().toHexString();
        paymentId = new ObjectId().toHexString();
        notificationId = new ObjectId().toHexString();
    }

    @Test
    void supportsRecipientIsolatedReadUnreadDeleteAndDeduplication() {
        Notification n = Notification.create(
                customerId, Role.CUSTOMER, NotificationType.ORDER_PLACED,
                "Order placed", "Your order is placed.", "ORDER", orderId, "dedup-1"
        );
        ReflectionTestUtils.setField(n, "id", notificationId);

        when(notificationRepository.existsByDedupKey("dedup-1")).thenReturn(false).thenReturn(true);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification saved = inv.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", notificationId);
            }
            return saved;
        });
        when(emailNotificationService.dispatchIfEnabled(any())).thenThrow(new RuntimeException("SMTP unavailable"));

        // Email failure does NOT fail notification creation
        Optional<NotificationResponse> created = notificationService.createNotificationIdempotent(
                customerId, Role.CUSTOMER, NotificationType.ORDER_PLACED,
                "Order placed", "Your order is placed.", "ORDER", orderId, "dedup-1"
        );
        assertThat(created).isPresent();
        assertThat(created.get().read()).isFalse();

        // Duplicate key skips creation cleanly
        Optional<NotificationResponse> dup = notificationService.createNotificationIdempotent(
                customerId, Role.CUSTOMER, NotificationType.ORDER_PLACED,
                "Order placed", "Your order is placed.", "ORDER", orderId, "dedup-1"
        );
        assertThat(dup).isEmpty();
        verify(notificationRepository, times(1)).save(any(Notification.class));

        // DB race DuplicateKeyException also swallows safely without throwing
        when(notificationRepository.existsByDedupKey("dedup-race")).thenReturn(false);
        when(notificationRepository.save(any(Notification.class))).thenThrow(new DuplicateKeyException("dup"));
        assertThat(notificationService.createNotificationIdempotent(
                customerId, Role.CUSTOMER, NotificationType.ORDER_PLACED,
                "Order placed", "Body", "ORDER", orderId, "dedup-race"
        )).isEmpty();

        // Ownership & read/unread/delete
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(n));
        String otherUser = new ObjectId().toHexString();
        assertThatThrownBy(() -> notificationService.markAsRead(otherUser, notificationId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> notificationService.deleteNotification(otherUser, notificationId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> notificationService.markAsRead(customerId, "bad-id"))
                .isInstanceOf(InvalidRequestException.class);

        when(notificationRepository.save(any(Notification.class))).thenReturn(n);
        NotificationResponse read = notificationService.markAsRead(customerId, notificationId);
        assertThat(read.read()).isTrue();

        when(notificationRepository.markAllAsReadForRecipient(eq(customerId), any())).thenReturn(3L);
        assertThat(notificationService.markAllAsRead(customerId)).isEqualTo(3L);

        when(notificationRepository.countByRecipientUserIdAndReadFalse(customerId)).thenReturn(2L);
        UnreadNotificationCountResponse countResp = notificationService.getUnreadCount(customerId);
        assertThat(countResp.unreadCount()).isEqualTo(2L);

        when(notificationRepository.findNotificationsForRecipient(eq(customerId), eq(false), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(n)));
        PagedResponse<NotificationResponse> paged = notificationService.getMyNotifications(customerId, false, null, 0, 20);
        assertThat(paged.content()).hasSize(1);

        notificationService.deleteNotification(customerId, notificationId);
        verify(notificationRepository).delete(n);
    }

    @Test
    void emailServiceRespectsDisabledDefaultAndLogsSafelyWhenConfigured() {
        NotificationEmailProperties props = new NotificationEmailProperties();
        EmailNotificationServiceImpl disabledSender = new EmailNotificationServiceImpl(props);
        Notification sample = Notification.create(
                customerId, Role.CUSTOMER, NotificationType.PAYMENT_SUCCESSFUL,
                "Paid", "Done", "PAYMENT", paymentId, "key"
        );

        assertThat(disabledSender.isEnabled()).isFalse();
        assertThat(disabledSender.dispatchIfEnabled(sample)).isFalse();

        props.setEnabled(true);
        props.setProvider("disabled");
        assertThat(disabledSender.dispatchIfEnabled(sample)).isFalse();

        props.setProvider("log");
        assertThat(disabledSender.dispatchIfEnabled(sample)).isTrue();
    }

    @Test
    void listenerCreatesNotificationsAcrossAllRolesAndDeduplicatesPickupMilestone() {
        List<Notification> persisted = new ArrayList<>();
        when(notificationRepository.existsByDedupKey(any())).thenAnswer(inv -> {
            String k = inv.getArgument(0);
            return persisted.stream().anyMatch(p -> k.equals(p.getDedupKey()));
        });
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification entity = inv.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", new ObjectId().toHexString());
            persisted.add(entity);
            return entity;
        });

        Restaurant rest = Restaurant.create(
                ownerId, "Spice Bowl", "Desc", List.of("Indian"),
                "Indiranagar", "+91 9000000000", "owner@spice.com",
                LocalTime.of(9, 0), LocalTime.of(23, 0), true
        );
        ReflectionTestUtils.setField(rest, "id", restaurantId);
        when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(rest));

        DeliveryPartner partner = DeliveryPartner.registerProfile(
                partnerUserId, "Ravi Rider", "+91 9888888888", VehicleType.BIKE, "KA01XX9999", "Bengaluru"
        );
        ReflectionTestUtils.setField(partner, "id", partnerId);
        when(deliveryPartnerRepository.findById(partnerId)).thenReturn(Optional.of(partner));

        User admin = User.createWithRole("Admin", "admin@craveroute.com", "hash", "+91 9777777777", Role.ADMIN, true);
        ReflectionTestUtils.setField(admin, "id", adminId);
        when(userRepository.findByRoleAndActiveTrue(Role.ADMIN)).thenReturn(List.of(admin));

        Order order = mock(Order.class);
        when(order.getRestaurantId()).thenReturn(restaurantId);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        // 1. Order placed -> Customer ORDER_PLACED + Restaurant NEW_ORDER_RECEIVED
        listener.onOrderPlaced(new OrderPlacedEvent(
                orderId, "CR-20261220-001", customerId, restaurantId, "Spice Bowl",
                new BigDecimal("420.00"), "INR", Instant.now()
        ));

        // 2. Payment captured & Payment failed -> Customer + Restaurant + Admin on fail
        listener.onPaymentEvent(new PaymentLifecycleNotificationEvent(
                PaymentNotificationEventType.PAYMENT_CAPTURED,
                paymentId, "PAY-1", orderId, "CR-20261220-001", customerId,
                new BigDecimal("420.00"), BigDecimal.ZERO, "INR", null, "v1", Instant.now()
        ));
        listener.onPaymentEvent(new PaymentLifecycleNotificationEvent(
                PaymentNotificationEventType.PAYMENT_FAILED,
                paymentId, "PAY-2", orderId, "CR-20261220-001", customerId,
                new BigDecimal("420.00"), BigDecimal.ZERO, "INR", "Card declined", "f1", Instant.now()
        ));

        // 3. Ready for pickup with existing partner -> Customer ORDER_READY_FOR_PICKUP + Partner DELIVERY_PICKUP_READY
        DeliveryAssignment activeAssignment = mock(DeliveryAssignment.class);
        when(activeAssignment.getId()).thenReturn(assignmentId);
        when(activeAssignment.getDeliveryPartnerUserId()).thenReturn(partnerUserId);
        when(deliveryAssignmentRepository.findFirstByOrderIdAndActiveTrue(orderId))
                .thenReturn(Optional.of(activeAssignment));

        listener.onOrderStatusChanged(new OrderStatusChangedEvent(
                orderId, "CR-20261220-001", customerId, restaurantId, "Spice Bowl",
                OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP, ownerId, Role.RESTAURANT, "Packed", Instant.now()
        ));

        // 4. Both Delivery ORDER_PICKED_UP and Order OUT_FOR_DELIVERY share canonical dedup key -> ONLY 1 Customer pickup notification!
        Instant ts = Instant.now();
        listener.onOrderStatusChanged(new OrderStatusChangedEvent(
                orderId, "CR-20261220-001", customerId, restaurantId, "Spice Bowl",
                OrderStatus.READY_FOR_PICKUP, OrderStatus.OUT_FOR_DELIVERY, partnerUserId, Role.DELIVERY_PARTNER, "Picked up", ts
        ));
        listener.onDeliveryEvent(new DeliveryLifecycleEvent(
                DeliveryEventType.ORDER_PICKED_UP, orderId, "CR-20261220-001", assignmentId,
                partnerId, restaurantId, customerId, "Picked up", ts
        ));

        // 5. No partner available -> Admin alert
        listener.onDeliveryEvent(new DeliveryLifecycleEvent(
                DeliveryEventType.NO_PARTNER_AVAILABLE, orderId, "CR-20261220-001", assignmentId,
                null, restaurantId, customerId, "No rider free", ts
        ));

        assertThat(persisted)
                .extracting(Notification::getType)
                .contains(
                        NotificationType.ORDER_PLACED,
                        NotificationType.NEW_ORDER_RECEIVED,
                        NotificationType.PAYMENT_SUCCESSFUL,
                        NotificationType.ORDER_PAYMENT_RECEIVED,
                        NotificationType.PAYMENT_FAILED,
                        NotificationType.ADMIN_PAYMENT_FAILED,
                        NotificationType.ORDER_READY_FOR_PICKUP,
                        NotificationType.DELIVERY_PICKUP_READY,
                        NotificationType.ORDER_PICKED_UP,
                        NotificationType.ADMIN_DELIVERY_NO_PARTNER
                );

        long pickupCount = persisted.stream()
                .filter(n -> n.getType() == NotificationType.ORDER_PICKED_UP)
                .count();
        assertThat(pickupCount).isEqualTo(1L);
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
