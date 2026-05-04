package com.atomicpay.payment.reporting.repository;

import com.atomicpay.payment.entity.PaymentOrder;
import com.atomicpay.payment.refund.entity.Refund;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface RefundReportingRepository extends JpaRepository<Refund, String> {

    @Query("SELECT p.currency, SUM(r.amount) FROM Refund r " +
           "JOIN PaymentOrder p ON p.id = r.paymentOrderId " +
           "WHERE r.merchantId = :merchantId " +
           "AND r.status = com.atomicpay.payment.refund.entity.Refund.Status.SUCCEEDED " +
           "AND r.requestedAt BETWEEN :from AND :to " +
           "GROUP BY p.currency")
    List<Object[]> succeededVolumeGroupedByCurrency(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("SELECT COUNT(r) FROM Refund r " +
           "WHERE r.merchantId = :merchantId " +
           "AND r.requestedAt BETWEEN :from AND :to")
    long countInPeriod(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("SELECT COUNT(r) FROM Refund r " +
           "WHERE r.merchantId = :merchantId " +
           "AND r.status = com.atomicpay.payment.refund.entity.Refund.Status.SUCCEEDED " +
           "AND r.requestedAt BETWEEN :from AND :to")
    long countSucceededInPeriod(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("SELECT r FROM Refund r " +
           "WHERE r.merchantId = :merchantId " +
           "AND r.requestedAt BETWEEN :from AND :to " +
           "ORDER BY r.requestedAt DESC")
    Page<Refund> findByMerchantAndPeriod(
            @Param("merchantId") String merchantId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);
}
