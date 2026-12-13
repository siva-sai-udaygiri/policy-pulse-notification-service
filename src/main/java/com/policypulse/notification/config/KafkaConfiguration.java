package com.policypulse.notification.config;

import com.policypulse.notification.messaging.event.EventEnvelope;
import com.policypulse.notification.service.InvalidEventException;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import java.time.Duration;
import java.util.Map;

@Configuration
public class KafkaConfiguration {
    private static final Logger log = LoggerFactory.getLogger(KafkaConfiguration.class);

    @Bean
    public ProducerFactory<String, Object> notificationProducerFactory(KafkaProperties properties) {
        // Deserialization failures arrive as raw bytes, while business failures retain the envelope.
        return new DefaultKafkaProducerFactory<>(properties.buildProducerProperties(), new StringSerializer(),
                new DelegatingByTypeSerializer(Map.of(byte[].class, new ByteArraySerializer(),
                        EventEnvelope.class, new JacksonJsonSerializer<EventEnvelope>())));
    }

    @Bean
    public KafkaTemplate<String, Object> notificationKafkaTemplate(ProducerFactory<String, Object> factory) {
        return new KafkaTemplate<>(factory);
    }

    @Bean
    public DefaultErrorHandler notificationErrorHandler(KafkaTemplate<String, Object> template) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(template, (record, error) -> {
            log.error("Dead-lettering notification event topic={} partition={} offset={} error={}",
                    record.topic(), record.partition(), record.offset(), error.getClass().getSimpleName());
            // Broker chooses the DLT partition, so a smaller DLT cannot cause an invalid-partition loop.
            return new TopicPartition(record.topic() + ".DLT", -1);
        });
        recoverer.setFailIfSendResultIsError(true);
        recoverer.setWaitForSendResultTimeout(Duration.ofSeconds(10));
        recoverer.setTimeoutBuffer(1000);
        recoverer.setLogRecoveryRecord(false);
        ExponentialBackOffWithMaxRetries backoff = new ExponentialBackOffWithMaxRetries(4);
        backoff.setInitialInterval(1000);
        backoff.setMultiplier(2);
        backoff.setMaxInterval(10000);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backoff);
        handler.addNotRetryableExceptions(InvalidEventException.class, IllegalArgumentException.class);
        handler.setRetryListeners((record, error, attempt) -> log.warn(
                "Notification event retry topic={} partition={} offset={} attempt={}",
                record.topic(), record.partition(), record.offset(), attempt));
        return handler;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, EventEnvelope> kafkaListenerContainerFactory(
            KafkaProperties properties, DefaultErrorHandler notificationErrorHandler) {
        JacksonJsonDeserializer<EventEnvelope> json = new JacksonJsonDeserializer<>(EventEnvelope.class, false);
        ConsumerFactory<String, EventEnvelope> consumers = new DefaultKafkaConsumerFactory<>(
                properties.buildConsumerProperties(), new StringDeserializer(), new ErrorHandlingDeserializer<>(json));
        ConcurrentKafkaListenerContainerFactory<String, EventEnvelope> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumers);
        factory.setCommonErrorHandler(notificationErrorHandler);
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);
        factory.setAutoStartup(properties.getListener().isAutoStartup());
        return factory;
    }
}
