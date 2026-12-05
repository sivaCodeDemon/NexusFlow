package com.nexusflow.iam.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * API key for machine access. Only the SHA-256 hash is stored; the plaintext
 * is shown once at creation ("nfx_" + 32 hex chars). Scopes are permission
 * codes from the same matrix as roles.
 */
@Entity
@Table(name = "api_keys")
public class ApiKey {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "org_id")
    private UUID organizationId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "key_hash", nullable = false, length = 128)
    private String keyHash;

    @Column(columnDefinition = "jsonb")
    private String scopes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected ApiKey() {}

    public static ApiKey issue(UUID tenantId, UUID orgId, String name, String keyHash,
                               List<String> scopes, Instant expiresAt) {
        ApiKey k = new ApiKey();
        k.id = UUID.randomUUID();
        k.tenantId = tenantId;
        k.organizationId = orgId;
        k.name = name;
        k.keyHash = keyHash;
        k.scopes = "[" + scopes.stream().map(s -> "\"" + s + "\"").reduce((a, b) -> a + "," + b).orElse("") + "]";
        k.expiresAt = expiresAt;
        return k;
    }

    public boolean usable() {
        return revokedAt == null && (expiresAt == null || expiresAt.isAfter(Instant.now()));
    }

    public void revoke() { this.revokedAt = Instant.now(); }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getOrganizationId() { return organizationId; }
    public String getName() { return name; }
    public String getKeyHash() { return keyHash; }
    public String getScopes() { return scopes; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
}
