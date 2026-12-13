CREATE TABLE notification (
                              id BIGSERIAL PRIMARY KEY,

                              source_event_id UUID,

                              customer_id BIGINT,

                              notification_type VARCHAR(50) NOT NULL,

                              channel VARCHAR(20) NOT NULL,

                              destination VARCHAR(255) NOT NULL,

                              subject VARCHAR(255),

                              message TEXT NOT NULL,

                              status VARCHAR(20) NOT NULL,

                              retry_count INT NOT NULL DEFAULT 0,

                              provider_message_id VARCHAR(255),

                              failure_reason VARCHAR(500),

                              created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                              updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                              sent_at TIMESTAMPTZ
);

CREATE INDEX idx_notification_customer_id
    ON notification(customer_id);

CREATE INDEX idx_notification_status
    ON notification(status);

CREATE INDEX idx_notification_source_event_id
    ON notification(source_event_id);