package com.fooddelivery.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties governing delivery assignment policy and optional prepayment enforcement.
 */
@Component
@ConfigurationProperties(prefix = "app.delivery")
public class DeliveryProperties {

    private boolean requirePrepayment = false;
    private boolean autoAssignOnReady = true;
    private boolean schedulerEnabled = false;
    private long retryDelayMs = 60000L;

    public boolean isRequirePrepayment() {
        return requirePrepayment;
    }

    public void setRequirePrepayment(boolean requirePrepayment) {
        this.requirePrepayment = requirePrepayment;
    }

    public boolean isAutoAssignOnReady() {
        return autoAssignOnReady;
    }

    public void setAutoAssignOnReady(boolean autoAssignOnReady) {
        this.autoAssignOnReady = autoAssignOnReady;
    }

    public boolean isSchedulerEnabled() {
        return schedulerEnabled;
    }

    public void setSchedulerEnabled(boolean schedulerEnabled) {
        this.schedulerEnabled = schedulerEnabled;
    }

    public long getRetryDelayMs() {
        return retryDelayMs;
    }

    public void setRetryDelayMs(long retryDelayMs) {
        this.retryDelayMs = Math.max(5000L, retryDelayMs);
    }
}
