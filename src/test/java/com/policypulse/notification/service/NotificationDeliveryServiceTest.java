package com.policypulse.notification.service;

import com.policypulse.notification.domain.*;
import com.policypulse.notification.repository.NotificationRepository;
import com.policypulse.notification.sender.*;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationDeliveryServiceTest {
    NotificationRepository repository = mock(NotificationRepository.class);
    NotificationSender sender = mock(NotificationSender.class);

    Notification notification(int failures) {
        Notification notification = new Notification();
        notification.setSourceEventId(UUID.randomUUID());
        notification.setChannel(NotificationChannel.EMAIL);
        notification.setStatus(NotificationStatus.PENDING);
        notification.setRetryCount(failures);
        when(repository.lockNextDue()).thenReturn(Optional.of(notification));
        when(repository.databaseTime()).thenAnswer(invocation -> java.time.Instant.now());
        when(sender.channel()).thenReturn(NotificationChannel.EMAIL);
        return notification;
    }
    NotificationDeliveryService service() {
        return new NotificationDeliveryService(repository, List.of(sender), 3, Duration.ofSeconds(1), Duration.ofSeconds(10));
    }

    @Test void successRecordsReceiptAndTimestamp() {
        Notification notification = notification(0);
        when(sender.send(notification)).thenReturn("provider-123");
        assertTrue(service().deliverNext());
        assertEquals(NotificationStatus.SENT, notification.getStatus());
        assertEquals("provider-123", notification.getProviderMessageId());
        assertNotNull(notification.getSentAt());
        assertNull(notification.getNextAttemptAt());
    }

    @Test void transientFailureSchedulesBackoffThenStopsAtLimit() {
        Notification notification = notification(0);
        when(sender.send(notification)).thenThrow(new NotificationDeliveryException("timeout", true));
        service().deliverNext();
        assertEquals(NotificationStatus.FAILED, notification.getStatus());
        assertEquals(1, notification.getRetryCount());
        assertTrue(notification.getNextAttemptAt().isAfter(OffsetDateTime.now()));
        notification.setRetryCount(2);
        service().deliverNext();
        assertEquals(3, notification.getRetryCount());
        assertNull(notification.getNextAttemptAt());
    }

    @Test void permanentFailuresDoNotRetry() {
        Notification notification = notification(0);
        when(sender.send(notification)).thenThrow(new NotificationDeliveryException("rejected", false));
        service().deliverNext();
        assertEquals(1, notification.getRetryCount());
        assertNull(notification.getNextAttemptAt());
    }

    @Test void retryScheduleUsesTheDatabaseClockEvenWhenHostClockDiffers() {
        Notification notification = notification(0);
        OffsetDateTime databaseNow = OffsetDateTime.parse("2025-01-01T00:00:00Z");
        when(repository.databaseTime()).thenReturn(databaseNow.toInstant());
        when(sender.send(notification)).thenThrow(new NotificationDeliveryException("timeout", true));
        service().deliverNext();
        assertEquals(databaseNow.plusSeconds(1), notification.getNextAttemptAt());
    }

    @Test void unexpectedExceptionDoesNotPersistSecrets() {
        Notification notification = notification(0);
        when(sender.send(notification)).thenThrow(new IllegalStateException("token=secret recipient=private"));
        service().deliverNext();
        assertEquals("Unexpected provider failure", notification.getFailureReason());
    }

    @Test void nothingDueDoesNotCallProvider() {
        when(repository.lockNextDue()).thenReturn(Optional.empty());
        when(sender.channel()).thenReturn(NotificationChannel.EMAIL);
        assertFalse(service().deliverNext());
        verify(sender, never()).send(any());
    }
}
