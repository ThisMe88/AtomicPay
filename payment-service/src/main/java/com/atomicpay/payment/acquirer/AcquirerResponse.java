package com.atomicpay.payment.acquirer;

/**
 * Simulated response from a payment acquirer / processor.
 */
public record AcquirerResponse(
        boolean approved,
        String  referenceId,   // acquirer's transaction reference
        String  failureReason  // null when approved
) {}
