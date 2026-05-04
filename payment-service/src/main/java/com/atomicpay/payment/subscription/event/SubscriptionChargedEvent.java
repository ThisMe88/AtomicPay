package com.atomicpay.payment.subscription.event;

import java.time.Instant;

/**
 * Published to "subscription.charged" after the subscription billing consumer
 * creates + processes the payment order.
 * Used for downstream notifications and audit.
 */
public record SubscriptionChargedEvent(
        String  eventId,
        String  subscriptionId,
        String  invoiceId,
        String  paymentOrderId,
        String  merchantId,
        String  status,         // PAID or FAILED
        Long    amount,
        String  currency,
        int     dunningAttempt,
        Instant chargedAt
) {}
