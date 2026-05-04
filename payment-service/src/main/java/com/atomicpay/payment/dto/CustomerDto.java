package com.atomicpay.payment.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;

public record CustomerDto(
        @Email String email,
        @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$", message = "Invalid phone number format")
        String phone,
        String name
) {}
