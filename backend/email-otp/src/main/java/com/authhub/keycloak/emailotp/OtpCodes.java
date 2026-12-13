package com.authhub.keycloak.emailotp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/** Code generation and constant-time verification helpers. Uses only JDK primitives. */
public final class OtpCodes {
    private static final SecureRandom RANDOM = new SecureRandom();

    private OtpCodes() {}

    /** Uniformly random numeric code (no modulo bias: SecureRandom.nextInt(bound) is unbiased). */
    public static String generate(int digits) {
        if (digits < 6 || digits > 10) throw new IllegalArgumentException("digits must be 6..10");
        StringBuilder sb = new StringBuilder(digits);
        for (int i = 0; i < digits; i++) sb.append(RANDOM.nextInt(10));
        return sb.toString();
    }

    /** SHA-256 of salt + code, hex encoded. The plain code is never stored in the auth session. */
    public static String hash(String salt, String code) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt.getBytes(StandardCharsets.UTF_8));
            md.update((byte) ':');
            return HexFormat.of().formatHex(md.digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String newSalt() {
        byte[] b = new byte[16];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    public static boolean matches(String salt, String expectedHash, String candidate) {
        if (candidate == null || expectedHash == null || salt == null) return false;
        String trimmed = candidate.trim();
        if (!trimmed.matches("\\d{6,10}")) return false;
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.US_ASCII),
                hash(salt, trimmed).getBytes(StandardCharsets.US_ASCII));
    }
}
