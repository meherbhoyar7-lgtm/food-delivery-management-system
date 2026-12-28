package com.fooddelivery.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for optional email notifications.
 * Disabled by default so core in-app notifications operate without external mail infrastructure.
 */
@Component
@ConfigurationProperties(prefix = "app.notifications.email")
public class NotificationEmailProperties {

    private boolean enabled = false;
    private String provider = "disabled";
    private String fromAddress = "no-reply@craveroute.local";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider != null ? provider.trim() : "disabled";
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public void setFromAddress(String fromAddress) {
        this.fromAddress = fromAddress;
    }
}
