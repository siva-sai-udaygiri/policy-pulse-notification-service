package com.policypulse.notification.messaging.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EventEnvelope(UUID eventId, String aggregateType, String aggregateId,
                            String eventType, Integer eventVersion, JsonNode payload) {
    /** Normalize retained, pre-envelope Policy document records at the boundary. */
    @JsonCreator
    public static EventEnvelope fromJson(
            @JsonProperty("eventId") UUID eventId,
            @JsonProperty("aggregateType") String aggregateType,
            @JsonProperty("aggregateId") String aggregateId,
            @JsonProperty("eventType") String eventType,
            @JsonProperty("eventVersion") Integer eventVersion,
            @JsonProperty("payload") JsonNode payload,
            @JsonProperty("policyId") Long policyId,
            @JsonProperty("policyNumber") String policyNumber,
            @JsonProperty("documentKey") String documentKey,
            @JsonProperty("uploadedAt") String uploadedAt) {
        if (payload == null && "DOCUMENT_UPLOADED".equals(eventType)
                && policyId != null && documentKey != null && uploadedAt != null
                && eventId == null && eventVersion == null) {
            payload = JsonNodeFactory.instance.objectNode().put("policyId", policyId)
                    .put("policyNumber", policyNumber).put("documentKey", documentKey)
                    .put("uploadedAt", uploadedAt);
            eventId = UUID.nameUUIDFromBytes(("legacy-policy-document:" + policyId + ":"
                    + documentKey + ":" + uploadedAt).getBytes(StandardCharsets.UTF_8));
            aggregateType = "POLICY";
            aggregateId = policyId.toString();
            eventVersion = 1;
        }
        return new EventEnvelope(eventId, aggregateType, aggregateId, eventType, eventVersion, payload);
    }
}