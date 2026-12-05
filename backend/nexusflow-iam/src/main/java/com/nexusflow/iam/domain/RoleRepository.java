package com.nexusflow.iam.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    Optional<Role> findByName(String name);

    /** Permission codes granted to a role (via the role_permissions join). */
    @Query(value = """
            select p.code from role_permissions rp
            join permissions p on p.id = rp.permission_id
            where rp.role_id = :roleId
            """, nativeQuery = true)
    List<String> permissionCodes(UUID roleId);
}
