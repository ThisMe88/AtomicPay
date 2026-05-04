package com.atomicpay.auth.dto;

import java.time.Instant;

public record MeResponse(
        String userId,
        String email,
        String role,
        String merchantId,
        String businessName,
        String merchantStatus,
        String apiKeyPrefix,
        Instant createdAt
) {}
