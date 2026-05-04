package com.atomicpay.auth.dto;

public record RegisterResponse(
        String userId,
        String merchantId,
        String apiKey,
        String warning
) {
    public static RegisterResponse of(String userId, String merchantId, String apiKey) {
        return new RegisterResponse(userId, merchantId, apiKey,
                "Store your API key securely. It will not be shown again.");
    }
}
