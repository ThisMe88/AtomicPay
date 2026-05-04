package com.atomicpay.payment.reporting.dto;

import java.time.Instant;
import java.util.List;

/**
 * High-level merchant dashboard — returned by GET /v1/dashboard/summary.
 * Covers the last 30 days by default, or a custom window via query params.
 */
public record DashboardSummary(
        Instant  periodStart,
        Instant  periodEnd,

        // ── Payments ────────────────────────────────────────────────
        long     totalPayments,
        long     capturedPayments,
        long     failedPayments,
        long     pendingPayments,
        long     cancelledPayments,

        /** Total captured volume in minor units, across all currencies. */
        List<CurrencyVolume> capturedVolume,

        /** Success rate as a percentage (0–100). */
        double   successRate,

        // ── Refunds ─────────────────────────────────────────────────
        long     totalRefunds,
        long     succeededRefunds,
        List<CurrencyVolume> refundedVolume,

        // ── Subscriptions ────────────────────────────────────────────
        long     activeSubscriptions,
        long     pastDueSubscriptions,
        long     cancelledSubscriptions,

        // ── Time-series (daily buckets) ───────────────────────────────
        List<DailyBucket> dailyPayments
) {
    public record CurrencyVolume(String currency, long totalAmount) {}

    public record DailyBucket(String date, long count, long capturedAmount) {}
}
