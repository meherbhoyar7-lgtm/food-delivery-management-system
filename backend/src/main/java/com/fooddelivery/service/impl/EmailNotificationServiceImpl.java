package com.fooddelivery.service.impl;

import com.fooddelivery.config.NotificationEmailProperties;
import com.fooddelivery.domain.model.Notification;
import com.fooddelivery.service.EmailNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Safe default email dispatcher: remains disabled unless explicitly enabled via configuration,
 * and never transmits real emails or logs recipient PII during tests or default local runs.
 */
@Service
public class EmailNotificationServiceImpl implements EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);

    private final NotificationEmailProperties emailProperties;

    public EmailNotificationServiceImpl(NotificationEmailProperties emailProperties) {
        this.emailProperties = emailProperties;
    }

    @Override
    public boolean isEnabled() {
        return emailProperties.isEnabled();
    }

    @Override
    public boolean dispatchIfEnabled(Notification notification) {
        if (notification == null || !emailProperties.isEnabled()) {
            return false;
        }
        String provider = emailProperties.getProvider();
        if ("disabled".equalsIgnoreCase(provider)) {
            return false;
        }
        if ("log".equalsIgnoreCase(provider) || "noop-dev".equalsIgnoreCase(provider)) {
            // Development preview provider: logs non-sensitive metadata only (no email address, secrets, or payload text).
            log.info("Dev email notification dispatch type={} recipientUserId={} relatedEntityType={} relatedEntityId={}",
                    notification.getType(),
                    notification.getRecipientUserId(),
                    notification.getRelatedEntityType(),
                    notification.getRelatedEntityId());
            return true;
        }
        log.warn("Optional email notification provider '{}' requires external gateway wiring; skipping email dispatch.",
                provider);
        return false;
    }
}
