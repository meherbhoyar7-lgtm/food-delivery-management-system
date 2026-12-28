package com.fooddelivery.service.impl;

import com.fooddelivery.service.DeliveryAssignmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Optional periodic retry worker attempting automatic dispatch for {@code PENDING_ASSIGNMENT} orders.
 * Disabled by default ({@code app.delivery.scheduler-enabled=false}).
 */
@Component
@ConditionalOnProperty(name = "app.delivery.scheduler-enabled", havingValue = "true")
public class DeliveryRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(DeliveryRetryScheduler.class);

    private final DeliveryAssignmentService deliveryAssignmentService;

    public DeliveryRetryScheduler(DeliveryAssignmentService deliveryAssignmentService) {
        this.deliveryAssignmentService = deliveryAssignmentService;
    }

    @Scheduled(fixedDelayString = "${app.delivery.retry-delay-ms:60000}")
    public void retryUnassignedReadyOrders() {
        int assigned = deliveryAssignmentService.retryPendingAssignments();
        if (assigned > 0) {
            log.info("Scheduled delivery retry assigned {} pending order(s)", assigned);
        }
    }
}
