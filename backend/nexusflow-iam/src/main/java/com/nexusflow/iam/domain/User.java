package com.nexusflow.iam.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * User aggregate root. Belongs to exactly one tenant and (optionally) one
 * organization; roles are attached via {@link UserRole} with scope.
 * Soft-deleted (deleted_at) — never hard-deleted, for audit continuity.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "org_id")
    private UUID organizationId;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "full_name", length = 200)
    private String fullName;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** Base32 TOTP secret; encrypted at rest (envelope encryption in prod, KMS). */
    @Column(name = "mfa_secret", length = 64)
    private String mfaSecret;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<UserRole> roles = new ArrayList<>();

    @Version
    private long version;

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    protected User() {}

    public static User register(UUID tenantId, UUID organizationId, String email, String fullName,
                                String passwordHash) {
        User u = new User();
        u.id = UUID.randomUUID();
        u.tenantId = tenantId;
        u.organizationId = organizationId;
        u.email = email.toLowerCase();
        u.fullName = fullName;
        u.passwordHash = passwordHash;
        return u;
    }

    public void assignRole(Role role, UserRole.Scope scope, UUID scopeId) {
        boolean exists = roles.stream().anyMatch(r ->
                r.getRole() == role && r.getScope() == scope && r.getScopeId().equals(scopeId));
        if (!exists) {
            roles.add(new UserRole(this, role, scope, scopeId));
        }
    }

    public boolean hasRole(Role role) {
        return roles.stream().anyMatch(r -> r.getRole().equals(role));
    }

    public void changePassword(String newHash) { this.passwordHash = newHash; }
    public void enableMfa(String secret) { this.mfaSecret = secret; this.mfaEnabled = true; }
    public void softDelete() { this.deletedAt = Instant.now(); }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getOrganizationId() { return organizationId; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public String getPasswordHash() { return passwordHash; }
    public String getMfaSecret() { return mfaSecret; }
    public boolean isMfaEnabled() { return mfaEnabled; }
    public String getStatus() { return status; }
    public List<UserRole> getRoles() { return roles; }
    public Instant getDeletedAt() { return deletedAt; }
}
