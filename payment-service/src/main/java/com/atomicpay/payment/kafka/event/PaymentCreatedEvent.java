package com.atomicpay.payment.kafka.event;

import java.time.Instant;

/**
 * Published to topic "payment.created" immediately after a payment order is persisted.
 * eventId == paymentId — used as the Kafka message key and idempotency guard.
 */
public record PaymentCreatedEvent(
        String eventId,
        String paymentId,
        String merchantId,
        Long   amount,
        String currency,
        String description,
        Instant createdAt
) {}
