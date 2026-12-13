-- Preserve the applied V1/V2 checksums and allow existing legacy rows to remain readable.
ALTER TABLE notification ADD COLUMN next_attempt_at TIMESTAMPTZ DEFAULT NOW();
ALTER TABLE notification ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
UPDATE notification SET next_attempt_at = NULL WHERE status = 'SENT';
CREATE INDEX idx_notification_delivery_due ON notification(next_attempt_at, id)
    WHERE status IN ('PENDING', 'FAILED') AND next_attempt_at IS NOT NULL;
