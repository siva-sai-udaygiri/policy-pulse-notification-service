package com.policypulse.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "notification.delivery.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationDeliveryScheduler {
    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryScheduler.class);
    private final NotificationDeliveryService service;
    private final int batchSize;
    public NotificationDeliveryScheduler(NotificationDeliveryService service,
            @Value("${notification.delivery.batch-size:25}") int batchSize) {
        this.service = service;
        if (batchSize < 1 || batchSize > 1000) throw new IllegalArgumentException("Invalid delivery batch size");
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${notification.delivery.poll-interval:1000}")
    public void deliver() {
        try {
            for (int i = 0; i < batchSize && service.deliverNext(); i++) { /* transaction per call */ }
        } catch (RuntimeException e) {
            // A database failure rolls back the claim; the next poll safely reclaims the row.
            log.error("Notification delivery transaction failed; work remains queued ({})", e.getClass().getSimpleName());
        }
    }
}
