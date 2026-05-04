package com.atomicpay.payment.reporting.service;

import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.refund.entity.Refund;
import com.atomicpay.payment.reporting.dto.DashboardSummary;
import com.atomicpay.payment.reporting.dto.DashboardSummary.CurrencyVolume;
import com.atomicpay.payment.reporting.dto.DashboardSummary.DailyBucket;
import com.atomicpay.payment.reporting.dto.RefundReport;
import com.atomicpay.payment.reporting.dto.TransactionReport;
import com.atomicpay.payment.reporting.dto.TransactionReport.StatusCount;
import com.atomicpay.payment.reporting.dto.TransactionReport.TransactionRow;
import com.atomicpay.payment.reporting.repository.PaymentReportingRepository;
import com.atomicpay.payment.reporting.repository.RefundReportingRepository;
import com.atomicpay.payment.reporting.repository.SubscriptionReportingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportingService {

    private final PaymentReportingRepository      paymentRepo;
    private final RefundReportingRepository        refundRepo;
    private final SubscriptionReportingRepository  subRepo;

    // ── Dashboard Summary ─────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public DashboardSummary getDashboardSummary(String merchantId, Instant from, Instant to) {

        // ── Payment counts by status ──────────────────────────────────
        List<Object[]> statusCounts = paymentRepo.countByStatus(merchantId, from, to);
        Map<String, Long> byStatus = statusCounts.stream()
                .collect(Collectors.toMap(
                        row -> ((PaymentOrder.Status) row[0]).name(),
                        row -> (Long) row[1]));

        long total      = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long captured   = byStatus.getOrDefault("CAPTURED", 0L);
        long failed     = byStatus.getOrDefault("FAILED", 0L);
        long pending    = byStatus.getOrDefault("PENDING", 0L) + byStatus.getOrDefault("PROCESSING", 0L);
        long cancelled  = byStatus.getOrDefault("CANCELLED", 0L);

        double successRate = total > 0 ? (captured * 100.0 / total) : 0.0;

        // ── Captured volume by currency ───────────────────────────────
        List<CurrencyVolume> capturedVolume = paymentRepo
                .capturedVolumeGroupedByCurrency(merchantId, from, to)
                .stream()
                .map(row -> new CurrencyVolume((String) row[0], (Long) row[1]))
                .toList();

        // ── Refund metrics ────────────────────────────────────────────
        long totalRefunds     = refundRepo.countInPeriod(merchantId, from, to);
        long succeededRefunds = refundRepo.countSucceededInPeriod(merchantId, from, to);
        List<CurrencyVolume> refundedVolume = refundRepo
                .succeededVolumeGroupedByCurrency(merchantId, from, to)
                .stream()
                .map(row -> new CurrencyVolume((String) row[0], (Long) row[1]))
                .toList();

        // ── Subscription counts ───────────────────────────────────────
        long activeSubs    = subRepo.countActive(merchantId);
        long pastDueSubs   = subRepo.countPastDue(merchantId);
        long cancelledSubs = subRepo.countCancelled(merchantId);

        // ── Daily time-series buckets ─────────────────────────────────
        List<DailyBucket> daily = paymentRepo.dailyBuckets(merchantId, from, to)
                .stream()
                .map(row -> new DailyBucket(
                        (String) row[0],
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue()))
                .toList();

        return new DashboardSummary(
                from, to,
                total, captured, failed, pending, cancelled,
                capturedVolume, Math.round(successRate * 100.0) / 100.0,
                totalRefunds, succeededRefunds, refundedVolume,
                activeSubs, pastDueSubs, cancelledSubs,
                daily
        );
    }

    // ── Transaction Report ────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public TransactionReport getTransactionReport(String merchantId, Instant from, Instant to,
                                                   int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<PaymentOrder> orderPage = paymentRepo.findByMerchantAndPeriod(merchantId, from, to, pageable);

        long totalCount = paymentRepo.countInPeriod(merchantId, from, to);

        List<CurrencyVolume> totalVolume = paymentRepo
                .capturedVolumeGroupedByCurrency(merchantId, from, to)
                .stream()
                .map(row -> new CurrencyVolume((String) row[0], (Long) row[1]))
                .toList();

        List<StatusCount> byStatus = paymentRepo.countByStatus(merchantId, from, to)
                .stream()
                .map(row -> new StatusCount(
                        ((PaymentOrder.Status) row[0]).name(),
                        (Long) row[1]))
                .toList();

        List<TransactionRow> rows = orderPage.getContent().stream()
                .map(o -> new TransactionRow(
                        o.getId(), o.getStatus().name(), o.getAmount(), o.getCurrency(),
                        o.getDescription(), o.getCustomerEmail(),
                        o.getExternalReference(), o.getSubscriptionId(),
                        o.getCreatedAt(), o.getProcessedAt()))
                .toList();

        return new TransactionReport(
                from, to,
                totalCount, totalVolume, byStatus,
                page, size, orderPage.getTotalPages(),
                rows
        );
    }

    // ── Refund Report ─────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public RefundReport getRefundReport(String merchantId, Instant from, Instant to,
                                        int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<Refund> refundPage = refundRepo.findByMerchantAndPeriod(merchantId, from, to, pageable);

        long totalCount = refundRepo.countInPeriod(merchantId, from, to);

        List<CurrencyVolume> totalVolume = refundRepo
                .succeededVolumeGroupedByCurrency(merchantId, from, to)
                .stream()
                .map(row -> new CurrencyVolume((String) row[0], (Long) row[1]))
                .toList();

        List<RefundReport.RefundRow> rows = refundPage.getContent().stream()
                .map(r -> new RefundReport.RefundRow(
                        r.getId(), r.getPaymentOrderId(), r.getAmount(),
                        r.getStatus().name(), r.getReason(),
                        r.getExternalReference(), r.getRequestedAt(), r.getProcessedAt()))
                .toList();

        return new RefundReport(
                from, to, totalCount, totalVolume,
                page, size, refundPage.getTotalPages(), rows
        );
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    /** Default window when no dates are supplied: last 30 days. */
    public static Instant defaultFrom() {
        return Instant.now().minus(30, ChronoUnit.DAYS);
    }

    public static Instant defaultTo() {
        return Instant.now();
    }
}
