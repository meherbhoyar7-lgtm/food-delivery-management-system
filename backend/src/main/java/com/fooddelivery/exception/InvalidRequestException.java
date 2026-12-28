package com.fooddelivery.exception;

/**
 * Raised for invalid request identifiers, filter ranges, or parent-child relationship errors.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
