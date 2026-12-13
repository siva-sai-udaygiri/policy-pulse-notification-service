package com.policypulse.notification.service;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationStatus;
import com.policypulse.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

@Service
public class NotificationCommandService {
    private final NotificationRepository repository;
    public NotificationCommandService(NotificationRepository repository) { this.repository = repository; }

    @Transactional
    public void queueBatch(List<SendNotificationCommand> commands) {
        // One transaction prevents partial recipient fan-out. ON CONFLICT is race safe.
        for (SendNotificationCommand command : commands) insert(command);
    }

    @Transactional
    public Notification queue(SendNotificationCommand command) {
        insert(command);
        Notification existing = repository.findBySourceEventIdAndCustomerIdAndChannel(
                command.sourceEventId(), command.customerId(), command.channel()).orElseThrow();
        if (!Objects.equals(existing.getNotificationType(), command.notificationType())
                || !Objects.equals(existing.getDestination(), command.destination())
                || !Objects.equals(existing.getSubject(), command.subject())
                || !Objects.equals(existing.getMessage(), command.message())) {
            throw new NotificationConflictException("Idempotency key was already used with different content");
        }
        return existing;
    }

    @Transactional
    public Notification retry(Long id) {
        Notification notification = repository.lockById(id).orElseThrow(NotificationNotFoundException::new);
        if (notification.getStatus() != NotificationStatus.FAILED || notification.getNextAttemptAt() != null) {
            throw new NotificationConflictException("Only terminal failed notifications can be manually retried");
        }
        notification.setStatus(NotificationStatus.PENDING);
        notification.setRetryCount(0);
        notification.setNextAttemptAt(repository.databaseTime().atOffset(ZoneOffset.UTC));
        notification.setFailureReason(null);
        return notification;
    }

    private void insert(SendNotificationCommand command) {
        repository.insertIfAbsent(command.sourceEventId(), command.customerId(), command.notificationType(),
                command.channel().name(), command.destination(), command.subject(), command.message());
    }
}
