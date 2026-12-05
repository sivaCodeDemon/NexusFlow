package com.nexusflow.tenant.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** An organization (customer unit) inside a tenant. */
@Entity
@Table(name = "organizations")
public class Organization {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 100)
    private String slug;

    @Column(length = 100)
    private String industry;

    @Column(name = "data_residency", nullable = false, length = 30)
    private String dataResidency = "EU";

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

    protected Organization() {}

    public static Organization create(UUID tenantId, String name, String slug, String industry,
                                      String dataResidency) {
        Organization o = new Organization();
        o.id = UUID.randomUUID();
        o.tenantId = tenantId;
        o.name = name;
        o.slug = slug == null ? slugify(name) : slug;
        o.industry = industry;
        o.dataResidency = dataResidency == null ? "EU" : dataResidency;
        return o;
    }

    static String slugify(String name) {
        return name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
    public String getIndustry() { return industry; }
    public String getDataResidency() { return dataResidency; }
    public Instant getDeletedAt() { return deletedAt; }
}
