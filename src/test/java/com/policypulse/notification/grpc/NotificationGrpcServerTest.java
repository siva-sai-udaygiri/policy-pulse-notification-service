package com.policypulse.notification.grpc;

import com.policypulse.notification.service.NotificationCommandService;
import com.policypulse.notification.service.NotificationQueryService;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class NotificationGrpcServerTest {
    @Test
    void startsOnLoopbackAndStopsCleanly() {
        var server = server("127.0.0.1", "", "", "");
        try {
            server.start();
            assertTrue(server.isRunning());
            server.start();
        } finally {
            server.stop();
        }
        assertFalse(server.isRunning());
    }

    @Test
    void refusesUnauthenticatedOrUnencryptedRemoteBinding() {
        assertThrows(IllegalStateException.class, () -> server("0.0.0.0", "", "", "").start());
        assertThrows(IllegalStateException.class, () -> server("0.0.0.0", "token", "", "").start());
    }

    @Test
    void requiresCompleteTlsConfiguration() {
        assertThrows(IllegalStateException.class, () -> server("127.0.0.1", "token", "certificate.pem", "").start());
    }

    private NotificationGrpcServer server(String address, String token, String certificate, String privateKey) {
        return new NotificationGrpcServer(new NotificationGrpcService(mock(NotificationCommandService.class),
                mock(NotificationQueryService.class), Runnable::run), address, 0, token, certificate, privateKey,
                Duration.ofSeconds(5), 10);
    }
}
