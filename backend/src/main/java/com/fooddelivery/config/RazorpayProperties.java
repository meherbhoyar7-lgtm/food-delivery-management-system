package com.fooddelivery.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties for Razorpay integration.
 * Supports non-payment startup without live/test gateway credentials when payments are disabled
 * or unconfigured, while validating keys strictly whenever Razorpay payments are enabled.
 */
@Component
@ConfigurationProperties(prefix = "app.razorpay")
public class RazorpayProperties {

    private static final String LIVE_KEY_PREFIX = "rzp_live_";
    private static final String TEST_KEY_PREFIX = "rzp_test_";

    private Boolean enabled;
    private String keyId = "";
    private String keySecret = "";
    private String webhookSecret = "";
    private boolean testModeOnly = true;
    private int maxRetryAttempts = 3;
    private long retryDelayMs = 250L;

    @PostConstruct
    public void validateIfExplicitlyEnabled() {
        if (Boolean.TRUE.equals(enabled)) {
            assertReadyForGatewayCalls();
        } else if (testModeOnly && keyId != null && keyId.trim().startsWith(LIVE_KEY_PREFIX)) {
            throw new IllegalStateException(
                    "Razorpay live keys (rzp_live_) are blocked when test-mode-only is enabled."
            );
        }
    }

    public boolean isEffectiveEnabled() {
        if (Boolean.FALSE.equals(enabled)) {
            return false;
        }
        return hasNonBlank(keyId) && hasNonBlank(keySecret);
    }

    public boolean isWebhookVerificationReady() {
        return !Boolean.FALSE.equals(enabled) && hasNonBlank(webhookSecret);
    }

    public void assertReadyForGatewayCalls() {
        if (Boolean.FALSE.equals(enabled)) {
            throw new IllegalStateException("Razorpay payments are disabled in application configuration.");
        }
        if (!hasNonBlank(keyId) || !hasNonBlank(keySecret)) {
            throw new IllegalStateException(
                    "Razorpay gateway credentials (RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET) are not configured."
            );
        }
        String trimmedKeyId = keyId.trim();
        if (testModeOnly) {
            if (trimmedKeyId.startsWith(LIVE_KEY_PREFIX)) {
                throw new IllegalStateException(
                        "Razorpay TEST MODE is enforced; live key IDs are not permitted."
                );
            }
            if (!trimmedKeyId.startsWith(TEST_KEY_PREFIX)) {
                throw new IllegalStateException(
                        "Razorpay TEST MODE requires a valid test key ID prefixed with rzp_test_."
                );
            }
        }
    }

    public void assertWebhookReady() {
        if (Boolean.FALSE.equals(enabled)) {
            throw new IllegalStateException("Razorpay webhooks are disabled in application configuration.");
        }
        if (!hasNonBlank(webhookSecret)) {
            throw new IllegalStateException(
                    "Razorpay webhook secret (RAZORPAY_WEBHOOK_SECRET) is not configured."
            );
        }
    }

    private static boolean hasNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public String getKeyId() {
        return keyId;
    }

    public void setKeyId(String keyId) {
        this.keyId = keyId != null ? keyId.trim() : "";
    }

    public String getKeySecret() {
        return keySecret;
    }

    public void setKeySecret(String keySecret) {
        this.keySecret = keySecret != null ? keySecret.trim() : "";
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }

    public void setWebhookSecret(String webhookSecret) {
        this.webhookSecret = webhookSecret != null ? webhookSecret.trim() : "";
    }

    public boolean isTestModeOnly() {
        return testModeOnly;
    }

    public void setTestModeOnly(boolean testModeOnly) {
        this.testModeOnly = testModeOnly;
    }

    public int getMaxRetryAttempts() {
        return maxRetryAttempts;
    }

    public void setMaxRetryAttempts(int maxRetryAttempts) {
        this.maxRetryAttempts = Math.max(1, maxRetryAttempts);
    }

    public long getRetryDelayMs() {
        return retryDelayMs;
    }

    public void setRetryDelayMs(long retryDelayMs) {
        this.retryDelayMs = Math.max(0L, retryDelayMs);
    }
}
