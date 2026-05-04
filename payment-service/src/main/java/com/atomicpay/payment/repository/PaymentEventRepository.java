package com.atomicpay.payment.repository;

import com.atomicpay.payment.entity.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, String> {

    boolean existsByEventId(String eventId);

    /**
     * Idempotent insert — silently does nothing if eventId already exists.
     * Returns 1 if inserted, 0 if duplicate (already processed).
     */
    @Modifying
    @Query(value = """
            INSERT INTO payments.payment_events (event_id, payment_id, event_type, status, processed_at)
            VALUES (:eventId, :paymentId, :eventType, :status, NOW())
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("eventId")   String eventId,
            @Param("paymentId") String paymentId,
            @Param("eventType") String eventType,
            @Param("status")    String status
    );
}
