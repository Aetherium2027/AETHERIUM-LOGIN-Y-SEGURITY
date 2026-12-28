package io.aetherium.login.auth;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

/** AES-256-GCM encryption for TOTP seeds. Key must be supplied outside the repository. */
public final class TotpSecretCipher {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec key;

    public TotpSecretCipher(String base64Key) {
        if (base64Key == null || base64Key.isBlank())
            throw new IllegalStateException("Missing AETHERIUM_TOTP_KEY environment variable");
        byte[] raw;
        try { raw = Base64.getDecoder().decode(base64Key); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("AETHERIUM_TOTP_KEY must be Base64", ex); }
        if (raw.length != 32) throw new IllegalArgumentException("AETHERIUM_TOTP_KEY must decode to exactly 32 bytes");
        this.key = new SecretKeySpec(raw, "AES");
        java.util.Arrays.fill(raw, (byte) 0);
    }

    public String encrypt(byte[] plaintext) {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(plaintext);
            byte[] packed = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, packed, 0, nonce.length);
            System.arraycopy(encrypted, 0, packed, nonce.length, encrypted.length);
            return Base64.getEncoder().encodeToString(packed);
        } catch (Exception ex) { throw new IllegalStateException("TOTP encryption failed", ex); }
    }

    public byte[] decrypt(String encoded) {
        try {
            byte[] packed = Base64.getDecoder().decode(encoded);
            if (packed.length < 29) throw new IllegalArgumentException("Invalid encrypted TOTP seed");
            byte[] nonce = java.util.Arrays.copyOfRange(packed, 0, 12);
            byte[] ciphertext = java.util.Arrays.copyOfRange(packed, 12, packed.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            return cipher.doFinal(ciphertext);
        } catch (Exception ex) { throw new IllegalStateException("TOTP decryption failed", ex); }
    }
}
