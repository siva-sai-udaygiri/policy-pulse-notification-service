package com.policypulse.notification.grpc;

import com.policypulse.notification.api.NotificationView;
import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationChannel;
import com.policypulse.notification.domain.NotificationStatus;
import com.policypulse.notification.grpc.v1.*;
import com.policypulse.notification.grpc.v1.Channel;
import com.policypulse.notification.service.*;
import io.grpc.*;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.MetadataUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NotificationGrpcServiceTest {
    private static final UUID EVENT_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    private final NotificationCommandService commands = mock(NotificationCommandService.class);
    private final NotificationQueryService queries = mock(NotificationQueryService.class);
    private Server server;
    private ManagedChannel channel;
    private NotificationServiceGrpc.NotificationServiceBlockingStub stub;

    @BeforeEach
    void startServer() throws Exception {
        String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name).directExecutor().addService(ServerInterceptors.intercept(
                new NotificationGrpcService(commands, queries, Runnable::run), new GrpcRequestInterceptor("test-token", Duration.ofSeconds(5))))
                .build().start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();
        Metadata headers = new Metadata();
        headers.put(Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER), "Bearer test-token");
        stub = NotificationServiceGrpc.newBlockingStub(channel).withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));
    }

    @AfterEach
    void stopServer() throws Exception {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void sendReturnsDurablyQueuedPendingNotification() {
        Notification notification = new Notification();
        ReflectionTestUtils.setField(notification, "id", 10L);
        notification.setSourceEventId(EVENT_ID);
        notification.setCustomerId(2L);
        notification.setStatus(NotificationStatus.PENDING);
        notification.setChannel(NotificationChannel.EMAIL);
        when(commands.queue(any())).thenReturn(notification);

        NotificationStatusResponse response = timedStub().sendNotification(validRequest());

        assertEquals(10L, response.getNotificationId());
        assertEquals(DeliveryStatus.PENDING, response.getStatus());
        assertEquals(EVENT_ID.toString(), response.getSourceEventId());
        verify(commands).queue(new SendNotificationCommand(EVENT_ID, 2L, "INTERNAL_NOTICE",
                NotificationChannel.EMAIL, "customer@example.com", null, "Your request was received"));
    }

    @Test
    void getReturnsDeliveryStatusWithoutDestinationOrMessage() {
        when(queries.get(10L)).thenReturn(new NotificationView(10L, EVENT_ID, 2L, "INTERNAL_NOTICE",
                NotificationChannel.EMAIL, "c***@example.com", NotificationStatus.SENT, 1,
                "provider-10", null, null, null, null, null));

        var response = timedStub().getNotificationStatus(GetNotificationStatusRequest.newBuilder().setNotificationId(10).build());

        assertEquals(DeliveryStatus.SENT, response.getStatus());
        assertEquals("provider-10", response.getProviderMessageId());
        assertEquals(1, response.getRetryCount());
    }

    @Test
    void legacyRowsWithoutEventOrCustomerIdentityRemainReadable() {
        when(queries.get(10L)).thenReturn(new NotificationView(10L, null, null, "LEGACY",
                NotificationChannel.EMAIL, "c***@example.com", NotificationStatus.SENT, 0,
                null, null, null, null, null, null));
        var response = timedStub().getNotificationStatus(GetNotificationStatusRequest.newBuilder().setNotificationId(10).build());
        assertEquals(DeliveryStatus.SENT, response.getStatus());
        assertFalse(response.hasSourceEventId());
        assertFalse(response.hasCustomerId());
    }

    @Test
    void rejectsInvalidUuidWithoutWriting() {
        assertStatus(Status.Code.INVALID_ARGUMENT, () -> timedStub().sendNotification(
                validRequest().toBuilder().setSourceEventId("invalid").build()));
        verifyNoInteractions(commands);
    }

    @Test
    void rejectsUnspecifiedChannelWithoutWriting() {
        assertStatus(Status.Code.INVALID_ARGUMENT, () -> timedStub().sendNotification(
                validRequest().toBuilder().clearChannel().build()));
        verifyNoInteractions(commands);
    }

    @Test
    void mapsIdempotencyConflictToAlreadyExists() {
        when(commands.queue(any())).thenThrow(new NotificationConflictException("Idempotency key was already used with different content"));
        assertStatus(Status.Code.ALREADY_EXISTS, () -> timedStub().sendNotification(validRequest()));
    }

    @Test
    void mapsMissingNotificationToNotFound() {
        when(queries.get(10L)).thenThrow(new NotificationNotFoundException());
        assertStatus(Status.Code.NOT_FOUND, () -> timedStub().getNotificationStatus(
                GetNotificationStatusRequest.newBuilder().setNotificationId(10).build()));
    }

    @Test
    void transientStorageFailureIsUnavailable() {
        when(commands.queue(any())).thenThrow(new TransientDataAccessResourceException("database unavailable"));
        assertStatus(Status.Code.UNAVAILABLE, () -> timedStub().sendNotification(validRequest()));
    }

    @Test
    void unexpectedFailureDoesNotExposeInternalDetails() {
        when(commands.queue(any())).thenThrow(new IllegalStateException("private database endpoint"));
        var error = assertThrows(StatusRuntimeException.class, () -> timedStub().sendNotification(validRequest()));
        assertEquals(Status.Code.INTERNAL, error.getStatus().getCode());
        assertFalse(error.getMessage().contains("private database endpoint"));
    }

    @Test
    void unauthenticatedRequestsCannotWrite() {
        var anonymous = NotificationServiceGrpc.newBlockingStub(channel).withDeadlineAfter(3, TimeUnit.SECONDS);
        assertStatus(Status.Code.UNAUTHENTICATED, () -> anonymous.sendNotification(validRequest()));
        verifyNoInteractions(commands);
    }

    @Test
    void missingOrExcessiveDeadlineIsRejected() {
        assertStatus(Status.Code.INVALID_ARGUMENT, () -> stub.sendNotification(validRequest()));
        assertStatus(Status.Code.INVALID_ARGUMENT, () -> stub.withDeadlineAfter(30, TimeUnit.SECONDS).sendNotification(validRequest()));
        verifyNoInteractions(commands);
    }

    @Test
    void expiredDeadlineIsRejectedBeforeWriting() {
        assertStatus(Status.Code.DEADLINE_EXCEEDED, () -> stub.withDeadlineAfter(-1, TimeUnit.SECONDS).sendNotification(validRequest()));
        verifyNoInteractions(commands);
    }

    private NotificationServiceGrpc.NotificationServiceBlockingStub timedStub() {
        return stub.withDeadlineAfter(3, TimeUnit.SECONDS);
    }

    private SendNotificationRequest validRequest() {
        return SendNotificationRequest.newBuilder().setSourceEventId(EVENT_ID.toString()).setCustomerId(2)
                .setNotificationType("INTERNAL_NOTICE").setChannel(Channel.EMAIL)
                .setDestination("customer@example.com").setMessage("Your request was received").build();
    }

    private void assertStatus(Status.Code expected, Runnable action) {
        assertEquals(expected, assertThrows(StatusRuntimeException.class, action::run).getStatus().getCode());
    }
}
