package com.atomicpay.payment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.Map;

public record CreatePaymentRequest(
        @NotNull
        @Positive(message = "Amount must be a positive integer in minor units (e.g. paise, cents)")
        Long amount,

        @NotBlank
        @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO 4217 code")
        String currency,

        @Size(max = 255)
        String description,

        @Valid
        CustomerDto customer,

        Map<String, Object> metadata
) {}
