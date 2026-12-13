ALTER TABLE notification
    ADD CONSTRAINT uk_notification_event_customer_channel
        UNIQUE (source_event_id, customer_id, channel);