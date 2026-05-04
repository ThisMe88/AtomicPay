package com.atomicpay.payment.refund.dto;

import com.atomicpay.payment.refund.entity.Refund;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RefundResponse(
        String  refundId,
        String  paymentOrderId,
        Long    amount,
        String  status,
        String  reason,
        String  externalReference,
        String  failureReason,
        Instant requestedAt,
        Instant processedAt
) {
    public static RefundResponse from(Refund r) {
        return new RefundResponse(
                r.getId(),
                r.getPaymentOrderId(),
                r.getAmount(),
                r.getStatus().name(),
                r.getReason(),
                r.getExternalReference(),
                r.getFailureReason(),
                r.getRequestedAt(),
                r.getProcessedAt()
        );
    }
}
