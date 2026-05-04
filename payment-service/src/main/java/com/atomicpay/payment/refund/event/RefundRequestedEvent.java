package com.atomicpay.payment.refund.event;

import java.time.Instant;

/**
 * Published to topic "refund.requested" when a merchant initiates a refund.
 * The RefundEventConsumer picks this up, calls the mock acquirer, and updates DB.
 */
public record RefundRequestedEvent(
        String  eventId,
        String  refundId,
        String  paymentOrderId,
        String  merchantId,
        Long    amount,
        String  currency,
        String  reason,
        Instant requestedAt
) {}
