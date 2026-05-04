package com.atomicpay.payment.subscription.dto;

import com.atomicpay.payment.subscription.entity.Plan;
import jakarta.validation.constraints.*;

public record CreatePlanRequest(
        @NotBlank(message = "name is required")
        String name,

        String description,

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be positive")
        Long amount,

        @NotBlank
        @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO 4217 code")
        String currency,

        @NotNull(message = "interval is required")
        Plan.Interval interval,

        @Min(0) int trialDays
) {}
