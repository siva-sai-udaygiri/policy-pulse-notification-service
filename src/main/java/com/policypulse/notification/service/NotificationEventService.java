package com.policypulse.notification.service;

import com.policypulse.notification.client.customer.CustomerNotificationProfile;
import com.policypulse.notification.client.customer.CustomerServiceClient;
import com.policypulse.notification.domain.NotificationChannel;
import com.policypulse.notification.messaging.event.EventEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class NotificationEventService {
    private static final Logger log = LoggerFactory.getLogger(NotificationEventService.class);
    private static final Map<String, String> DESCRIPTIONS = Map.of(
            "payment.created", "Your payment is pending.",
            "payment.paid", "Your payment was received.",
            "payment.failed", "Your payment could not be completed. Please review your billing details.",
            "DOCUMENT_UPLOADED", "A document is available for your policy.",
            "policy.created", "Your policy has been created.",
            "policy.updated", "Your policy details have changed.",
            "policy.deleted", "Your policy has been removed.");
    private final CustomerServiceClient customers;
    private final NotificationCommandService commands;

    public NotificationEventService(CustomerServiceClient customers, NotificationCommandService commands) {
        this.customers = customers;
        this.commands = commands;
    }

    public void processBillingEvent(EventEnvelope event) { processEvent(event); }

    public void processEvent(EventEnvelope event) {
        long policyId = validate(event);
        // Kafka listeners are blocking worker threads. Do not hold a DB transaction over HTTP.
        List<CustomerNotificationProfile> profiles = customers.getCustomersByPolicyId(policyId).block();
        if (profiles == null) throw new IllegalStateException("Customer lookup returned no result");
        List<SendNotificationCommand> batch = new ArrayList<>();
        for (CustomerNotificationProfile profile : profiles) {
            if (Boolean.TRUE.equals(profile.emailNotifications()) && hasText(profile.email())) {
                batch.add(command(event, policyId, profile.customerId(), NotificationChannel.EMAIL, profile.email()));
            }
            if (Boolean.TRUE.equals(profile.smsNotifications()) && hasText(profile.phoneNumber())) {
                batch.add(command(event, policyId, profile.customerId(), NotificationChannel.SMS, profile.phoneNumber()));
            }
        }
        commands.queueBatch(batch);
        log.info("Processed eventId={} type={} policyId={} recipients={} channels={}",
                event.eventId(), event.eventType(), policyId, profiles.size(), batch.size());
    }

    private long validate(EventEnvelope event) {
        if (event == null || event.eventId() == null) throw new InvalidEventException("eventId is required");
        if (!Integer.valueOf(1).equals(event.eventVersion())) {
            throw new InvalidEventException("Unsupported eventVersion: " + event.eventVersion());
        }
        if (event.eventType() == null || !DESCRIPTIONS.containsKey(event.eventType())) {
            throw new InvalidEventException("Unsupported eventType: " + event.eventType());
        }
        String expectedAggregate = event.eventType().startsWith("payment.") ? "PAYMENT" : "POLICY";
        if (!expectedAggregate.equals(event.aggregateType()) || !hasText(event.aggregateId())) {
            throw new InvalidEventException("Invalid aggregate metadata");
        }
        JsonNode id = event.payload() == null ? null : event.payload().get("policyId");
        if (id == null || !id.isIntegralNumber() || !id.canConvertToLong() || id.longValue() <= 0) {
            throw new InvalidEventException("payload.policyId must be a positive integer");
        }
        if ("POLICY".equals(expectedAggregate) && !event.aggregateId().equals(Long.toString(id.longValue()))) {
            throw new InvalidEventException("Policy aggregateId does not match payload.policyId");
        }
        return id.longValue();
    }

    private SendNotificationCommand command(EventEnvelope event, long policyId, Long customerId,
                                              NotificationChannel channel, String destination) {
        return new SendNotificationCommand(event.eventId(), customerId, event.eventType(), channel,
                destination.trim(), "Policy " + policyId + " update",
                DESCRIPTIONS.get(event.eventType()) + " Policy reference: " + policyId + ".");
    }

    private boolean hasText(String value) { return value != null && !value.isBlank(); }
}