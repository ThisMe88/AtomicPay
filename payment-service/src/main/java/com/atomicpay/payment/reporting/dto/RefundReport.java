package com.atomicpay.payment.reporting.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

/** Returned by GET /v1/reports/refunds */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RefundReport(
        Instant  periodStart,
        Instant  periodEnd,
        long     totalCount,
        List<DashboardSummary.CurrencyVolume> totalVolume,
        int      page,
        int      pageSize,
        long     totalPages,
        List<RefundRow> refunds
) {
    public record RefundRow(
            String  refundId,
            String  paymentOrderId,
            Long    amount,
            String  status,
            String  reason,
            String  externalReference,
            Instant requestedAt,
            Instant processedAt
    ) {}
}
