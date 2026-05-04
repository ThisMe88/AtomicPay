package com.atomicpay.payment.subscription.dto;

import com.atomicpay.payment.subscription.entity.Plan;

import java.time.Instant;

public record PlanResponse(
        String       id,
        String       merchantId,
        String       name,
        String       description,
        Long         amount,
        String       currency,
        String       interval,
        int          trialDays,
        boolean      active,
        Instant      createdAt
) {
    public static PlanResponse from(Plan p) {
        return new PlanResponse(
                p.getId(), p.getMerchantId(), p.getName(), p.getDescription(),
                p.getAmount(), p.getCurrency(), p.getInterval().name(),
                p.getTrialDays(), p.isActive(), p.getCreatedAt());
    }
}
