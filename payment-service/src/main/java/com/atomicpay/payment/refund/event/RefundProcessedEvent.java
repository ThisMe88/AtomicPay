package com.atomicpay.payment.refund.event;

import java.time.Instant;

/**
 * Published to topic "refund.processed" after the mock acquirer responds.
 * Downstream: triggers webhook notification to merchant.
 */
public record RefundProcessedEvent(
        String  eventId,
        String  refundId,
        String  paymentOrderId,
        String  merchantId,
        Long    amount,
        String  status,             // SUCCEEDED or FAILED
        String  externalReference,
        String  failureReason,
        Instant processedAt
) {}
