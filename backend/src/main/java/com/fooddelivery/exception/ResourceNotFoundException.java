package com.fooddelivery.exception;

/**
 * Raised when a requested resource cannot be located.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
