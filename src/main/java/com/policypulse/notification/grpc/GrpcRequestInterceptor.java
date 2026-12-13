package com.policypulse.notification.grpc;

import io.grpc.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** Internal callers authenticate and supply a bounded deadline on every RPC. */
public class GrpcRequestInterceptor implements ServerInterceptor {
    private static final Metadata.Key<String> AUTHORIZATION = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private final String authToken;
    private final long maxCallNanos;

    public GrpcRequestInterceptor(String authToken, Duration maxCallDuration) {
        if (maxCallDuration.isZero() || maxCallDuration.isNegative()) {
            throw new IllegalArgumentException("gRPC max-call-duration must be positive");
        }
        this.authToken = authToken;
        this.maxCallNanos = maxCallDuration.toNanos();
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call,
            Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        if (!authToken.isBlank()) {
            String supplied = headers.get(AUTHORIZATION);
            byte[] expected = ("Bearer " + authToken).getBytes(StandardCharsets.UTF_8);
            if (supplied == null || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.UTF_8))) {
                call.close(Status.UNAUTHENTICATED.withDescription("Valid internal bearer token required"), new Metadata());
                return new ServerCall.Listener<>() {};
            }
        }
        Deadline deadline = Context.current().getDeadline();
        if (deadline == null || deadline.timeRemaining(TimeUnit.NANOSECONDS) > maxCallNanos) {
            call.close(Status.INVALID_ARGUMENT.withDescription("Set a deadline no greater than "
                    + TimeUnit.NANOSECONDS.toMillis(maxCallNanos) + "ms"), new Metadata());
            return new ServerCall.Listener<>() {};
        }
        if (deadline.isExpired()) {
            call.close(Status.DEADLINE_EXCEEDED.withDescription("Request deadline elapsed"), new Metadata());
            return new ServerCall.Listener<>() {};
        }
        return next.startCall(call, headers);
    }
}
