package com.policypulse.notification.grpc;

import com.policypulse.notification.api.NotificationView;
import com.policypulse.notification.domain.NotificationChannel;
import com.policypulse.notification.grpc.v1.*;
import com.policypulse.notification.service.*;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.function.Supplier;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Component
public class NotificationGrpcService extends NotificationServiceGrpc.NotificationServiceImplBase {
    private static final Logger log = LoggerFactory.getLogger(NotificationGrpcService.class);
    private final NotificationCommandService commands;
    private final NotificationQueryService queries;
    private final Executor executor;

    public NotificationGrpcService(NotificationCommandService commands, NotificationQueryService queries,
            @Qualifier("notificationGrpcExecutor") Executor executor) {
        this.commands = commands;
        this.queries = queries;
        this.executor = executor;
    }

    @Override
    public void sendNotification(SendNotificationRequest request, StreamObserver<NotificationStatusResponse> observer) {
        respond(observer, () -> {
            NotificationChannel channel = switch (request.getChannel()) {
                case EMAIL -> NotificationChannel.EMAIL;
                case SMS -> NotificationChannel.SMS;
                default -> throw new IllegalArgumentException("An EMAIL or SMS channel is required");
            };
            UUID sourceEventId = UUID.fromString(request.getSourceEventId());
            if (!sourceEventId.toString().equalsIgnoreCase(request.getSourceEventId())) {
                throw new IllegalArgumentException("source_event_id must be a canonical UUID");
            }
            var command = new SendNotificationCommand(sourceEventId, request.getCustomerId(),
                    request.getNotificationType(), channel, request.getDestination(),
                    request.getSubject().isEmpty() ? null : request.getSubject(), request.getMessage());
            return toResponse(NotificationView.from(commands.queue(command)));
        });
    }

    @Override
    public void getNotificationStatus(GetNotificationStatusRequest request, StreamObserver<NotificationStatusResponse> observer) {
        respond(observer, () -> toResponse(queries.get(request.getNotificationId())));
    }

    private void respond(StreamObserver<NotificationStatusResponse> observer, Supplier<NotificationStatusResponse> action) {
        Context context = Context.current();
        if (context.isCancelled()) {
            observer.onError(cancelledStatus(context).asRuntimeException());
            return;
        }
        try {
            // gRPC transport callbacks never perform blocking JPA work. Context carries deadlines to workers.
            executor.execute(context.wrap(() -> execute(observer, action)));
        } catch (RejectedExecutionException ex) {
            observer.onError(Status.RESOURCE_EXHAUSTED.withDescription("Notification request capacity exceeded").asRuntimeException());
        }
    }

    private void execute(StreamObserver<NotificationStatusResponse> observer, Supplier<NotificationStatusResponse> action) {
        if (Context.current().isCancelled()) {
            observer.onError(cancelledStatus(Context.current()).asRuntimeException());
            return;
        }
        try {
            NotificationStatusResponse response = action.get();
            if (!Context.current().isCancelled()) {
                observer.onNext(response);
                observer.onCompleted();
            }
        } catch (IllegalArgumentException ex) {
            observer.onError(Status.INVALID_ARGUMENT.withDescription(ex.getMessage()).asRuntimeException());
        } catch (NotificationNotFoundException ex) {
            observer.onError(Status.NOT_FOUND.withDescription("Notification not found").asRuntimeException());
        } catch (NotificationConflictException ex) {
            observer.onError(Status.ALREADY_EXISTS.withDescription(ex.getMessage()).asRuntimeException());
        } catch (TransientDataAccessException ex) {
            observer.onError(Status.UNAVAILABLE.withDescription("Notification storage temporarily unavailable").asRuntimeException());
        } catch (RuntimeException ex) {
            // Exception class is sufficient metadata here; request content and destinations are private.
            log.error("Internal notification gRPC failure type={}", ex.getClass().getSimpleName());
            observer.onError(Status.INTERNAL.withDescription("Notification operation failed").asRuntimeException());
        }
    }

    private NotificationStatusResponse toResponse(NotificationView view) {
        var builder = NotificationStatusResponse.newBuilder()
                .setNotificationId(view.id()).setStatus(DeliveryStatus.valueOf(view.status().name()))
                .setRetryCount(view.retryCount()).setProviderMessageId(orEmpty(view.providerMessageId()))
                .setFailureReason(orEmpty(view.failureReason()))
                .setSentAt(view.sentAt() == null ? "" : view.sentAt().toString());
        if (view.sourceEventId() != null) builder.setSourceEventId(view.sourceEventId().toString());
        if (view.customerId() != null) builder.setCustomerId(view.customerId());
        return builder.build();
    }

    private Status cancelledStatus(Context context) {
        return context.getDeadline() != null && context.getDeadline().isExpired()
                ? Status.DEADLINE_EXCEEDED.withDescription("Request deadline elapsed")
                : Status.CANCELLED.withDescription("Request cancelled");
    }

    private String orEmpty(String value) { return value == null ? "" : value; }
}
