package io.aetherium.login.auth;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

public final class Totp {
    private static final SecureRandom RANDOM = new SecureRandom();
    private Totp() {}

    public static byte[] newSecret() {
        byte[] secret = new byte[20];
        RANDOM.nextBytes(secret);
        return secret;
    }

    public static String encodeSecret(byte[] secret) {
        return Base64.getEncoder().withoutPadding().encodeToString(secret);
    }

    public static boolean verify(byte[] secret, String code, long epochSeconds, int period, int window) {
        if (code == null || !code.matches("\\d{6}") || period < 1 || window < 0) return false;
        long counter = epochSeconds / period;
        for (int offset = -window; offset <= window; offset++) {
            if (constantTimeEquals(generate(secret, counter + offset), code)) return true;
        }
        return false;
    }

    private static String generate(byte[] secret, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] digest = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
            int offset = digest[digest.length - 1] & 0x0f;
            int binary = ((digest[offset] & 0x7f) << 24)
                    | ((digest[offset + 1] & 0xff) << 16)
                    | ((digest[offset + 2] & 0xff) << 8)
                    | (digest[offset + 3] & 0xff);
            return "%06d".formatted(binary % 1_000_000);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("TOTP provider unavailable", exception);
        }
    }

    private static boolean constantTimeEquals(String expected, String supplied) {
        return java.security.MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                supplied.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
}
