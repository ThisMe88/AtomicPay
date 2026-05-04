package com.atomicpay.payment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Idempotency log for the Kafka consumer.
 * One row is inserted per successfully processed Kafka event.
 * INSERT ... ON CONFLICT DO NOTHING prevents duplicate processing
 * if the same message is delivered more than once.
 */
@Entity
@Table(name = "payment_events", schema = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentEvent {

    @Id
    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(name = "payment_id", nullable = false)
    private String paymentId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "processed_at", nullable = false)
    @Builder.Default
    private Instant processedAt = Instant.now();
}
