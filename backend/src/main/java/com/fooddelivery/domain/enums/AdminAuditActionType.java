package com.fooddelivery.domain.enums;

/**
 * Audited administrative actions recorded for platform governance and security compliance.
 */
public enum AdminAuditActionType {
    USER_STATUS_UPDATED,
    RESTAURANT_STATUS_UPDATED,
    RESTAURANT_SUSPENDED,
    RESTAURANT_REINSTATED,
    ORDER_STATUS_OVERRIDDEN,
    DELIVERY_PARTNER_STATUS_UPDATED,
    DELIVERY_PARTNER_ASSIGNED,
    DELIVERY_PARTNER_REASSIGNED,
    PAYMENT_REFUND_INITIATED
}
