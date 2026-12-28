package com.fooddelivery.exception;

/**
 * Raised when communication with the external Razorpay payment gateway fails or gateway
 * configuration is unavailable.
 */
public class PaymentGatewayException extends RuntimeException {

    private final boolean serviceUnavailable;

    public PaymentGatewayException(String message) {
        this(message, false);
    }

    public PaymentGatewayException(String message, boolean serviceUnavailable) {
        super(message);
        this.serviceUnavailable = serviceUnavailable;
    }

    public boolean isServiceUnavailable() {
        return serviceUnavailable;
    }
}
