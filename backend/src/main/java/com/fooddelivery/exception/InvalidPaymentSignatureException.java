package com.fooddelivery.exception;

/**
 * Raised when a Razorpay payment callback or webhook HMAC-SHA256 signature verification fails.
 */
public class InvalidPaymentSignatureException extends RuntimeException {

    public InvalidPaymentSignatureException(String message) {
        super(message);
    }
}
