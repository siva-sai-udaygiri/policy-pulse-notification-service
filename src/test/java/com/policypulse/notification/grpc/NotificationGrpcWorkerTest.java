package com.policypulse.notification.grpc;

import com.policypulse.notification.grpc.v1.Channel;
import com.policypulse.notification.grpc.v1.NotificationStatusResponse;
import com.policypulse.notification.grpc.v1.SendNotificationRequest;
import com.policypulse.notification.service.NotificationCommandService;
import com.policypulse.notification.service.NotificationQueryService;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NotificationGrpcWorkerTest {
    private final NotificationCommandService commands = mock(NotificationCommandService.class);
    private final NotificationQueryService queries = mock(NotificationQueryService.class);

    @Test
    void exhaustedWorkerCapacityReturnsResourceExhaustedWithoutWriting() {
        var service = new NotificationGrpcService(commands, queries, task -> {
            throw new RejectedExecutionException("worker queue is full");
        });
        StreamObserver<NotificationStatusResponse> observer = observer();

        service.sendNotification(request(), observer);

        assertError(observer, Status.Code.RESOURCE_EXHAUSTED);
        verifyNoInteractions(commands, queries);
    }

    @Test
    void cancellationWhileQueuedPreventsWritingWhenWorkerEventuallyRuns() {
        AtomicReference<Runnable> queuedTask = new AtomicReference<>();
        var service = new NotificationGrpcService(commands, queries, queuedTask::set);
        StreamObserver<NotificationStatusResponse> observer = observer();
        Context.CancellableContext requestContext = Context.current().withCancellation();

        try {
            requestContext.run(() -> service.sendNotification(request(), observer));
            assertNotNull(queuedTask.get());
            verifyNoInteractions(commands, queries, observer);

            requestContext.cancel(new RuntimeException("caller cancelled"));
            // Run outside the request context: the submitted task must restore its captured context.
            queuedTask.get().run();

            assertError(observer, Status.Code.CANCELLED);
            verifyNoInteractions(commands, queries);
        } finally {
            requestContext.close();
        }
    }

    @SuppressWarnings("unchecked")
    private StreamObserver<NotificationStatusResponse> observer() {
        return mock(StreamObserver.class);
    }

    private void assertError(StreamObserver<NotificationStatusResponse> observer, Status.Code expected) {
        ArgumentCaptor<Throwable> failure = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(failure.capture());
        assertEquals(expected, Status.fromThrowable(failure.getValue()).getCode());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
    }

    private SendNotificationRequest request() {
        return SendNotificationRequest.newBuilder()
                .setSourceEventId("99999999-9999-9999-9999-999999999999")
                .setCustomerId(3).setNotificationType("INTERNAL_NOTICE").setChannel(Channel.EMAIL)
                .setDestination("customer@example.com").setMessage("Your request was received").build();
    }
}
