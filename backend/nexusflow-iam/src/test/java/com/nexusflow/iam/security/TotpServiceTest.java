package com.nexusflow.iam.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TotpServiceTest {

    private final TotpService totp = new TotpService();

    /**
     * RFC 6238 SHA-1 test secret (base32 of "12345678901234567890") and the
     * published T=59 vector, truncated to 6 digits.
     */
    private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    void matchesRfcVector() {
        assertThat(totp.codeAt(RFC_SECRET, 59)).isEqualTo("287082");
    }

    @Test
    void codesChangeOverTime() {
        String atZero = totp.codeAt(RFC_SECRET, 0);
        String atNextStep = totp.codeAt(RFC_SECRET, 30);
        assertThat(atZero).isNotEqualTo(atNextStep);
    }

    @Test
    void verifyAcceptsCurrentCode() {
        String secret = totp.generateSecret();
        String code = totp.currentCode(secret);
        assertThat(totp.verify(secret, code)).isTrue();
    }

    @Test
    void verifyRejectsWrongCode() {
        String secret = totp.generateSecret();
        assertThat(totp.verify(secret, "000000")).isFalse();
    }

    @Test
    void generatedSecretsAreDistinctAndBase32() {
        assertThat(totp.generateSecret()).isNotEqualTo(totp.generateSecret());
        assertThat(totp.generateSecret()).matches("[A-Z2-7]+");
    }

    @Test
    void enrollmentUriHasIssuerAndAccount() {
        String secret = totp.generateSecret();
        String uri = totp.enrollmentUri(secret, "ops@example.com");
        assertThat(uri).startsWith("otpauth://totp/NexusFlow:ops@example.com?")
                .contains("secret=" + secret)
                .contains("issuer=NexusFlow");
    }
}
