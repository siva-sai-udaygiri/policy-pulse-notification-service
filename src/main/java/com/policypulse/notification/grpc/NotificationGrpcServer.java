package com.policypulse.notification.grpc;

import io.grpc.Server;
import io.grpc.ServerInterceptors;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.*;

@Component
@ConditionalOnProperty(name = "notification.grpc.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationGrpcServer implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(NotificationGrpcServer.class);
    private final NotificationGrpcService service;
    private final String bindAddress;
    private final int port;
    private final String authToken;
    private final String certificateChain;
    private final String privateKey;
    private final Duration maxCallDuration;
    private final int queueCapacity;
    private volatile Server server;

    public NotificationGrpcServer(NotificationGrpcService service,
            @Value("${notification.grpc.bind-address:127.0.0.1}") String bindAddress,
            @Value("${notification.grpc.port:9093}") int port,
            @Value("${notification.grpc.auth-token:}") String authToken,
            @Value("${notification.grpc.certificate-chain:}") String certificateChain,
            @Value("${notification.grpc.private-key:}") String privateKey,
            @Value("${notification.grpc.max-call-duration:PT5S}") Duration maxCallDuration,
            @Value("${notification.grpc.queue-capacity:100}") int queueCapacity) {
        if (port < 0 || port > 65535 || queueCapacity < 1) {
            throw new IllegalArgumentException("Invalid gRPC port or worker limits");
        }
        this.service = service;
        this.bindAddress = bindAddress;
        this.port = port;
        this.authToken = authToken;
        this.certificateChain = certificateChain;
        this.privateKey = privateKey;
        this.maxCallDuration = maxCallDuration;
        this.queueCapacity = queueCapacity;
    }

    @Override
    public synchronized void start() {
        if (isRunning()) return;
        try {
            InetAddress address = InetAddress.getByName(bindAddress);
            boolean hasCertificate = !certificateChain.isBlank();
            if (hasCertificate != !privateKey.isBlank()) {
                throw new IllegalStateException("gRPC TLS certificate-chain and private-key must both be configured");
            }
            if (!address.isLoopbackAddress() && (authToken.isBlank() || !hasCertificate)) {
                throw new IllegalStateException("Non-loopback gRPC requires an auth token and TLS certificate/key");
            }
            var interceptor = new GrpcRequestInterceptor(authToken, maxCallDuration);
            NettyServerBuilder builder = NettyServerBuilder.forAddress(new InetSocketAddress(address, port))
                    .directExecutor().maxInboundMessageSize(32 * 1024).maxConcurrentCallsPerConnection(queueCapacity)
                    .addService(ServerInterceptors.intercept(service, interceptor));
            if (hasCertificate) builder.useTransportSecurity(new File(certificateChain), new File(privateKey));
            server = builder.build().start();
            log.info("Notification gRPC listening on {}:{}", bindAddress, server.getPort());
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Could not start notification gRPC server", ex);
        }
    }

    @Override
    public synchronized void stop() {
        if (server != null) {
            server.shutdown();
            try {
                if (!server.awaitTermination(5, TimeUnit.SECONDS)) server.shutdownNow();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                server.shutdownNow();
            }
        }
    }

    @Override
    public boolean isRunning() { return server != null && !server.isShutdown(); }
}
