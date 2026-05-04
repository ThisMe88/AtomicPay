-- Phase 2: Kafka async processing fields

-- Add acquirer reference and processing timestamp to payment orders
ALTER TABLE payments.payment_orders
    ADD COLUMN IF NOT EXISTS external_reference TEXT,
    ADD COLUMN IF NOT EXISTS processed_at        TIMESTAMPTZ;

-- Idempotency log for Kafka consumer — one row per successfully processed event.
-- INSERT ... ON CONFLICT DO NOTHING is the guard against duplicate consumer runs.
CREATE TABLE IF NOT EXISTS payments.payment_events
(
    event_id      TEXT        NOT NULL,
    payment_id    TEXT        NOT NULL,
    event_type    TEXT        NOT NULL,
    status        TEXT        NOT NULL,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_payment_events PRIMARY KEY (event_id)
);

CREATE INDEX IF NOT EXISTS idx_payment_events_payment_id
    ON payments.payment_events (payment_id);
