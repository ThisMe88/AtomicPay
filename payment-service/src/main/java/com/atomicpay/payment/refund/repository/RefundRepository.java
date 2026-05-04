package com.atomicpay.payment.refund.repository;

import com.atomicpay.payment.refund.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, String> {

    List<Refund> findByPaymentOrderIdOrderByRequestedAtDesc(String paymentOrderId);

    Optional<Refund> findByIdAndMerchantId(String id, String merchantId);

    Optional<Refund> findByIdempotencyKey(String idempotencyKey);

    /** Sum of all non-failed refund amounts for a given payment order. */
    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM Refund r " +
           "WHERE r.paymentOrderId = :paymentOrderId " +
           "AND r.status <> com.atomicpay.payment.refund.entity.Refund.Status.FAILED")
    Long sumRefundedAmount(@Param("paymentOrderId") String paymentOrderId);
}
