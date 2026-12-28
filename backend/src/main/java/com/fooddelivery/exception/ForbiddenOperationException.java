package com.fooddelivery.exception;

/**
 * Raised when an authenticated user attempts an action on a resource they do not own.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
