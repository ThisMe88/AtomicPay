-- Phase 6: Reporting & Dashboard
-- Add composite indexes to support efficient merchant-scoped date-range analytics.

-- Fix V1 CHECK constraint to include CANCELLED status added in Phase 4.
ALTER TABLE payments.payment_orders
    DROP CONSTRAINT IF EXISTS chk_payment_orders_status;

ALTER TABLE payments.payment_orders
    ADD CONSTRAINT chk_payment_orders_status CHECK (
        status IN ('PENDING','PROCESSING','AUTHORIZED','CAPTURED','FAILED','REFUNDED','CANCELLED')
    );

-- Composite index: most reports filter by merchant_id + date range
CREATE INDEX IF NOT EXISTS idx_payment_orders_merchant_created
    ON payments.payment_orders (merchant_id, created_at DESC);

-- Index for currency-based grouping per merchant
CREATE INDEX IF NOT EXISTS idx_payment_orders_merchant_currency
    ON payments.payment_orders (merchant_id, currency);

-- Refund reporting: merchant + date
CREATE INDEX IF NOT EXISTS idx_refunds_merchant_requested
    ON payments.refunds (merchant_id, requested_at DESC);

-- Subscription reporting: merchant + status
CREATE INDEX IF NOT EXISTS idx_subscriptions_merchant_status
    ON payments.subscriptions (merchant_id, status);
