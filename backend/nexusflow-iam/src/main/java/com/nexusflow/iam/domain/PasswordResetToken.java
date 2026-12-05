package com.nexusflow.iam.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Single-use password reset token (hash at rest, 30-minute TTL). */
@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 128)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected PasswordResetToken() {}

    public static PasswordResetToken issue(UUID userId, String tokenHash, Instant expiresAt) {
        PasswordResetToken t = new PasswordResetToken();
        t.id = UUID.randomUUID();
        t.userId = userId;
        t.tokenHash = tokenHash;
        t.expiresAt = expiresAt;
        return t;
    }

    public boolean usable() {
        return usedAt == null && expiresAt.isAfter(Instant.now());
    }

    public void consume() { this.usedAt = Instant.now(); }

    public UUID getUserId() { return userId; }
    public String getTokenHash() { return tokenHash; }
}
