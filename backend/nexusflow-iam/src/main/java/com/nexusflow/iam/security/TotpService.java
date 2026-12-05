package com.nexusflow.iam.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base32;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/**
 * RFC 6238 TOTP (SHA-1, 6 digits, 30s step) for MFA. Implemented directly —
 * no third-party dependency, fully unit-testable against RFC vectors.
 */
public class TotpService {

    private static final Base32 BASE32 = new Base32();
    private static final long STEP_SECONDS = 30;


    /** Generates a fresh 20-byte (160-bit) base32 secret. */
    public String generateSecret() {
        byte[] bytes = new byte[20];
        new SecureRandom().nextBytes(bytes);
        return BASE32.encodeToString(bytes).replace("=", "");
    }

    /** Current 6-digit code for a base32 secret. */
    public String currentCode(String secret) {
        return codeAt(secret, System.currentTimeMillis() / 1000);
    }

    public String codeAt(String secret, long unixSeconds) {
        long step = unixSeconds / STEP_SECONDS;
        byte[] key = BASE32.decode(secret);
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            return "%06d".formatted(binary % 1_000_000);
        } catch (Exception e) {
            throw new IllegalStateException("TOTP computation failed", e);
        }
    }

    /** Verifies with a ±1 step window for clock drift. */
    public boolean verify(String secret, String code) {
        long now = System.currentTimeMillis() / 1000;
        for (long t = now - STEP_SECONDS; t <= now + STEP_SECONDS; t += STEP_SECONDS) {
            if (codeAt(secret, t).equals(code)) return true;
        }
        return false;
    }

    /** otpauth:// URI for authenticator app enrollment. */
    public String enrollmentUri(String secret, String email) {
        return "otpauth://totp/NexusFlow:" + email + "?secret=" + secret + "&issuer=NexusFlow";
    }
}
