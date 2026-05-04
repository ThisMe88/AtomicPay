package com.atomicpay.payment.reporting.controller;

import com.atomicpay.payment.reporting.dto.DashboardSummary;
import com.atomicpay.payment.reporting.dto.RefundReport;
import com.atomicpay.payment.reporting.dto.TransactionReport;
import com.atomicpay.payment.reporting.service.ReportingService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Instant;

@RestController
@RequiredArgsConstructor
public class ReportingController {

    private final ReportingService reportingService;

    /**
     * GET /v1/dashboard/summary
     *
     * Query params (all optional):
     *   start  — ISO-8601 instant, default = now - 30 days
     *   end    — ISO-8601 instant, default = now
     */
    @GetMapping("/v1/dashboard/summary")
    public ResponseEntity<DashboardSummary> dashboardSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            Principal principal) {

        String merchantId = extractMerchantId(principal);
        Instant from = start != null ? start : ReportingService.defaultFrom();
        Instant to   = end   != null ? end   : ReportingService.defaultTo();

        return ResponseEntity.ok(reportingService.getDashboardSummary(merchantId, from, to));
    }

    /**
     * GET /v1/reports/transactions
     *
     * Query params:
     *   start, end — date window (default last 30 days)
     *   page       — 0-based page number (default 0)
     *   size       — page size (default 20, max 100)
     */
    @GetMapping("/v1/reports/transactions")
    public ResponseEntity<TransactionReport> transactionReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size,
            Principal principal) {

        String merchantId = extractMerchantId(principal);
        Instant from = start != null ? start : ReportingService.defaultFrom();
        Instant to   = end   != null ? end   : ReportingService.defaultTo();
        int safeSize = Math.min(size, 100);

        return ResponseEntity.ok(reportingService.getTransactionReport(merchantId, from, to, page, safeSize));
    }

    /**
     * GET /v1/reports/refunds
     *
     * Query params:
     *   start, end — date window
     *   page, size — pagination
     */
    @GetMapping("/v1/reports/refunds")
    public ResponseEntity<RefundReport> refundReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size,
            Principal principal) {

        String merchantId = extractMerchantId(principal);
        Instant from = start != null ? start : ReportingService.defaultFrom();
        Instant to   = end   != null ? end   : ReportingService.defaultTo();
        int safeSize = Math.min(size, 100);

        return ResponseEntity.ok(reportingService.getRefundReport(merchantId, from, to, page, safeSize));
    }

    private String extractMerchantId(Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth) {
            return (String) auth.getCredentials();
        }
        throw new IllegalStateException("Could not extract merchant context from token");
    }
}
