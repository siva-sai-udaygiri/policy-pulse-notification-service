package com.policypulse.notification.client.customer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class CustomerServiceClient {
    private static final String QUERY = """
            query NotificationRecipients($policyId: ID!) {
                customersByPolicyId(policyId: $policyId) {
                    id email phoneNumber
                    preferences { emailNotifications smsNotifications }
                }
            }
            """;
    private final WebClient client;
    private final Duration timeout;
    private final com.policypulse.notification.security.ServiceTokenProvider tokens;

    public CustomerServiceClient(WebClient.Builder builder, com.policypulse.notification.security.ServiceTokenProvider tokens,
            @Value("${customer-service.graphql-url}") String url,
            @Value("${customer-service.timeout:5s}") Duration timeout) {
        this.client = builder.baseUrl(url).codecs(c -> c.defaultCodecs().maxInMemorySize(1048576)).build();
        this.timeout = timeout;
        this.tokens = tokens;
    }

    public Mono<List<CustomerNotificationProfile>> getCustomersByPolicyId(Long policyId) {
        return Mono.fromCallable(tokens::accessToken).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .flatMap(token -> client.post().headers(headers -> headers.setBearerAuth(token)).bodyValue(Map.of("query", QUERY,
                        "variables", Map.of("policyId", policyId.toString())))
                .retrieve().bodyToMono(GraphQlResponse.class))
                .switchIfEmpty(Mono.error(new CustomerLookupException("Customer Service returned an empty response")))
                .map(this::profiles).timeout(timeout)
                .onErrorMap(e -> !(e instanceof CustomerLookupException),
                        e -> new CustomerLookupException("Customer lookup failed or timed out", e));
    }

    private List<CustomerNotificationProfile> profiles(GraphQlResponse response) {
        if ((response.errors() != null && !response.errors().isEmpty()) || response.data() == null
                || response.data().customersByPolicyId() == null) {
            throw new CustomerLookupException("Customer Service returned GraphQL errors or missing data");
        }
        return response.data().customersByPolicyId().stream().map(customer -> {
            if (customer == null || customer.id() == null) {
                throw new CustomerLookupException("Customer Service returned an invalid recipient");
            }
            long id;
            try { id = Long.parseLong(customer.id()); }
            catch (NumberFormatException e) { throw new CustomerLookupException("Invalid customer identifier", e); }
            if (id <= 0) throw new CustomerLookupException("Invalid customer identifier");
            Preferences preferences = customer.preferences();
            if (preferences != null && (preferences.emailNotifications() == null || preferences.smsNotifications() == null)) {
                throw new CustomerLookupException("Customer Service returned malformed notification preferences");
            }
            // Absent preferences never imply consent to send a message.
            return new CustomerNotificationProfile(id, customer.email(), customer.phoneNumber(),
                    preferences != null && Boolean.TRUE.equals(preferences.emailNotifications()),
                    preferences != null && Boolean.TRUE.equals(preferences.smsNotifications()));
        }).toList();
    }

    public record GraphQlResponse(GraphQlData data, List<Map<String, Object>> errors) {}
    public record GraphQlData(List<CustomerResult> customersByPolicyId) {}
    public record CustomerResult(String id, String email, String phoneNumber, Preferences preferences) {}
    public record Preferences(Boolean emailNotifications, Boolean smsNotifications) {}
}
