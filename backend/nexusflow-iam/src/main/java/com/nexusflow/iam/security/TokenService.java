package com.nexusflow.iam.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Issues short-lived HS256 access tokens carrying the tenant/org/role claims,
 * and opaque refresh tokens (random ids; the hash is stored in the sessions
 * table). The signing key comes from env (JWT_SIGNING_KEY) — never code.
 */
@Service
public class TokenService {

    private final SecretKey key;
    private final Duration accessTokenTtl;
    private final Duration refreshTokenTtl;

    public TokenService(@Value("${nexusflow.jwt.signing-key}") String signingKey,
                        @Value("${nexusflow.jwt.access-ttl-seconds:900}") long accessTtl,
                        @Value("${nexusflow.jwt.refresh-ttl-seconds:28800}") long refreshTtl) {
        byte[] bytes = signingKey.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT signing key must be at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTokenTtl = Duration.ofSeconds(accessTtl);
        this.refreshTokenTtl = Duration.ofSeconds(refreshTtl);
    }

    public record Claims(UUID userId, UUID tenantId, UUID orgId, String email, List<String> roles) {}

    public String issueAccessToken(Claims claims) {
        Map<String, Object> body = new HashMap<>();
        body.put("uid", claims.userId().toString());
        body.put("tid", claims.tenantId().toString());
        body.put("oid", claims.orgId() == null ? "" : claims.orgId().toString());
        body.put("email", claims.email());
        body.put("roles", claims.roles());
        return Jwts.builder()
                .subject(claims.email())
                .claims(body)
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plus(accessTokenTtl)))
                .signWith(key)
                .compact();
    }

    /** Parses and validates; returns empty on invalid/expired. */
    public java.util.Optional<Claims> parseAccessToken(String token) {
        try {
            Claims jwt = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
            UUID orgId = jwt.get("oid", String.class) == null || jwt.get("oid", String.class).isBlank()
                    ? null : UUID.fromString(jwt.get("oid", String.class));
            @SuppressWarnings("unchecked")
            List<String> roles = (List<String>) jwt.get("roles", List.class);
            return java.util.Optional.of(new Claims(
                    UUID.fromString(jwt.get("uid", String.class)),
                    UUID.fromString(jwt.get("tid", String.class)),
                    orgId,
                    jwt.getSubject(),
                    roles == null ? List.of() : List.copyOf(roles)));
        } catch (Exception e) {
            return java.util.Optional.empty();
        }
    }

    /** Opaque refresh token (JWT-shaped id is not needed; random is safer to rotate). */
    public String issueRefreshToken() {
        return UUID.randomUUID() + "-" + UUID.randomUUID();
    }

    public long refreshTtlSeconds() { return refreshTokenTtl.toSeconds(); }
    public long accessTtlSeconds() { return accessTokenTtl.toSeconds(); }
}
