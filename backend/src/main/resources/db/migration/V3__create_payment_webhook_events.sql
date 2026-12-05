-- DP-287: processed inbound webhook events, used to ignore repeated deliveries (idempotency).
-- provider_event_id stores "<provider>:<eventId>" (for example "stripe:evt_123") so that events
-- from different providers never collide.
CREATE SCHEMA IF NOT EXISTS payment;

CREATE TABLE payment.webhook_events (
    provider_event_id VARCHAR(255) NOT NULL,
    event_type        VARCHAR(255) NOT NULL,
    processed_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_webhook_events PRIMARY KEY (provider_event_id)
);
