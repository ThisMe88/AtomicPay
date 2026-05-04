-- Phase 3: Webhook subscriptions and delivery logs

-- One webhook endpoint per merchant. secret_token is used for HMAC-SHA256 signing.
CREATE TABLE IF NOT EXISTS payments.webhook_subscriptions
(
    id           TEXT        NOT NULL,
    merchant_id  TEXT        NOT NULL,
    url          TEXT        NOT NULL,
    secret_token TEXT        NOT NULL,
    active       BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_webhook_subscriptions PRIMARY KEY (id),
    CONSTRAINT uq_webhook_merchant UNIQUE (merchant_id)
);

CREATE INDEX IF NOT EXISTS idx_webhook_subscriptions_merchant_id
    ON payments.webhook_subscriptions (merchant_id);

-- Delivery attempt log — one row per delivery attempt per payment event.
-- Supports auditing and retry visibility.
CREATE TABLE IF NOT EXISTS payments.webhook_delivery_logs
(
    id              TEXT        NOT NULL,
    subscription_id TEXT        NOT NULL,
    payment_id      TEXT        NOT NULL,
    event_type      TEXT        NOT NULL,
    payload         TEXT        NOT NULL,
    status          TEXT        NOT NULL,   -- DELIVERED, FAILED
    http_status     INT,
    error_message   TEXT,
    attempt_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_webhook_delivery_logs PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_webhook_delivery_logs_payment_id
    ON payments.webhook_delivery_logs (payment_id);

CREATE INDEX IF NOT EXISTS idx_webhook_delivery_logs_subscription_id
    ON payments.webhook_delivery_logs (subscription_id);
