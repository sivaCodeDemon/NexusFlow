package com.nexusflow.tenant.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Tenant root. The tenant id is the isolation boundary: every business row
 * carries tenant_id and repositories enforce it structurally.
 */
@Entity
@Table(name = "tenants")
public class Tenant {

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 30)
    private String plan = "STANDARD";

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "retention_days", nullable = false)
    private int retentionDays = 1095;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    private long version;

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    protected Tenant() {}

    public static Tenant create(String name) {
        Tenant t = new Tenant();
        t.id = UUID.randomUUID();
        t.name = name;
        return t;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getPlan() { return plan; }
    public String getStatus() { return status; }
    public int getRetentionDays() { return retentionDays; }
    public Instant getDeletedAt() { return deletedAt; }
}
