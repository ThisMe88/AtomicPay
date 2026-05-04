-- Payments schema: payment orders and idempotency cache

CREATE SCHEMA IF NOT EXISTS payments;

CREATE TABLE IF NOT EXISTS payments.payment_orders
(
    id              TEXT        NOT NULL,
    merchant_id     TEXT        NOT NULL,
    amount          BIGINT      NOT NULL,
    currency        VARCHAR(3)  NOT NULL,
    status          TEXT        NOT NULL DEFAULT 'PENDING',
    description     TEXT,
    customer_email  TEXT,
    customer_phone  TEXT,
    customer_name   TEXT,
    metadata        JSONB,
    idempotency_key TEXT,
    version         INT         NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_payment_orders PRIMARY KEY (id),
    CONSTRAINT uq_payment_orders_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_payment_orders_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_orders_status CHECK (
        status IN ('PENDING', 'PROCESSING', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'REFUNDED')
    )
);

CREATE INDEX IF NOT EXISTS idx_payment_orders_merchant_id ON payments.payment_orders (merchant_id);
CREATE INDEX IF NOT EXISTS idx_payment_orders_status      ON payments.payment_orders (status);
CREATE INDEX IF NOT EXISTS idx_payment_orders_created_at  ON payments.payment_orders (created_at DESC);

-- Stores serialised HTTP responses keyed by idempotency key to guarantee at-most-once semantics
CREATE TABLE IF NOT EXISTS payments.idempotency_cache
(
    cache_key       TEXT        NOT NULL,
    merchant_id     TEXT        NOT NULL,
    response_status INT         NOT NULL,
    response_body   JSONB       NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at      TIMESTAMPTZ NOT NULL DEFAULT NOW() + INTERVAL '24 hours',
    CONSTRAINT pk_idempotency_cache PRIMARY KEY (cache_key)
);

CREATE INDEX IF NOT EXISTS idx_idempotency_cache_expires ON payments.idempotency_cache (expires_at);
