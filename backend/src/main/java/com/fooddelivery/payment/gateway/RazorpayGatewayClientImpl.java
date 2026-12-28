package com.fooddelivery.payment.gateway;

import com.fooddelivery.config.RazorpayProperties;
import com.fooddelivery.exception.PaymentGatewayException;
import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Refund;
import com.razorpay.Utils;
import java.util.Locale;
import java.util.function.Supplier;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Production implementation delegating exclusively to the official {@code com.razorpay:razorpay-java} SDK.
 * Supports transient retries on gateway order creation and payment lookups while shielding domain services
 * from SDK exceptions and credential handling.
 */
@Component
public class RazorpayGatewayClientImpl implements RazorpayGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(RazorpayGatewayClientImpl.class);

    private final RazorpayProperties properties;
    private final Object clientLock = new Object();
    private volatile RazorpayClient cachedClient;
    private volatile String cachedClientKeyFingerprint;

    public RazorpayGatewayClientImpl(RazorpayProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean isAvailable() {
        return properties.isEffectiveEnabled();
    }

    @Override
    public String getPublicKeyId() {
        try {
            properties.assertReadyForGatewayCalls();
            return properties.getKeyId();
        } catch (IllegalStateException ex) {
            throw new PaymentGatewayException(ex.getMessage(), true);
        }
    }

    @Override
    public GatewayOrderResult createOrder(long amountPaise, String currency, String receipt, String internalOrderId) {
        RazorpayClient client = requireClient();
        JSONObject payload = new JSONObject();
        payload.put("amount", amountPaise);
        payload.put("currency", currency);
        payload.put("receipt", receipt);
        JSONObject notes = new JSONObject();
        notes.put("orderId", internalOrderId);
        notes.put("platform", "CraveRoute");
        payload.put("notes", notes);

        Order created = executeWithRetry("orders.create", () -> {
            try {
                return client.orders.create(payload);
            } catch (RazorpayException ex) {
                throw new GatewayInvocationFailure(ex);
            }
        });

        String razorpayOrderId = created.get("id");
        Number amountNum = created.get("amount");
        long returnedAmount = amountNum != null ? amountNum.longValue() : amountPaise;
        String returnedCurrency = optString(created.toJson(), "currency", currency);
        String status = optString(created.toJson(), "status", "created");
        String returnedReceipt = optString(created.toJson(), "receipt", receipt);
        return new GatewayOrderResult(razorpayOrderId, returnedAmount, returnedCurrency, status, returnedReceipt);
    }

    @Override
    public GatewayPaymentDetails fetchPayment(String razorpayPaymentId) {
        RazorpayClient client = requireClient();
        Payment payment = executeWithRetry("payments.fetch", () -> {
            try {
                return client.payments.fetch(razorpayPaymentId);
            } catch (RazorpayException ex) {
                throw new GatewayInvocationFailure(ex);
            }
        });

        JSONObject json = payment.toJson();
        long amount = json.optLong("amount", 0L);
        String currency = optString(json, "currency", "");
        String orderId = optString(json, "order_id", null);
        String status = optString(json, "status", "");
        String method = optString(json, "method", null);
        boolean captured = json.optBoolean("captured", "captured".equalsIgnoreCase(status));
        String acquirerRef = extractAcquirerReference(json);
        String errorCode = optString(json, "error_code", null);
        String errorDescription = optString(json, "error_description", null);

        return new GatewayPaymentDetails(
                razorpayPaymentId,
                orderId,
                amount,
                currency,
                status,
                method,
                captured,
                acquirerRef,
                errorCode,
                errorDescription
        );
    }

    @Override
    public GatewayRefundResult createRefund(
            String razorpayPaymentId,
            long amountPaise,
            String reason,
            String refundReference
    ) {
        RazorpayClient client = requireClient();
        JSONObject payload = new JSONObject();
        payload.put("amount", amountPaise);
        payload.put("receipt", refundReference);
        JSONObject notes = new JSONObject();
        notes.put("reason", reason);
        notes.put("refundReference", refundReference);
        payload.put("notes", notes);

        // Refund creation is NOT auto-retried blindly at transport layer so duplicate refunds cannot occur;
        // safe retries require caller re-submission using idempotency key checks.
        try {
            Refund refund = client.payments.refund(razorpayPaymentId, payload);
            JSONObject json = refund.toJson();
            String refundId = json.getString("id");
            String paymentId = optString(json, "payment_id", razorpayPaymentId);
            long returnedPaise = json.optLong("amount", amountPaise);
            String currency = optString(json, "currency", "INR");
            String status = optString(json, "status", "pending");
            String acquirerRef = extractAcquirerReference(json);
            return new GatewayRefundResult(refundId, paymentId, returnedPaise, currency, status, acquirerRef, null);
        } catch (RazorpayException ex) {
            log.warn("Razorpay refund invocation failed for paymentRef={}: {}",
                    razorpayPaymentId, sanitizeErrorMessage(ex.getMessage()));
            throw new PaymentGatewayException("Unable to initiate refund with Razorpay gateway.", false);
        }
    }

    @Override
    public boolean verifyPaymentSignature(String razorpayOrderId, String razorpayPaymentId, String signature) {
        assertGatewaySecretsReady();
        if (isBlank(razorpayOrderId) || isBlank(razorpayPaymentId) || isBlank(signature)) {
            return false;
        }
        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", razorpayOrderId.trim());
            options.put("razorpay_payment_id", razorpayPaymentId.trim());
            options.put("razorpay_signature", signature.trim());
            return Utils.verifyPaymentSignature(options, properties.getKeySecret());
        } catch (RazorpayException ex) {
            log.warn("Payment signature verification rejected by SDK verification routine");
            return false;
        }
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signature) {
        try {
            properties.assertWebhookReady();
        } catch (IllegalStateException ex) {
            throw new PaymentGatewayException(ex.getMessage(), true);
        }
        if (rawPayload == null || rawPayload.isEmpty() || isBlank(signature)) {
            return false;
        }
        try {
            return Utils.verifyWebhookSignature(rawPayload, signature.trim(), properties.getWebhookSecret());
        } catch (RazorpayException ex) {
            log.warn("Webhook signature verification failed");
            return false;
        }
    }

    private RazorpayClient requireClient() {
        assertGatewaySecretsReady();
        String fingerprint = properties.getKeyId() + ":" + Integer.toHexString(properties.getKeySecret().hashCode());
        if (cachedClient != null && fingerprint.equals(cachedClientKeyFingerprint)) {
            return cachedClient;
        }
        synchronized (clientLock) {
            if (cachedClient != null && fingerprint.equals(cachedClientKeyFingerprint)) {
                return cachedClient;
            }
            try {
                cachedClient = createSdkClient();
                cachedClientKeyFingerprint = fingerprint;
                return cachedClient;
            } catch (RazorpayException ex) {
                throw new PaymentGatewayException("Failed to initialize Razorpay gateway client.", true);
            }
        }
    }

    protected RazorpayClient createSdkClient() throws RazorpayException {
        return new RazorpayClient(properties.getKeyId(), properties.getKeySecret());
    }

    private void assertGatewaySecretsReady() {
        try {
            properties.assertReadyForGatewayCalls();
        } catch (IllegalStateException ex) {
            throw new PaymentGatewayException(ex.getMessage(), true);
        }
    }

    private <T> T executeWithRetry(String operation, Supplier<T> action) {
        int maxAttempts = Math.max(1, properties.getMaxRetryAttempts());
        long delayMs = Math.max(0L, properties.getRetryDelayMs());
        GatewayInvocationFailure lastFailure = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return action.get();
            } catch (GatewayInvocationFailure failure) {
                lastFailure = failure;
                boolean transientError = isTransientGatewayFailure(failure.razorpayException);
                if (!transientError || attempt >= maxAttempts) {
                    break;
                }
                log.warn("Transient Razorpay failure on {} (attempt {}/{}): {}",
                        operation, attempt, maxAttempts, sanitizeErrorMessage(failure.razorpayException.getMessage()));
                if (delayMs > 0L) {
                    sleepBackoff(delayMs * attempt);
                }
            }
        }

        String sanitized = lastFailure != null
                ? sanitizeErrorMessage(lastFailure.razorpayException.getMessage())
                : "Gateway communication failed.";
        log.warn("Razorpay operation {} failed permanently: {}", operation, sanitized);
        throw new PaymentGatewayException("Payment gateway request failed: " + sanitized, false);
    }

    private static boolean isTransientGatewayFailure(RazorpayException ex) {
        if (ex == null || ex.getMessage() == null) {
            return true;
        }
        String msg = ex.getMessage().toLowerCase(Locale.ROOT);
        if (msg.contains("bad_request_error")
                || msg.contains("authentication")
                || msg.contains("unauthorized")
                || msg.contains("invalid")) {
            return false;
        }
        return msg.contains("timeout")
                || msg.contains("timed out")
                || msg.contains("connect")
                || msg.contains("500")
                || msg.contains("502")
                || msg.contains("503")
                || msg.contains("504")
                || msg.contains("429")
                || msg.contains("gateway_error")
                || msg.contains("server_error");
    }

    private static void sleepBackoff(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static String extractAcquirerReference(JSONObject entityJson) {
        JSONObject acquirer = entityJson.optJSONObject("acquirer_data");
        if (acquirer == null) {
            return null;
        }
        for (String key : new String[]{"rrn", "arn", "bank_transaction_id", "upi_transaction_id"}) {
            String value = optString(acquirer, key, null);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String optString(JSONObject json, String key, String defaultVal) {
        if (json == null || !json.has(key) || json.isNull(key)) {
            return defaultVal;
        }
        String raw = String.valueOf(json.opt(key)).trim();
        return raw.isEmpty() || "null".equalsIgnoreCase(raw) ? defaultVal : raw;
    }

    private static String sanitizeErrorMessage(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Upstream payment provider error";
        }
        String compact = raw.replaceAll("[\\r\\n]+", " ").trim();
        return compact.length() > 180 ? compact.substring(0, 180) : compact;
    }

    private static boolean isBlank(String val) {
        return val == null || val.isBlank();
    }

    private static final class GatewayInvocationFailure extends RuntimeException {
        private final RazorpayException razorpayException;

        private GatewayInvocationFailure(RazorpayException razorpayException) {
            this.razorpayException = razorpayException;
        }
    }
}
