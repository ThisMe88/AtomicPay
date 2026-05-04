package com.atomicpay.common.util;

import java.security.SecureRandom;
import java.util.Base64;

public final class ApiKeyGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String PREFIX_LABEL = "ak_live_";

    private ApiKeyGenerator() {}

    /**
     * Generates a new API key pair.
     * The full key is shown to the merchant once and never stored in plaintext.
     * Only the prefix (for fast DB lookup) and BCrypt hash are persisted.
     */
    public static GeneratedApiKey generate() {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        // First 8 chars of the encoded secret used as a readable suffix in the prefix
        String prefix = PREFIX_LABEL + secret.substring(0, 8);
        String fullKey = prefix + "." + secret;

        return new GeneratedApiKey(fullKey, prefix);
    }

    public record GeneratedApiKey(String fullKey, String prefix) {}
}
