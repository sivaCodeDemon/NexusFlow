package com.nexusflow.iam.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashVerifiesAndSalts() {
        String h1 = hasher.hash("SuperSecret123");
        String h2 = hasher.hash("SuperSecret123");

        assertThat(hasher.matches("SuperSecret123", h1)).isTrue();
        assertThat(hasher.matches("WrongPassword1", h1)).isFalse();
        assertThat(h1).isNotEqualTo(h2); // unique salt per hash
        assertThat(h1).startsWith("$argon2id$");
    }

    @Test
    void policyEnforced() {
        assertThat(PasswordHasher.policyViolations("short1A")).isTrue();       // too short
        assertThat(PasswordHasher.policyViolations("alllowercase123!")).isTrue(); // no upper
        assertThat(PasswordHasher.policyViolations("NOLOWERCASE123!")).isTrue();  // no lower
        assertThat(PasswordHasher.policyViolations("NoDigitsHere!!")).isTrue();   // no digit
        assertThat(PasswordHasher.policyViolations("Valid1Password")).isFalse();
    }
}
