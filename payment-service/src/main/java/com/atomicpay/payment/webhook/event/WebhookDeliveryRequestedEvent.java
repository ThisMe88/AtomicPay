package com.atomicpay.payment.webhook.event;

import java.time.Instant;

/**
 * Published to topic "webhook.dispatch" after a payment is processed.
 * The WebhookDispatcher consumes this and POSTs to the merchant's registered URL.
 */
public record WebhookDeliveryRequestedEvent(
        String  eventId,        // unique ULID for this delivery request
        String  paymentId,
        String  merchantId,
        String  status,         // CAPTURED or FAILED
        String  externalReference,
        String  failureReason,
        Instant processedAt
) {}
