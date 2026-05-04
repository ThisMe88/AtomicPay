-- Phase 5: Subscription & Recurring Payments

-- ── Plans ──────────────────────────────────────────────────────────────────
-- A reusable billing template created by a merchant.
CREATE TABLE IF NOT EXISTS payments.plans
(
    id              TEXT        NOT NULL,
    merchant_id     TEXT        NOT NULL,
    name            TEXT        NOT NULL,
    description     TEXT,
    amount          BIGINT      NOT NULL CHECK (amount > 0),
    currency        VARCHAR(3)  NOT NULL,
    interval        TEXT        NOT NULL,   -- DAILY, WEEKLY, MONTHLY, YEARLY
    trial_days      INT         NOT NULL DEFAULT 0,
    active          BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_plans PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_plans_merchant_id ON payments.plans (merchant_id);

-- ── Subscriptions ──────────────────────────────────────────────────────────
-- One row per customer subscription to a plan.
CREATE TABLE IF NOT EXISTS payments.subscriptions
(
    id                  TEXT        NOT NULL,
    merchant_id         TEXT        NOT NULL,
    plan_id             TEXT        NOT NULL REFERENCES payments.plans(id),
    customer_email      TEXT        NOT NULL,
    customer_name       TEXT,
    customer_phone      TEXT,
    status              TEXT        NOT NULL DEFAULT 'TRIAL',
    -- TRIAL, ACTIVE, PAST_DUE, CANCELLED, EXPIRED
    current_period_start TIMESTAMPTZ NOT NULL,
    current_period_end   TIMESTAMPTZ NOT NULL,
    next_billing_date   TIMESTAMPTZ NOT NULL,
    trial_ends_at       TIMESTAMPTZ,
    cancelled_at        TIMESTAMPTZ,
    dunning_attempt     INT         NOT NULL DEFAULT 0,  -- consecutive failed charge attempts
    idempotency_key     TEXT        UNIQUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_subscriptions PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_subscriptions_merchant_id   ON payments.subscriptions (merchant_id);
CREATE INDEX IF NOT EXISTS idx_subscriptions_plan_id       ON payments.subscriptions (plan_id);
CREATE INDEX IF NOT EXISTS idx_subscriptions_next_billing  ON payments.subscriptions (next_billing_date)
    WHERE status IN ('ACTIVE', 'PAST_DUE');

-- ── Invoices ───────────────────────────────────────────────────────────────
-- One row per billing cycle attempt. Links subscription → payment order.
CREATE TABLE IF NOT EXISTS payments.invoices
(
    id               TEXT        NOT NULL,
    subscription_id  TEXT        NOT NULL REFERENCES payments.subscriptions(id),
    merchant_id      TEXT        NOT NULL,
    payment_order_id TEXT,       -- NULL until payment order is created
    amount           BIGINT      NOT NULL,
    currency         VARCHAR(3)  NOT NULL,
    status           TEXT        NOT NULL DEFAULT 'PENDING',
    -- PENDING, PAID, FAILED, VOID
    billing_period_start TIMESTAMPTZ NOT NULL,
    billing_period_end   TIMESTAMPTZ NOT NULL,
    attempt_count    INT         NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_invoices PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_invoices_subscription_id  ON payments.invoices (subscription_id);
CREATE INDEX IF NOT EXISTS idx_invoices_payment_order_id ON payments.invoices (payment_order_id);

-- ── Link payment orders back to subscriptions ──────────────────────────────
ALTER TABLE payments.payment_orders
    ADD COLUMN IF NOT EXISTS subscription_id TEXT,
    ADD COLUMN IF NOT EXISTS invoice_id      TEXT;
