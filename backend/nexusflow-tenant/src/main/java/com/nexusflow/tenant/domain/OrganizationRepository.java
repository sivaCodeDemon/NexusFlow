package com.nexusflow.tenant.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    /** Tenant-scoped finders only: an org is never addressable across tenants. */
    Optional<Organization> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<Organization> findByTenantIdAndDeletedAtIsNull(UUID tenantId);

    boolean existsByTenantIdAndSlug(UUID tenantId, String slug);
}
