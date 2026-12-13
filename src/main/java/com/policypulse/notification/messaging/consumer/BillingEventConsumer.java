package com.policypulse.notification.messaging.consumer;

import com.policypulse.notification.messaging.event.EventEnvelope;
import com.policypulse.notification.service.NotificationEventService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class BillingEventConsumer {
    private final NotificationEventService service;
    public BillingEventConsumer(NotificationEventService service) { this.service = service; }

    @KafkaListener(topics = "${notification.kafka.billing-topic}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void consume(EventEnvelope event) { service.processEvent(event); }

    @KafkaListener(topics = "${notification.kafka.policy-topic}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void consumePolicy(EventEnvelope event) { service.processEvent(event); }
}