package com.policypulse.notification.service;

import com.policypulse.notification.domain.NotificationChannel;
import java.util.UUID;

public record SendNotificationCommand(UUID sourceEventId, Long customerId, String notificationType,
        NotificationChannel channel, String destination, String subject, String message) {
    public SendNotificationCommand {
        if (sourceEventId == null || customerId == null || customerId <= 0 || channel == null) {
            throw new IllegalArgumentException("A source event, positive customer ID, and channel are required");
        }
        requireText(notificationType, 50, "notificationType");
        requireText(destination, 255, "destination");
        requireText(message, 10000, "message");
        if (subject != null && (subject.length() > 255 || subject.contains("\r") || subject.contains("\n"))) {
            throw new IllegalArgumentException("Invalid subject");
        }
        if (destination.contains("\r") || destination.contains("\n")) {
            throw new IllegalArgumentException("Invalid destination");
        }
    }

    private static void requireText(String value, int max, String name) {
        if (value == null || value.isBlank() || value.length() > max) {
            throw new IllegalArgumentException(name + " is required and must be at most " + max + " characters");
        }
    }
}
