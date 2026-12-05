package com.nexusflow.iam.security;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenServiceTest {

    private TokenService service() {
        return new TokenService("0123456789abcdef0123456789abcdef", 60, 3600);
    }

    @Test
    void roundTripPreservesClaims() {
        var service = service();
        var claims = new TokenService.Claims(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "ops@example.com", List.of("ORG_ADMIN", "AUDITOR"));

        String token = service.issueAccessToken(claims);

        var parsed = service.parseAccessToken(token).orElseThrow();
        assertThat(parsed.userId()).isEqualTo(claims.userId());
        assertThat(parsed.tenantId()).isEqualTo(claims.tenantId());
        assertThat(parsed.orgId()).isEqualTo(claims.orgId());
        assertThat(parsed.email()).isEqualTo("ops@example.com");
        assertThat(parsed.roles()).containsExactly("ORG_ADMIN", "AUDITOR");
    }

    @Test
    void orgIdOptional() {
        var service = service();
        String token = service.issueAccessToken(new TokenService.Claims(
                UUID.randomUUID(), UUID.randomUUID(), null, "x@example.com", List.of("READ_ONLY")));

        assertThat(service.parseAccessToken(token)).map(TokenService.Claims::orgId).isEmpty();
    }

    @Test
    void tamperedTokenIsRejected() {
        var service = service();
        String token = service.issueAccessToken(new TokenService.Claims(
                UUID.randomUUID(), UUID.randomUUID(), null, "x@example.com", List.of()));
        String tampered = token.substring(0, token.length() - 5) + "AAAAA";
        assertThat(service.parseAccessToken(tampered)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        var shortLived = new TokenService("0123456789abcdef0123456789abcdef", -10, 3600);
        String token = shortLived.issueAccessToken(new TokenService.Claims(
                UUID.randomUUID(), UUID.randomUUID(), null, "x@example.com", List.of()));
        assertThat(shortLived.parseAccessToken(token)).isEmpty();
    }

    @Test
    void rejectsShortSigningKey() {
        assertThatThrownBy(() -> new TokenService("tooshort", 60, 3600))
                .isInstanceOf(IllegalStateException.class);
    }
}
