package com.atomicpay.common.util;

import java.security.SecureRandom;
import java.time.Instant;

/**
 * Generates Crockford Base32-encoded ULIDs (Universally Unique Lexicographically Sortable IDs).
 * Self-contained — no external dependencies.
 * Format: ttttttttttbbbbbbbbbbbbbbbb (10 timestamp chars + 16 random chars = 26 chars total)
 */
public final class UlidGenerator {

    private static final char[] CROCKFORD = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private UlidGenerator() {}

    public static String generate() {
        long timestamp = Instant.now().toEpochMilli();
        byte[] randomBytes = new byte[10];
        RANDOM.nextBytes(randomBytes);
        return encode(timestamp, randomBytes);
    }

    private static String encode(long timestamp, byte[] random) {
        char[] chars = new char[26];
        // 10 timestamp characters (48 bits, 5 bits each)
        chars[0]  = CROCKFORD[(int) ((timestamp >>> 45) & 0x1F)];
        chars[1]  = CROCKFORD[(int) ((timestamp >>> 40) & 0x1F)];
        chars[2]  = CROCKFORD[(int) ((timestamp >>> 35) & 0x1F)];
        chars[3]  = CROCKFORD[(int) ((timestamp >>> 30) & 0x1F)];
        chars[4]  = CROCKFORD[(int) ((timestamp >>> 25) & 0x1F)];
        chars[5]  = CROCKFORD[(int) ((timestamp >>> 20) & 0x1F)];
        chars[6]  = CROCKFORD[(int) ((timestamp >>> 15) & 0x1F)];
        chars[7]  = CROCKFORD[(int) ((timestamp >>> 10) & 0x1F)];
        chars[8]  = CROCKFORD[(int) ((timestamp >>>  5) & 0x1F)];
        chars[9]  = CROCKFORD[(int) ( timestamp         & 0x1F)];
        // 16 random characters (80 bits, 5 bits each)
        chars[10] = CROCKFORD[(random[0] & 0xFF) >>> 3];
        chars[11] = CROCKFORD[((random[0] & 0x07) << 2) | ((random[1] & 0xFF) >>> 6)];
        chars[12] = CROCKFORD[(random[1] & 0x3E) >>> 1];
        chars[13] = CROCKFORD[((random[1] & 0x01) << 4) | ((random[2] & 0xFF) >>> 4)];
        chars[14] = CROCKFORD[((random[2] & 0x0F) << 1) | ((random[3] & 0xFF) >>> 7)];
        chars[15] = CROCKFORD[(random[3] & 0x7C) >>> 2];
        chars[16] = CROCKFORD[((random[3] & 0x03) << 3) | ((random[4] & 0xFF) >>> 5)];
        chars[17] = CROCKFORD[random[4] & 0x1F];
        chars[18] = CROCKFORD[(random[5] & 0xFF) >>> 3];
        chars[19] = CROCKFORD[((random[5] & 0x07) << 2) | ((random[6] & 0xFF) >>> 6)];
        chars[20] = CROCKFORD[(random[6] & 0x3E) >>> 1];
        chars[21] = CROCKFORD[((random[6] & 0x01) << 4) | ((random[7] & 0xFF) >>> 4)];
        chars[22] = CROCKFORD[((random[7] & 0x0F) << 1) | ((random[8] & 0xFF) >>> 7)];
        chars[23] = CROCKFORD[(random[8] & 0x7C) >>> 2];
        chars[24] = CROCKFORD[((random[8] & 0x03) << 3) | ((random[9] & 0xFF) >>> 5)];
        chars[25] = CROCKFORD[random[9] & 0x1F];
        return new String(chars).toLowerCase();
    }

    public static String forUser()     { return "usr_" + generate(); }
    public static String forMerchant() { return "mrc_" + generate(); }
    public static String forPayment()  { return "pay_" + generate(); }
}
