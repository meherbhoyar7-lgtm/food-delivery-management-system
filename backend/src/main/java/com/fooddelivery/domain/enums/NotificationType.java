package com.fooddelivery.domain.enums;

/**
 * Strongly typed in-app notification categories across Customer, Restaurant, Delivery Partner, and Admin portals.
 */
public enum NotificationType {
    // Customer order, delivery & payment notifications
    ORDER_PLACED,
    ORDER_ACCEPTED,
    ORDER_REJECTED,
    ORDER_PREPARING,
    ORDER_READY_FOR_PICKUP,
    DELIVERY_PARTNER_ASSIGNED,
    ORDER_PICKED_UP,
    ORDER_DELIVERED,
    ORDER_CANCELLED,
    PAYMENT_SUCCESSFUL,
    PAYMENT_FAILED,
    REFUND_INITIATED,
    REFUND_PROCESSED,
    REFUND_FAILED,

    // Restaurant owner notifications
    NEW_ORDER_RECEIVED,
    ORDER_CANCELLED_BY_CUSTOMER,
    ORDER_PAYMENT_RECEIVED,
    ORDER_PAYMENT_FAILED,
    ORDER_REFUND_UPDATED,

    // Delivery partner notifications
    DELIVERY_ASSIGNMENT_OFFERED,
    DELIVERY_ASSIGNMENT_ACCEPTED,
    DELIVERY_ASSIGNMENT_REJECTED,
    DELIVERY_PICKUP_READY,
    DELIVERY_CANCELLED,
    DELIVERY_REASSIGNED,

    // Administrative operational alerts
    ADMIN_ORDER_CANCELLED_OR_REJECTED,
    ADMIN_DELIVERY_NO_PARTNER,
    ADMIN_DELIVERY_REJECTED,
    ADMIN_PAYMENT_FAILED,
    ADMIN_REFUND_FAILED,
    ADMIN_OPERATIONAL_ALERT
}
