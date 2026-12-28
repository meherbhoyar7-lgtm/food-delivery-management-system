package com.fooddelivery.exception;

/**
 * Exception raised for HTTP 409 Conflict states such as adding items from a second restaurant
 * into an active cart, invalid order status transitions, duplicate checkout keys, or unavailable
 * stock/restaurant states.
 */
public class ResourceConflictException extends RuntimeException {

    public ResourceConflictException(String message) {
        super(message);
    }
}
