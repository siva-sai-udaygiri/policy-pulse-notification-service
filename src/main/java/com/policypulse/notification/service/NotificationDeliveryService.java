package com.policypulse.notification.service;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationChannel;
import com.policypulse.notification.domain.NotificationStatus;
import com.policypulse.notification.repository.NotificationRepository;
import com.policypulse.notification.sender.NotificationDeliveryException;
import com.policypulse.notification.sender.NotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationDeliveryService {
    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);
    private final NotificationRepository repository;
    private final Map<NotificationChannel, NotificationSender> senders = new EnumMap<>(NotificationChannel.class);
    private final int maxAttempts;
    private final Duration initialBackoff;
    private final Duration maxBackoff;

    public NotificationDeliveryService(NotificationRepository repository, List<NotificationSender> senders,
            @Value("${notification.delivery.max-attempts:5}") int maxAttempts,
            @Value("${notification.delivery.initial-backoff:10s}") Duration initialBackoff,
            @Value("${notification.delivery.max-backoff:15m}") Duration maxBackoff) {
        this.repository = repository;
        this.maxAttempts = maxAttempts;
        this.initialBackoff = initialBackoff;
        this.maxBackoff = maxBackoff;
        if (maxAttempts < 1 || maxAttempts > 20 || initialBackoff.isNegative() || initialBackoff.isZero()
                || maxBackoff.compareTo(initialBackoff) < 0) {
            throw new IllegalArgumentException("Invalid notification retry configuration");
        }
        for (NotificationSender sender : senders) {
            if (this.senders.put(sender.channel(), sender) != null) {
                throw new IllegalArgumentException("Duplicate notification sender");
            }
        }
    }

    /** One row lock and one bounded provider call per transaction, safe across worker replicas. */
    @Transactional
    public boolean deliverNext() {
        Notification notification = repository.lockNextDue().orElse(null);
        if (notification == null) return false;
        try {
            NotificationSender sender = senders.get(notification.getChannel());
            if (sender == null) throw new NotificationDeliveryException("No sender for channel", false);
            String receipt = sender.send(notification);
            notification.setProviderMessageId(receipt);
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(repository.databaseTime().atOffset(ZoneOffset.UTC));
            notification.setFailureReason(null);
            notification.setNextAttemptAt(null);
            log.info("Notification sent id={} eventId={} channel={}",
                    notification.getId(), notification.getSourceEventId(), notification.getChannel());
        } catch (Exception e) {
            int failures = notification.getRetryCount() + 1;
            boolean retryable = !(e instanceof NotificationDeliveryException delivery) || delivery.isRetryable();
            notification.setStatus(NotificationStatus.FAILED);
            notification.setRetryCount(failures);
            String reason = e instanceof NotificationDeliveryException ? e.getMessage() : "Unexpected provider failure";
            notification.setFailureReason(reason.substring(0, Math.min(500, reason.length())));
            long backoff = Math.min(maxBackoff.toMillis(), initialBackoff.toMillis() * (1L << Math.min(19, failures - 1)));
            notification.setNextAttemptAt(retryable && failures < maxAttempts
                    ? repository.databaseTime().plus(Duration.ofMillis(backoff)).atOffset(ZoneOffset.UTC) : null);
            log.warn("Notification failed id={} eventId={} attempt={} willRetry={}",
                    notification.getId(), notification.getSourceEventId(), failures,
                    notification.getNextAttemptAt() != null);
        }
        return true;
    }
}
