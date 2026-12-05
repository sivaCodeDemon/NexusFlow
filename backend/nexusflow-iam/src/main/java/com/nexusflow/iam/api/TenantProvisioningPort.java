package com.nexusflow.iam.api;

import java.util.UUID;

/**
 * Port (DIP): IAM needs tenant/org containers when registering the first
 * admin user, but tenancy is a separate bounded context. The tenant module
 * implements this; the implementation returns the created container ids.
 */
public interface TenantProvisioningPort {

    record ProvisionedTenant(UUID tenantId, UUID organizationId) {}

    /** Creates a tenant and its primary organization. */
    ProvisionedTenant provisionTenantWithOrganization(String tenantName, String organizationName);
}
