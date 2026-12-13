package com.policypulse.notification.service;

import com.policypulse.notification.client.customer.*;
import com.policypulse.notification.domain.NotificationChannel;
import com.policypulse.notification.messaging.event.EventEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationEventServiceTest {
    CustomerServiceClient customer = mock(CustomerServiceClient.class);
    NotificationCommandService commands = mock(NotificationCommandService.class);
    NotificationEventService service = new NotificationEventService(customer, commands);
    JsonMapper mapper = JsonMapper.builder().build();

    EventEnvelope event(String type, int version, String payload) {
        return new EventEnvelope(UUID.randomUUID(), type.startsWith("payment.") ? "PAYMENT" : "POLICY",
                "7", type, version, mapper.readTree(payload));
    }

    @Test void queuesOnlyOptedInChannelsWithDestinations() {
        when(customer.getCustomersByPolicyId(7L)).thenReturn(Mono.just(List.of(
                new CustomerNotificationProfile(1L, "a@example.test", "+15550001111", true, true),
                new CustomerNotificationProfile(2L, "", null, true, true),
                new CustomerNotificationProfile(3L, "b@example.test", "+15550002222", false, false))));
        service.processEvent(event("payment.paid", 1, "{\"policyId\":7}"));
        ArgumentCaptor<List<SendNotificationCommand>> captor = ArgumentCaptor.captor();
        verify(commands).queueBatch(captor.capture());
        assertEquals(2, captor.getValue().size());
        assertEquals(NotificationChannel.EMAIL, captor.getValue().getFirst().channel());
        assertTrue(captor.getValue().getFirst().message().contains("received"));
    }

    @Test void noCustomersIsSuccessfulNoop() {
        when(customer.getCustomersByPolicyId(7L)).thenReturn(Mono.just(List.of()));
        service.processEvent(event("policy.updated", 1, "{\"policyId\":7}"));
        verify(commands).queueBatch(List.of());
    }

    @Test void customerOutageIsNotAcknowledgedAsNoRecipients() {
        when(customer.getCustomersByPolicyId(7L)).thenReturn(Mono.error(new CustomerLookupException("unavailable")));
        assertThrows(CustomerLookupException.class, () -> service.processEvent(event("payment.paid", 1, "{\"policyId\":7}")));
        verifyNoInteractions(commands);
    }

    @Test void rejectsUnknownVersionsAndTypesBeforeCallingCustomer() {
        assertThrows(InvalidEventException.class, () -> service.processEvent(event("payment.paid", 2, "{\"policyId\":7}")));
        assertThrows(InvalidEventException.class, () -> service.processEvent(event("payment.refunded", 1, "{\"policyId\":7}")));
        verifyNoInteractions(customer, commands);
    }

    @Test void rejectsMissingNonIntegerAndNonPositivePolicyIds() {
        for (String payload : List.of("{}", "{\"policyId\":0}", "{\"policyId\":\"7\"}", "{\"policyId\":1.5}")) {
            assertThrows(InvalidEventException.class, () -> service.processEvent(event("payment.paid", 1, payload)));
        }
        verifyNoInteractions(customer, commands);
    }

    @Test void rejectsMismatchedPolicyAggregate() {
        assertThrows(InvalidEventException.class, () -> service.processEvent(event("policy.updated", 1, "{\"policyId\":8}")));
    }
}
