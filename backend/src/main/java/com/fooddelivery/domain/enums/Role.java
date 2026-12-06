package com.fooddelivery.domain.enums;

/**
 * Supported user roles across the Food Delivery Order Management System.
 */
public enum Role {
    CUSTOMER,
    RESTAURANT,
    DELIVERY_PARTNER,
    ADMIN;

    /**
     * Returns the Spring Security granted-authority string for this role.
     *
     * @return authority formatted as {@code ROLE_<NAME>}
     */
    public String authority() {
        return "ROLE_" + name();
    }
}
