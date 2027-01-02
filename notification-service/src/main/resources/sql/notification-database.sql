-- Run against notification_db (not shipment_db).
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS email_notification_requests;

CREATE TABLE IF NOT EXISTS notifications (
    event_key VARCHAR(180) PRIMARY KEY,
    event_type VARCHAR(60) NOT NULL,
    reference_id UUID NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_notifications_created_at ON notifications (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_reference ON notifications (reference_id);

CREATE TABLE IF NOT EXISTS email_notification_requests (
    idempotency_key UUID PRIMARY KEY,
    shipment_id UUID NOT NULL,
    status VARCHAR(30) NOT NULL,

    CONSTRAINT chk_email_notification_request_status
        CHECK (status IN ('PROCESSING', 'COMPLETED','FAILED'))
);

ALTER TABLE email_notification_requests
    ADD COLUMN locked_until TIMESTAMP;