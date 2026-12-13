package com.policypulse.notification.sender;

import com.policypulse.notification.domain.Notification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.Map;

/** A vendor-neutral, idempotent HTTP adapter; the gateway owns vendor-specific authentication. */
@Component
public class ProviderGateway {
    private final WebClient client;
    private final String mode;
    private final String token;
    private final String url;
    private final Duration timeout;

    public ProviderGateway(WebClient.Builder builder,
            @Value("${notification.provider.mode:disabled}") String mode,
            @Value("${notification.provider.url:}") String url,
            @Value("${notification.provider.token:}") String token,
            @Value("${notification.provider.timeout:5s}") Duration timeout) {
        this.client = builder.codecs(c -> c.defaultCodecs().maxInMemorySize(65536)).build();
        this.mode = mode;
        this.url = url;
        this.token = token;
        this.timeout = timeout;
        if (!java.util.Set.of("disabled", "local", "http", "smtp").contains(mode)) {
            throw new IllegalArgumentException("Unknown notification provider mode");
        }
        if ("http".equals(mode) && (url.isBlank() || token.isBlank())) {
            throw new IllegalArgumentException("HTTP provider requires URL and token");
        }
    }

    public String send(Notification notification) {
        String key;
        if (notification.getSourceEventId() != null && notification.getCustomerId() != null) {
            key = notification.getSourceEventId() + ":" + notification.getCustomerId() + ":" + notification.getChannel();
        } else if (notification.getId() != null) {
            // V1 permitted absent event/customer IDs; distinct retained rows must never share a provider key.
            key = "notification:" + notification.getId();
        } else {
            throw new NotificationDeliveryException("Notification must have a persisted delivery identity", false);
        }
        // Local delivery is an explicitly selected simulation, visible in status via this ID.
        if ("local".equals(mode)) return "local:" + key;
        if (!"http".equals(mode)) {
            throw new NotificationDeliveryException("No provider configured for this channel", false);
        }
        try {
            ProviderResponse result = client.post().uri(url)
                    .headers(headers -> headers.setBearerAuth(token))
                    .header("Idempotency-Key", key)
                    .bodyValue(Map.of("channel", notification.getChannel().name(),
                            "destination", notification.getDestination(),
                            "subject", notification.getSubject() == null ? "" : notification.getSubject(),
                            "message", notification.getMessage()))
                    .exchangeToMono(response -> {
                        int status = response.statusCode().value();
                        if (response.statusCode().is2xxSuccessful()) {
                            return response.bodyToMono(ProviderResponse.class);
                        }
                        return response.releaseBody().then(Mono.error(new NotificationDeliveryException(
                                "Provider returned HTTP " + status, status == 408 || status == 429 || status >= 500)));
                    }).timeout(timeout).block();
            if (result == null || result.providerMessageId() == null || result.providerMessageId().isBlank()
                    || result.providerMessageId().length() > 255) {
                throw new NotificationDeliveryException("Provider returned an invalid receipt", false);
            }
            return result.providerMessageId();
        } catch (NotificationDeliveryException e) {
            throw e;
        } catch (RuntimeException e) {
            // Never copy raw provider response bodies, URLs, credentials, or recipient PII into storage/logs.
            throw new NotificationDeliveryException("Provider unavailable or timed out", true);
        }
    }
    public record ProviderResponse(String providerMessageId) {}
}
