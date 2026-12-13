package com.policypulse.notification.messaging;

import com.policypulse.notification.messaging.event.EventEnvelope;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class EventEnvelopeTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test void retainedFlatPolicyRecordsHaveStableIdentity() {
        String record = """
                {"eventType":"DOCUMENT_UPLOADED","policyId":42,"policyNumber":"P42",
                 "documentKey":"42/a.pdf","uploadedAt":"2026-09-29T00:00:00Z"}
                """;
        EventEnvelope first = mapper.readValue(record, EventEnvelope.class);
        EventEnvelope replay = mapper.readValue(record, EventEnvelope.class);
        assertEquals(first.eventId(), replay.eventId());
        assertNotNull(first.eventId());
        assertEquals(1, first.eventVersion());
        assertEquals("POLICY", first.aggregateType());
        assertEquals(42, first.payload().get("policyId").intValue());
    }

    @Test void readsActualBillingEnvelopeWithNumericAggregateAndOccurredAt() {
        String record = """
                {"eventId":"22222222-2222-2222-2222-222222222222","aggregateType":"PAYMENT",
                 "aggregateId":123,"eventType":"payment.paid","eventVersion":1,
                 "occurredAt":"2026-09-29T00:00:00Z","payload":{"policyId":42,"paymentId":123,"status":"PAID"}}
                """;
        EventEnvelope event = mapper.readValue(record, EventEnvelope.class);
        assertEquals("123", event.aggregateId());
        assertEquals(1, event.eventVersion());
    }

    @Test void futureVersionNeverBecomesLegacyVersionOne() {
        EventEnvelope event = mapper.readValue("""
                {"eventType":"DOCUMENT_UPLOADED","eventVersion":2,"policyId":42,
                 "documentKey":"42/a.pdf","uploadedAt":"2026-09-29T00:00:00Z"}
                """, EventEnvelope.class);
        assertEquals(2, event.eventVersion());
        assertNull(event.eventId());
    }
}
