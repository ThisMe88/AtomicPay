-- Phase 4: Refunds and Voids

-- Track total amount already refunded to prevent over-refunding.
ALTER TABLE payments.payment_orders
    ADD COLUMN IF NOT EXISTS amount_refunded BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS cancelled_at    TIMESTAMPTZ;

-- One row per refund request. Partial refunds are supported.
-- DB-level constraint: sum(amount) per payment_order_id <= payment_orders.amount
-- enforced in application layer via SELECT FOR UPDATE before insert.
CREATE TABLE IF NOT EXISTS payments.refunds
(
    id                TEXT        NOT NULL,
    payment_order_id  TEXT        NOT NULL REFERENCES payments.payment_orders(id),
    merchant_id       TEXT        NOT NULL,
    amount            BIGINT      NOT NULL CHECK (amount > 0),
    reason            TEXT,
    status            TEXT        NOT NULL DEFAULT 'PENDING',  -- PENDING, PROCESSING, SUCCEEDED, FAILED
    idempotency_key   TEXT        UNIQUE,
    external_reference TEXT,
    failure_reason    TEXT,
    requested_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at      TIMESTAMPTZ,
    CONSTRAINT pk_refunds PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_refunds_payment_order_id
    ON payments.refunds (payment_order_id);

CREATE INDEX IF NOT EXISTS idx_refunds_merchant_id
    ON payments.refunds (merchant_id);
