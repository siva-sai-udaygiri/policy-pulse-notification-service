package com.policypulse.notification.api;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationChannel;
import com.policypulse.notification.domain.NotificationStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

public record NotificationView(Long id, UUID sourceEventId, Long customerId, String notificationType,
        NotificationChannel channel, String destination, NotificationStatus status, int retryCount,
        String providerMessageId, String failureReason, OffsetDateTime createdAt, OffsetDateTime updatedAt,
        OffsetDateTime sentAt, OffsetDateTime nextAttemptAt) {
    public static NotificationView from(Notification n) {
        return new NotificationView(n.getId(), n.getSourceEventId(), n.getCustomerId(), n.getNotificationType(),
                n.getChannel(), mask(n.getDestination()), n.getStatus(), n.getRetryCount(), n.getProviderMessageId(),
                n.getFailureReason(), n.getCreatedAt(), n.getUpdatedAt(), n.getSentAt(), n.getNextAttemptAt());
    }
    private static String mask(String destination) {
        if (destination == null || destination.isBlank()) return "***";
        int at = destination.indexOf('@');
        if (at > 0) return destination.substring(0, 1) + "***" + destination.substring(at);
        return "***" + destination.substring(Math.max(0, destination.length() - 4));
    }
}
