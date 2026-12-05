package com.nexusflow.tenant.service;

import com.nexusflow.iam.api.TenantProvisioningPort;
import com.nexusflow.tenant.domain.Organization;
import com.nexusflow.tenant.domain.OrganizationRepository;
import com.nexusflow.tenant.domain.Tenant;
import com.nexusflow.tenant.domain.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter implementing IAM's provisioning port: creates the tenant and the
 * primary organization in one transaction. Called during self-service
 * registration; platform admins can also provision directly via the
 * TenantService.
 */
@Service
@Transactional
public class TenantProvisioningAdapter implements TenantProvisioningPort {

    private final TenantRepository tenants;
    private final OrganizationRepository organizations;

    public TenantProvisioningAdapter(TenantRepository tenants, OrganizationRepository organizations) {
        this.tenants = tenants;
        this.organizations = organizations;
    }

    @Override
    public ProvisionedTenant provisionTenantWithOrganization(String tenantName, String organizationName) {
        if (tenants.findByNameAndDeletedAtIsNull(tenantName).isPresent()) {
            throw new IllegalArgumentException("Tenant name already in use");
        }
        Tenant tenant = tenants.save(Tenant.create(tenantName));
        Organization org = organizations.save(
                Organization.create(tenant.getId(), organizationName, null, null, "EU"));
        return new ProvisionedTenant(tenant.getId(), org.getId());
    }
}
