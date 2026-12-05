package com.nexusflow.tenant.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {

    Optional<Tenant> findByIdAndDeletedAtIsNull(UUID id);

    Optional<Tenant> findByNameAndDeletedAtIsNull(String name);

    List<Tenant> findByDeletedAtIsNull();
}
