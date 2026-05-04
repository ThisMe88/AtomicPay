package com.atomicpay.payment.subscription.event;

import java.time.Instant;

/**
 * Published to "subscription.due" by the daily scheduler for every subscription
 * whose next_billing_date is today or earlier.
 * The SubscriptionBillingConsumer picks this up and creates a payment order.
 */
public record SubscriptionDueEvent(
        String  eventId,
        String  subscriptionId,
        String  invoiceId,
        String  merchantId,
        String  planId,
        Long    amount,
        String  currency,
        String  customerEmail,
        String  customerName,
        String  customerPhone,
        int     dunningAttempt,     // 0 = first try, 1+ = retry
        Instant billingPeriodStart,
        Instant billingPeriodEnd
) {}
