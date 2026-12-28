package com.fooddelivery.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configurable thresholds for custom in-memory rate limiting across API risk tiers.
 */
@Component
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private boolean trustProxyHeaders = false;
    private long windowSeconds = 60L;
    private int authMaxRequests = 30;
    private int checkoutPaymentMaxRequests = 40;
    private int webhookMaxRequests = 240;
    private int generalMaxRequests = 300;
    private int maxTrackedBuckets = 10000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isTrustProxyHeaders() {
        return trustProxyHeaders;
    }

    public void setTrustProxyHeaders(boolean trustProxyHeaders) {
        this.trustProxyHeaders = trustProxyHeaders;
    }

    public long getWindowSeconds() {
        return windowSeconds;
    }

    public void setWindowSeconds(long windowSeconds) {
        this.windowSeconds = windowSeconds;
    }

    public int getAuthMaxRequests() {
        return authMaxRequests;
    }

    public void setAuthMaxRequests(int authMaxRequests) {
        this.authMaxRequests = authMaxRequests;
    }

    public int getCheckoutPaymentMaxRequests() {
        return checkoutPaymentMaxRequests;
    }

    public void setCheckoutPaymentMaxRequests(int checkoutPaymentMaxRequests) {
        this.checkoutPaymentMaxRequests = checkoutPaymentMaxRequests;
    }

    public int getWebhookMaxRequests() {
        return webhookMaxRequests;
    }

    public void setWebhookMaxRequests(int webhookMaxRequests) {
        this.webhookMaxRequests = webhookMaxRequests;
    }

    public int getGeneralMaxRequests() {
        return generalMaxRequests;
    }

    public void setGeneralMaxRequests(int generalMaxRequests) {
        this.generalMaxRequests = generalMaxRequests;
    }

    public int getMaxTrackedBuckets() {
        return maxTrackedBuckets;
    }

    public void setMaxTrackedBuckets(int maxTrackedBuckets) {
        this.maxTrackedBuckets = maxTrackedBuckets;
    }
}
