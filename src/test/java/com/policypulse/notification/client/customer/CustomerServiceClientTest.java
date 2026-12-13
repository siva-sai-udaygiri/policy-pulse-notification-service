package com.policypulse.notification.client.customer;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class CustomerServiceClientTest {
    CustomerServiceClient client(String json) {
        return new CustomerServiceClient(WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE).body(json).build())),
                tokens(), "http://customer/graphql", Duration.ofSeconds(1));
    }

    @Test void missingPreferencesOptsOut() {
        var profiles = client("""
                {"data":{"customersByPolicyId":[{"id":"4","email":"a@example.test","phoneNumber":null,"preferences":null}]}}
                """).getCustomersByPolicyId(1L).block();
        assertEquals(1, profiles.size());
        assertFalse(profiles.getFirst().emailNotifications());
        assertFalse(profiles.getFirst().smsNotifications());
    }

    @Test void emptyCustomersIsValid() {
        assertTrue(client("{\"data\":{\"customersByPolicyId\":[]}}").getCustomersByPolicyId(1L).block().isEmpty());
    }

    @Test void errorsAndMalformedDataFailInsteadOfDroppingNotifications() {
        for (String body : java.util.List.of("{}", "{\"errors\":[{\"message\":\"downstream failure\"}]}",
                "{\"data\":{\"customersByPolicyId\":null}}", "not-json",
                "{\"data\":{\"customersByPolicyId\":[{\"id\":\"bad\"}]}}",
                "{\"data\":{\"customersByPolicyId\":[{\"id\":\"1\",\"preferences\":{}}]}}",
                "{\"data\":{\"customersByPolicyId\":[{\"id\":\"1\",\"preferences\":{\"emailNotifications\":true,\"smsNotifications\":null}}]}}")) {
            assertThrows(CustomerLookupException.class, () -> client(body).getCustomersByPolicyId(1L).block());
        }
    }

    @Test void timeoutIsBounded() {
        var client = new CustomerServiceClient(WebClient.builder().exchangeFunction(request -> Mono.never()),
                tokens(), "http://customer/graphql", Duration.ofMillis(30));
        assertThrows(CustomerLookupException.class, () -> client.getCustomersByPolicyId(1L).block());
    }

    @Test void httpUnavailableIsRetryableLookupFailure() {
        var client = new CustomerServiceClient(WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build())),
                tokens(), "http://customer/graphql", Duration.ofSeconds(1));
        assertThrows(CustomerLookupException.class, () -> client.getCustomersByPolicyId(1L).block());
    }
    private com.policypulse.notification.security.ServiceTokenProvider tokens() {
        var tokens=org.mockito.Mockito.mock(com.policypulse.notification.security.ServiceTokenProvider.class);
        org.mockito.Mockito.when(tokens.accessToken()).thenReturn("test-machine-token"); return tokens;
    }
}
