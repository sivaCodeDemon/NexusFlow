package com.nexusflow.iam.security;

import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Argon2id hashing (19 MiB memory, 2 iterations, 1 thread — OWASP-aligned).
 * The encoder is stateless and thread-safe.
 */
public final class PasswordHasher {

    private final PasswordEncoder encoder = new Argon2PasswordEncoder(16, 32, 1, 19456, 2);

    public String hash(String raw) {
        return encoder.encode(raw);
    }

    public boolean matches(String raw, String hash) {
        return encoder.matches(raw, hash);
    }

    /** Minimum policy: 12+ chars, upper, lower, digit. */
    public static boolean policyViolations(String raw) {
        if (raw == null || raw.length() < 12) return true;
        return !(raw.matches(".*[A-Z].*") && raw.matches(".*[a-z].*") && raw.matches(".*[0-9].*"));
    }
}
