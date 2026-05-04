package com.atomicpay.payment.reporting.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/**
 * Pageable transaction report — returned by GET /v1/reports/transactions.
 * Includes aggregate totals for the queried window plus a page of individual rows.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransactionReport(
        Instant  periodStart,
        Instant  periodEnd,

        // ── Aggregates ────────────────────────────────────────────────
        long     totalCount,
        List<DashboardSummary.CurrencyVolume> totalVolume,
        List<StatusCount> byStatus,

        // ── Paginated rows ────────────────────────────────────────────
        int      page,
        int      pageSize,
        long     totalPages,
        List<TransactionRow> transactions
) {
    public record StatusCount(String status, long count) {}

    public record TransactionRow(
            String  paymentId,
            String  status,
            Long    amount,
            String  currency,
            String  description,
            String  customerEmail,
            String  externalReference,
            String  subscriptionId,
            Instant createdAt,
            Instant processedAt
    ) {}
}
