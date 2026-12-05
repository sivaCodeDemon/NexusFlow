package com.nexusflow.iam.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Server-side session (opaque access+refresh hashes), revocable on logout. */
@Entity
@Table(name = "sessions")
public class Session {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 128)
    private String tokenHash;

    @Column(name = "refresh_hash", nullable = false, unique = true, length = 128)
    private String refreshHash;

    @Column(length = 64)
    private String ip;

    @Column(name = "user_agent", length = 400)
    private String userAgent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected Session() {}

    public static Session open(UUID userId, String tokenHash, String refreshHash,
                               Instant expiresAt, String ip, String userAgent) {
        Session s = new Session();
        s.id = UUID.randomUUID();
        s.userId = userId;
        s.tokenHash = tokenHash;
        s.refreshHash = refreshHash;
        s.expiresAt = expiresAt;
        s.ip = ip;
        s.userAgent = userAgent;
        return s;
    }

    public boolean isUsable() {
        return revokedAt == null && expiresAt.isAfter(Instant.now());
    }

    public void revoke() { this.revokedAt = Instant.now(); }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getTokenHash() { return tokenHash; }
    public String getRefreshHash() { return refreshHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
}
