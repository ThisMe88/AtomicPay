package com.atomicpay.payment.reporting.repository;

import com.atomicpay.payment.entity.PaymentOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface PaymentReportingRepository extends JpaRepository<PaymentOrder, String> {

    // ── Counts by status ───────────────────────────────────────────────────

    @Query("SELECT p.status, COUNT(p) FROM PaymentOrder p " +
           "WHERE p.merchantId = :merchantId " +
           "AND p.createdAt BETWEEN :from AND :to " +
           "GROUP BY p.status")
    List<Object[]> countByStatus(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    // ── Captured volume grouped by currency ───────────────────────────────

    @Query("SELECT p.currency, SUM(p.amount) FROM PaymentOrder p " +
           "WHERE p.merchantId = :merchantId " +
           "AND p.status = 'CAPTURED' " +
           "AND p.createdAt BETWEEN :from AND :to " +
           "GROUP BY p.currency")
    List<Object[]> capturedVolumeGroupedByCurrency(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    // ── Daily buckets (date string, count, captured sum) ──────────────────

    @Query(value = """
            SELECT TO_CHAR(created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD') AS day,
                   COUNT(*)                                              AS total,
                   COALESCE(SUM(CASE WHEN status = 'CAPTURED' THEN amount ELSE 0 END), 0) AS captured_amount
            FROM payments.payment_orders
            WHERE merchant_id = :merchantId
              AND created_at BETWEEN :from AND :to
            GROUP BY day
            ORDER BY day
            """, nativeQuery = true)
    List<Object[]> dailyBuckets(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    // ── Paginated transaction list ─────────────────────────────────────────

    @Query("SELECT p FROM PaymentOrder p " +
           "WHERE p.merchantId = :merchantId " +
           "AND p.createdAt BETWEEN :from AND :to " +
           "ORDER BY p.createdAt DESC")
    Page<PaymentOrder> findByMerchantAndPeriod(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);

    // ── Simple count helpers ───────────────────────────────────────────────

    @Query("SELECT COUNT(p) FROM PaymentOrder p " +
           "WHERE p.merchantId = :merchantId " +
           "AND p.createdAt BETWEEN :from AND :to")
    long countInPeriod(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);
}
