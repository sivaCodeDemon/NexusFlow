package com.nexusflow.iam.domain;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Role assignment scoped to an organization (TENANT scope uses the tenant id
 * as scopeId). The seven platform roles are fixed reference data seeded in
 * V2; the permission matrix lives in role_permissions.
 */
@Entity
@Table(name = "user_roles",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "role_id", "scope", "scope_id"}))
public class UserRole {

    public enum Scope { TENANT, ORG, ASSET }

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Scope scope = Scope.ORG;

    @Column(name = "scope_id", nullable = false)
    private UUID scopeId;

    protected UserRole() {}

    public UserRole(User user, Role role, Scope scope, UUID scopeId) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.role = role;
        this.scope = scope;
        this.scopeId = scopeId;
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public Role getRole() { return role; }
    public Scope getScope() { return scope; }
    public UUID getScopeId() { return scopeId; }
}
