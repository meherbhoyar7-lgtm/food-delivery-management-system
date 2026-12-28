package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.DeliveryEventType;
import com.fooddelivery.domain.enums.NotificationType;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryAssignment;
import com.fooddelivery.domain.model.DeliveryPartner;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.event.DeliveryLifecycleEvent;
import com.fooddelivery.event.OrderPlacedEvent;
import com.fooddelivery.event.OrderStatusChangedEvent;
import com.fooddelivery.event.PaymentLifecycleNotificationEvent;
import com.fooddelivery.repository.DeliveryAssignmentRepository;
import com.fooddelivery.repository.DeliveryPartnerRepository;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.repository.UserRepository;
import com.fooddelivery.service.NotificationService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Translates committed domain events across Orders, Payments, and Delivery into deduplicated
 * in-app notifications without ever propagating failures back to core business workflows.
 */
@Component
public class DomainNotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(DomainNotificationEventListener.class);

    private final NotificationService notificationService;
    private final RestaurantRepository restaurantRepository;
    private final DeliveryPartnerRepository deliveryPartnerRepository;
    private final DeliveryAssignmentRepository deliveryAssignmentRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    public DomainNotificationEventListener(
            NotificationService notificationService,
            RestaurantRepository restaurantRepository,
            DeliveryPartnerRepository deliveryPartnerRepository,
            DeliveryAssignmentRepository deliveryAssignmentRepository,
            OrderRepository orderRepository,
            UserRepository userRepository
    ) {
        this.notificationService = notificationService;
        this.restaurantRepository = restaurantRepository;
        this.deliveryPartnerRepository = deliveryPartnerRepository;
        this.deliveryAssignmentRepository = deliveryAssignmentRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderPlaced(OrderPlacedEvent event) {
        if (event == null || event.orderId() == null) {
            return;
        }
        String restName = safeText(event.restaurantName(), "the restaurant");
        String totalDisplay = formatMoney(event.currency(), event.grandTotal());

        safeSend(
                event.customerId(),
                Role.CUSTOMER,
                NotificationType.ORDER_PLACED,
                "Order placed: " + event.orderNumber(),
                "Your order " + event.orderNumber() + " at " + restName
                        + (totalDisplay != null ? " (" + totalDisplay + ")" : "") + " has been placed.",
                "ORDER",
                event.orderId(),
                "order-placed:" + event.orderId() + ":" + event.customerId()
        );

        String ownerId = resolveRestaurantOwnerId(event.restaurantId());
        if (ownerId != null) {
            safeSend(
                    ownerId,
                    Role.RESTAURANT,
                    NotificationType.NEW_ORDER_RECEIVED,
                    "New order received: " + event.orderNumber(),
                    "A new order " + event.orderNumber()
                            + (totalDisplay != null ? " (" + totalDisplay + ")" : "")
                            + " has arrived for " + restName + ".",
                    "ORDER",
                    event.orderId(),
                    "new-order:" + event.orderId() + ":" + ownerId
            );
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        if (event == null || event.orderId() == null || event.newStatus() == null) {
            return;
        }
        OrderStatus newStatus = event.newStatus();
        String restName = safeText(event.restaurantName(), "the restaurant");
        String noteSuffix = (event.note() != null && !event.note().isBlank())
                ? " Details: " + event.note().trim()
                : "";

        switch (newStatus) {
            case CONFIRMED -> safeSend(
                    event.customerId(), Role.CUSTOMER, NotificationType.ORDER_ACCEPTED,
                    "Order accepted: " + event.orderNumber(),
                    restName + " confirmed your order " + event.orderNumber() + ".",
                    "ORDER", event.orderId(),
                    "order-milestone:" + event.orderId() + ":CONFIRMED:" + event.customerId()
            );
            case PREPARING -> safeSend(
                    event.customerId(), Role.CUSTOMER, NotificationType.ORDER_PREPARING,
                    "Preparing your order: " + event.orderNumber(),
                    restName + " has started preparing order " + event.orderNumber() + ".",
                    "ORDER", event.orderId(),
                    "order-milestone:" + event.orderId() + ":PREPARING:" + event.customerId()
            );
            case READY_FOR_PICKUP -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.ORDER_READY_FOR_PICKUP,
                        "Order ready for pickup: " + event.orderNumber(),
                        "Order " + event.orderNumber() + " from " + restName + " is packed and ready for pickup.",
                        "ORDER", event.orderId(),
                        "order-milestone:" + event.orderId() + ":READY_FOR_PICKUP:" + event.customerId()
                );
                notifyAssignedPartnerPickupReady(event);
            }
            case OUT_FOR_DELIVERY -> safeSend(
                    event.customerId(), Role.CUSTOMER, NotificationType.ORDER_PICKED_UP,
                    "Order picked up: " + event.orderNumber(),
                    "Your order " + event.orderNumber() + " is out for delivery.",
                    "ORDER", event.orderId(),
                    "order-milestone:" + event.orderId() + ":OUT_FOR_DELIVERY:" + event.customerId()
            );
            case DELIVERED -> safeSend(
                    event.customerId(), Role.CUSTOMER, NotificationType.ORDER_DELIVERED,
                    "Order delivered: " + event.orderNumber(),
                    "Your order " + event.orderNumber() + " from " + restName + " has been delivered. Enjoy your meal!",
                    "ORDER", event.orderId(),
                    "order-milestone:" + event.orderId() + ":DELIVERED:" + event.customerId()
            );
            case REJECTED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.ORDER_REJECTED,
                        "Order rejected: " + event.orderNumber(),
                        restName + " could not fulfill order " + event.orderNumber() + "." + noteSuffix,
                        "ORDER", event.orderId(),
                        "order-milestone:" + event.orderId() + ":REJECTED:" + event.customerId()
                );
                notifyActiveAdmins(
                        NotificationType.ADMIN_ORDER_CANCELLED_OR_REJECTED,
                        "Order rejected: " + event.orderNumber(),
                        "Order " + event.orderNumber() + " was rejected by " + restName + "." + noteSuffix,
                        "ORDER", event.orderId(),
                        "admin-order-term:" + event.orderId() + ":REJECTED"
                );
            }
            case CANCELLED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.ORDER_CANCELLED,
                        "Order cancelled: " + event.orderNumber(),
                        "Order " + event.orderNumber() + " has been cancelled." + noteSuffix,
                        "ORDER", event.orderId(),
                        "order-milestone:" + event.orderId() + ":CANCELLED:" + event.customerId()
                );
                String ownerId = resolveRestaurantOwnerId(event.restaurantId());
                if (ownerId != null) {
                    NotificationType ownerType = event.changedByRole() == Role.CUSTOMER
                            ? NotificationType.ORDER_CANCELLED_BY_CUSTOMER
                            : NotificationType.ADMIN_OPERATIONAL_ALERT;
                    String title = event.changedByRole() == Role.CUSTOMER
                            ? "Customer cancelled order: " + event.orderNumber()
                            : "Order cancelled: " + event.orderNumber();
                    safeSend(
                            ownerId, Role.RESTAURANT, ownerType,
                            title,
                            "Order " + event.orderNumber() + " at " + restName + " was cancelled." + noteSuffix,
                            "ORDER", event.orderId(),
                            "rest-order-cancel:" + event.orderId() + ":" + ownerId
                    );
                }
                notifyActiveAdmins(
                        NotificationType.ADMIN_ORDER_CANCELLED_OR_REJECTED,
                        "Order cancelled: " + event.orderNumber(),
                        "Order " + event.orderNumber() + " was cancelled by " + event.changedByRole() + "." + noteSuffix,
                        "ORDER", event.orderId(),
                        "admin-order-term:" + event.orderId() + ":CANCELLED"
                );
            }
            default -> {
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPaymentEvent(PaymentLifecycleNotificationEvent event) {
        if (event == null || event.eventType() == null || event.orderId() == null) {
            return;
        }
        String amountStr = formatMoney(event.currency(), event.amount());
        String refundStr = formatMoney(event.currency(), event.refundedAmount());
        String suffix = (event.dedupSuffix() != null && !event.dedupSuffix().isBlank())
                ? event.dedupSuffix().trim()
                : String.valueOf(occurredEpoch(event.occurredAt()));
        String ownerId = resolveRestaurantOwnerByOrderId(event.orderId());

        switch (event.eventType()) {
            case PAYMENT_CAPTURED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.PAYMENT_SUCCESSFUL,
                        "Payment confirmed: " + event.orderNumber(),
                        "Payment " + safeText(event.paymentReference(), "")
                                + (amountStr != null ? " of " + amountStr : "") + " succeeded for order " + event.orderNumber() + ".",
                        "PAYMENT", event.paymentId(),
                        "payment-captured:" + event.paymentId() + ":" + event.customerId()
                );
                if (ownerId != null) {
                    safeSend(
                            ownerId, Role.RESTAURANT, NotificationType.ORDER_PAYMENT_RECEIVED,
                            "Payment received for order: " + event.orderNumber(),
                            "Customer payment" + (amountStr != null ? " (" + amountStr + ")" : "")
                                    + " is confirmed for order " + event.orderNumber() + ".",
                            "ORDER", event.orderId(),
                            "rest-payment-captured:" + event.paymentId() + ":" + ownerId
                    );
                }
            }
            case PAYMENT_FAILED -> {
                String reason = safeText(event.failureReason(), "Payment could not be completed.");
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.PAYMENT_FAILED,
                        "Payment failed: " + event.orderNumber(),
                        "Payment attempt for order " + event.orderNumber() + " failed. " + reason,
                        "PAYMENT", event.paymentId(),
                        "payment-failed:" + event.paymentId() + ":" + suffix + ":" + event.customerId()
                );
                if (ownerId != null) {
                    safeSend(
                            ownerId, Role.RESTAURANT, NotificationType.ORDER_PAYMENT_FAILED,
                            "Payment failed for order: " + event.orderNumber(),
                            "A payment attempt for order " + event.orderNumber() + " failed.",
                            "ORDER", event.orderId(),
                            "rest-payment-failed:" + event.paymentId() + ":" + suffix + ":" + ownerId
                    );
                }
                notifyActiveAdmins(
                        NotificationType.ADMIN_PAYMENT_FAILED,
                        "Payment failure alert: " + event.orderNumber(),
                        "Payment " + safeText(event.paymentReference(), event.paymentId()) + " failed. " + reason,
                        "PAYMENT", event.paymentId(),
                        "admin-payment-failed:" + event.paymentId() + ":" + suffix
                );
            }
            case REFUND_INITIATED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.REFUND_INITIATED,
                        "Refund initiated: " + event.orderNumber(),
                        "A refund" + (refundStr != null ? " of " + refundStr : "")
                                + " has been initiated for order " + event.orderNumber() + ".",
                        "PAYMENT", event.paymentId(),
                        "refund-initiated:" + event.paymentId() + ":" + suffix + ":" + event.customerId()
                );
                if (ownerId != null) {
                    safeSend(
                            ownerId, Role.RESTAURANT, NotificationType.ORDER_REFUND_UPDATED,
                            "Refund initiated for order: " + event.orderNumber(),
                            "A refund was initiated for order " + event.orderNumber() + ".",
                            "ORDER", event.orderId(),
                            "rest-refund-init:" + event.paymentId() + ":" + suffix + ":" + ownerId
                    );
                }
            }
            case REFUND_PROCESSED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.REFUND_PROCESSED,
                        "Refund completed: " + event.orderNumber(),
                        "Your refund" + (refundStr != null ? " of " + refundStr : "")
                                + " for order " + event.orderNumber() + " has been processed.",
                        "PAYMENT", event.paymentId(),
                        "refund-processed:" + event.paymentId() + ":" + suffix + ":" + event.customerId()
                );
                if (ownerId != null) {
                    safeSend(
                            ownerId, Role.RESTAURANT, NotificationType.ORDER_REFUND_UPDATED,
                            "Refund completed for order: " + event.orderNumber(),
                            "Refund processing completed for order " + event.orderNumber() + ".",
                            "ORDER", event.orderId(),
                            "rest-refund-proc:" + event.paymentId() + ":" + suffix + ":" + ownerId
                    );
                }
            }
            case REFUND_FAILED -> {
                String reason = safeText(event.failureReason(), "Gateway refund failed.");
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.REFUND_FAILED,
                        "Refund issue: " + event.orderNumber(),
                        "Refund processing for order " + event.orderNumber() + " failed and requires support review.",
                        "PAYMENT", event.paymentId(),
                        "refund-failed:" + event.paymentId() + ":" + suffix + ":" + event.customerId()
                );
                notifyActiveAdmins(
                        NotificationType.ADMIN_REFUND_FAILED,
                        "Refund failure alert: " + event.orderNumber(),
                        "Refund failure for payment " + safeText(event.paymentReference(), event.paymentId()) + ": " + reason,
                        "PAYMENT", event.paymentId(),
                        "admin-refund-failed:" + event.paymentId() + ":" + suffix
                );
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDeliveryEvent(DeliveryLifecycleEvent event) {
        if (event == null || event.eventType() == null || event.orderId() == null) {
            return;
        }
        String partnerUserId = resolvePartnerUserId(event.deliveryPartnerId());
        long epochMs = occurredEpoch(event.occurredAt());
        String orderNum = safeText(event.orderNumber(), event.orderId());

        switch (event.eventType()) {
            case PARTNER_ASSIGNED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.DELIVERY_PARTNER_ASSIGNED,
                        "Delivery partner assigned: " + orderNum,
                        "A delivery partner has been assigned to your order " + orderNum + ".",
                        "DELIVERY_ASSIGNMENT", event.assignmentId(),
                        "cust-partner-assigned:" + event.assignmentId() + ":" + event.deliveryPartnerId() + ":" + event.customerId()
                );
                if (partnerUserId != null) {
                    safeSend(
                            partnerUserId, Role.DELIVERY_PARTNER, NotificationType.DELIVERY_ASSIGNMENT_OFFERED,
                            "New delivery assigned: " + orderNum,
                            "Order " + orderNum + " has been assigned to you for pickup and delivery.",
                            "DELIVERY_ASSIGNMENT", event.assignmentId(),
                            "partner-assigned:" + event.assignmentId() + ":" + epochMs + ":" + partnerUserId
                    );
                }
            }
            case PARTNER_REASSIGNED -> {
                safeSend(
                        event.customerId(), Role.CUSTOMER, NotificationType.DELIVERY_PARTNER_ASSIGNED,
                        "Delivery partner updated: " + orderNum,
                        "Order " + orderNum + " has been reassigned to a new delivery partner.",
                        "DELIVERY_ASSIGNMENT", event.assignmentId(),
                        "cust-partner-reassigned:" + event.assignmentId() + ":" + epochMs + ":" + event.customerId()
                );
                if (partnerUserId != null) {
                    safeSend(
                            partnerUserId, Role.DELIVERY_PARTNER, NotificationType.DELIVERY_REASSIGNED,
                            "Delivery reassigned to you: " + orderNum,
                            "Order " + orderNum + " was reassigned to you. Please review pickup details.",
                            "DELIVERY_ASSIGNMENT", event.assignmentId(),
                            "partner-reassigned:" + event.assignmentId() + ":" + epochMs + ":" + partnerUserId
                    );
                }
            }
            case ASSIGNMENT_ACCEPTED -> {
                if (partnerUserId != null) {
                    safeSend(
                            partnerUserId, Role.DELIVERY_PARTNER, NotificationType.DELIVERY_ASSIGNMENT_ACCEPTED,
                            "Assignment accepted: " + orderNum,
                            "You accepted delivery assignment for order " + orderNum + ". Proceed to restaurant pickup.",
                            "DELIVERY_ASSIGNMENT", event.assignmentId(),
                            "partner-accepted:" + event.assignmentId() + ":" + epochMs + ":" + partnerUserId
                    );
                }
            }
            case ASSIGNMENT_REJECTED -> {
                if (partnerUserId != null) {
                    safeSend(
                            partnerUserId, Role.DELIVERY_PARTNER, NotificationType.DELIVERY_ASSIGNMENT_REJECTED,
                            "Assignment rejected: " + orderNum,
                            "You declined assignment for order " + orderNum + ".",
                            "DELIVERY_ASSIGNMENT", event.assignmentId(),
                            "partner-rejected:" + event.assignmentId() + ":" + epochMs + ":" + partnerUserId
                    );
                }
                notifyActiveAdmins(
                        NotificationType.ADMIN_DELIVERY_REJECTED,
                        "Delivery assignment rejected: " + orderNum,
                        "A delivery partner rejected assignment for order " + orderNum + ". Reason: "
                                + safeText(event.detail(), "unspecified"),
                        "DELIVERY_ASSIGNMENT", event.assignmentId(),
                        "admin-delivery-rejected:" + event.assignmentId() + ":" + epochMs
                );
            }
            case ASSIGNMENT_CANCELLED -> {
                if (partnerUserId != null) {
                    safeSend(
                            partnerUserId, Role.DELIVERY_PARTNER, NotificationType.DELIVERY_CANCELLED,
                            "Delivery cancelled: " + orderNum,
                            "Delivery assignment for order " + orderNum + " was cancelled. "
                                    + safeText(event.detail(), ""),
                            "DELIVERY_ASSIGNMENT", event.assignmentId(),
                            "partner-cancelled:" + event.assignmentId() + ":" + epochMs + ":" + partnerUserId
                    );
                }
            }
            case ORDER_PICKED_UP -> safeSend(
                    event.customerId(), Role.CUSTOMER, NotificationType.ORDER_PICKED_UP,
                    "Order picked up: " + orderNum,
                    "Your order " + orderNum + " has been picked up and is on the way.",
                    "ORDER", event.orderId(),
                    "order-milestone:" + event.orderId() + ":OUT_FOR_DELIVERY:" + event.customerId()
            );
            case ORDER_DELIVERED -> safeSend(
                    event.customerId(), Role.CUSTOMER, NotificationType.ORDER_DELIVERED,
                    "Order delivered: " + orderNum,
                    "Your order " + orderNum + " has been delivered. Enjoy your meal!",
                    "ORDER", event.orderId(),
                    "order-milestone:" + event.orderId() + ":DELIVERED:" + event.customerId()
            );
            case NO_PARTNER_AVAILABLE -> notifyActiveAdmins(
                    NotificationType.ADMIN_DELIVERY_NO_PARTNER,
                    "Delivery dispatch alert: " + orderNum,
                    "No eligible delivery partner is currently available for READY_FOR_PICKUP order " + orderNum + ".",
                    "DELIVERY_ASSIGNMENT", event.assignmentId(),
                    "admin-no-partner:" + event.orderId() + ":" + epochMs
            );
        }
    }

    private void notifyAssignedPartnerPickupReady(OrderStatusChangedEvent event) {
        try {
            DeliveryAssignment assignment = deliveryAssignmentRepository
                    .findFirstByOrderIdAndActiveTrue(event.orderId())
                    .orElse(null);
            if (assignment == null || assignment.getDeliveryPartnerUserId() == null) {
                return;
            }
            String restName = safeText(event.restaurantName(), "the restaurant");
            safeSend(
                    assignment.getDeliveryPartnerUserId(),
                    Role.DELIVERY_PARTNER,
                    NotificationType.DELIVERY_PICKUP_READY,
                    "Pickup ready: " + event.orderNumber(),
                    "Order " + event.orderNumber() + " is ready for pickup at " + restName + ".",
                    "DELIVERY_ASSIGNMENT",
                    assignment.getId(),
                    "pickup-ready:" + event.orderId() + ":" + assignment.getDeliveryPartnerUserId()
            );
        } catch (RuntimeException ex) {
            log.warn("Failed notifying assigned partner of pickup readiness for orderId={} ({})",
                    event.orderId(), ex.getClass().getSimpleName());
        }
    }

    private void notifyActiveAdmins(
            NotificationType type,
            String title,
            String message,
            String entityType,
            String entityId,
            String dedupPrefix
    ) {
        try {
            List<User> admins = userRepository.findByRoleAndActiveTrue(Role.ADMIN);
            if (admins == null || admins.isEmpty()) {
                return;
            }
            for (User admin : admins) {
                if (admin == null || admin.getId() == null) {
                    continue;
                }
                safeSend(
                        admin.getId(),
                        Role.ADMIN,
                        type,
                        title,
                        message,
                        entityType,
                        entityId,
                        dedupPrefix + ":" + admin.getId()
                );
            }
        } catch (RuntimeException ex) {
            log.warn("Failed dispatching admin alert type={} entityId={} ({})",
                    type, entityId, ex.getClass().getSimpleName());
        }
    }

    private void safeSend(
            String recipientUserId,
            Role recipientRole,
            NotificationType type,
            String title,
            String message,
            String relatedEntityType,
            String relatedEntityId,
            String dedupKey
    ) {
        if (recipientUserId == null || recipientUserId.isBlank()) {
            return;
        }
        try {
            notificationService.createNotificationIdempotent(
                    recipientUserId,
                    recipientRole,
                    type,
                    title,
                    message,
                    relatedEntityType,
                    relatedEntityId,
                    dedupKey
            );
        } catch (RuntimeException ex) {
            log.warn("Failed creating notification type={} recipientUserId={} ({})",
                    type, recipientUserId, ex.getClass().getSimpleName());
        }
    }

    private String resolveRestaurantOwnerId(String restaurantId) {
        if (restaurantId == null || restaurantId.isBlank()) {
            return null;
        }
        try {
            return restaurantRepository.findById(restaurantId.trim())
                    .map(Restaurant::getOwnerId)
                    .orElse(null);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private String resolveRestaurantOwnerByOrderId(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            return null;
        }
        try {
            return orderRepository.findById(orderId.trim())
                    .map(Order::getRestaurantId)
                    .map(this::resolveRestaurantOwnerId)
                    .orElse(null);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private String resolvePartnerUserId(String deliveryPartnerId) {
        if (deliveryPartnerId == null || deliveryPartnerId.isBlank()) {
            return null;
        }
        try {
            return deliveryPartnerRepository.findById(deliveryPartnerId.trim())
                    .map(DeliveryPartner::getUserId)
                    .orElse(null);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static long occurredEpoch(Instant timestamp) {
        return timestamp != null ? timestamp.toEpochMilli() : Instant.now().toEpochMilli();
    }

    private static String formatMoney(String currency, BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        String curr = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "INR";
        return curr + " " + amount.toPlainString();
    }

    private static String safeText(String candidate, String fallback) {
        return (candidate != null && !candidate.isBlank()) ? candidate.trim() : fallback;
    }
}
