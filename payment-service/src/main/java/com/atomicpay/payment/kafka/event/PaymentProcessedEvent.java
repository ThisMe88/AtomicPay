package com.atomicpay.payment.kafka.event;

import java.time.Instant;

/**
 * Published to topic "payment.processed" after the mock acquirer responds.
 * Downstream consumers (Phase 3 webhooks) listen on this topic.
 */
public record PaymentProcessedEvent(
        String  eventId,
        String  paymentId,
        String  merchantId,
        String  status,               // "CAPTURED" or "FAILED"
        String  externalReference,    // acquirer reference ID
        String  failureReason,        // null when CAPTURED
        Instant processedAt
) {}
