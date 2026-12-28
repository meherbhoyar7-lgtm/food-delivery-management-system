package com.fooddelivery.service;

import com.fooddelivery.domain.model.Notification;

/**
 * Optional secondary notification channel (email) decoupled from persistent in-app notifications.
 * Must be disabled by default and never throw or log sensitive personal data.
 */
public interface EmailNotificationService {

    boolean isEnabled();

    boolean dispatchIfEnabled(Notification notification);
}
