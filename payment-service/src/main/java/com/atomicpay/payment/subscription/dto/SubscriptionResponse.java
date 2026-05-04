package com.atomicpay.payment.subscription.dto;

import com.atomicpay.payment.subscription.entity.Subscription;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SubscriptionResponse(
        String  id,
        String  merchantId,
        String  planId,
        String  customerEmail,
        String  customerName,
        String  customerPhone,
        String  status,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        Instant nextBillingDate,
        Instant trialEndsAt,
        Instant cancelledAt,
        int     dunningAttempt,
        Instant createdAt
) {
    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(
                s.getId(), s.getMerchantId(), s.getPlanId(),
                s.getCustomerEmail(), s.getCustomerName(), s.getCustomerPhone(),
                s.getStatus().name(),
                s.getCurrentPeriodStart(), s.getCurrentPeriodEnd(),
                s.getNextBillingDate(), s.getTrialEndsAt(), s.getCancelledAt(),
                s.getDunningAttempt(), s.getCreatedAt());
    }
}
