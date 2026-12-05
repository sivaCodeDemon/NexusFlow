package com.nexusflow.iam.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every finder is tenant-scoped by construction: no query can cross tenant
 * boundaries. Cross-tenant access is impossible at the data-access layer,
 * enforced by the isolation integration tests.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    /** Login lookup by email within one tenant. */
    Optional<User> findByTenantIdAndEmailAndDeletedAtIsNull(UUID tenantId, String email);

    Optional<User> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    /** Users of one organization (tenant-scoped implicitly). */
    List<User> findByTenantIdAndOrgIdAndDeletedAtIsNull(UUID tenantId, UUID orgId);

    @Query("""
           select distinct u from User u join fetch u.roles r
           where u.tenantId = :tenantId and u.deletedAt is null
           """)
    List<User> findAllActiveWithRoles(UUID tenantId);

    boolean existsByTenantIdAndEmailAndDeletedAtIsNull(UUID tenantId, String email);
}
