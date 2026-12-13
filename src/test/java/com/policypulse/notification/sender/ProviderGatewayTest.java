package com.policypulse.notification.sender;

import com.policypulse.notification.domain.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.*;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class ProviderGatewayTest {
    Notification message() {
        Notification n = new Notification();
        n.setSourceEventId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
        n.setCustomerId(5L); n.setChannel(NotificationChannel.SMS);
        n.setDestination("+15550000000"); n.setMessage("A policy update");
        return n;
    }
    @Test void stableIdempotencyKeyIsSentToGateway() {
        AtomicReference<String> first = new AtomicReference<>();
        var gateway = new ProviderGateway(WebClient.builder().exchangeFunction(request -> {
            String key = request.headers().getFirst("Idempotency-Key");
            if (first.get() == null) first.set(key);
            else assertEquals(first.get(), key);
            assertEquals("Bearer test-token", request.headers().getFirst("Authorization"));
            return Mono.just(ClientResponse.create(HttpStatus.OK).header("Content-Type", "application/json")
                    .body("{\"providerMessageId\":\"receipt-1\"}").build());
        }), "http", "https://provider.test/send", "test-token", Duration.ofSeconds(1));
        assertEquals("receipt-1", gateway.send(message()));
        assertEquals("receipt-1", gateway.send(message()));
        assertEquals("22222222-2222-2222-2222-222222222222:5:SMS", first.get());
    }
    @Test void classifiesRateLimitAndClientRejection() {
        for (HttpStatus status : java.util.List.of(HttpStatus.TOO_MANY_REQUESTS, HttpStatus.BAD_REQUEST)) {
            var gateway = new ProviderGateway(WebClient.builder().exchangeFunction(request ->
                    Mono.just(ClientResponse.create(status).body("sensitive provider data").build())),
                    "http", "https://provider.test/send", "test-token", Duration.ofSeconds(1));
            var error = assertThrows(NotificationDeliveryException.class, () -> gateway.send(message()));
            assertEquals(status == HttpStatus.TOO_MANY_REQUESTS, error.isRetryable());
            assertFalse(error.getMessage().contains("sensitive"));
        }
    }
    @Test void disabledModeCannotPretendItSentAMessage() {
        var gateway = new ProviderGateway(WebClient.builder(), "disabled", "", "", Duration.ofSeconds(1));
        assertFalse(assertThrows(NotificationDeliveryException.class, () -> gateway.send(message())).isRetryable());
    }
    @Test void localModeHasClearlySimulatedReceipt() {
        var gateway = new ProviderGateway(WebClient.builder(), "local", "", "", Duration.ofSeconds(1));
        assertTrue(gateway.send(message()).startsWith("local:"));
    }

    @Test void legacyRowsUseDistinctStablePersistedIdentities() {
        var gateway = new ProviderGateway(WebClient.builder(), "local", "", "", Duration.ofSeconds(1));
        Notification first = message();
        first.setSourceEventId(null);
        first.setCustomerId(null);
        org.springframework.test.util.ReflectionTestUtils.setField(first, "id", 11L);
        Notification second = message();
        second.setSourceEventId(null);
        second.setCustomerId(null);
        org.springframework.test.util.ReflectionTestUtils.setField(second, "id", 12L);
        assertEquals("local:notification:11", gateway.send(first));
        assertEquals(gateway.send(first), gateway.send(first));
        assertNotEquals(gateway.send(first), gateway.send(second));
    }
}
