package com.nexusflow.tenant.web;

import com.nexusflow.common.error.ApiException;
import com.nexusflow.common.tenant.TenantContext;
import com.nexusflow.tenant.domain.Organization;
import com.nexusflow.tenant.domain.OrganizationRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Organization management, always tenant-scoped from the security context. */
@RestController
@RequestMapping("/api/v1/organizations")
@PreAuthorize("hasAuthority('org.read')")
public class OrganizationController {

    private final OrganizationRepository organizations;

    public OrganizationController(OrganizationRepository organizations) {
        this.organizations = organizations;
    }

    public record CreateRequest(@NotBlank String name, String industry, String dataResidency) {}

    private Map<String, Object> dto(Organization o) {
        return Map.of(
                "id", o.getId().toString(),
                "name", o.getName(),
                "slug", o.getSlug(),
                "industry", o.getIndustry() == null ? "" : o.getIndustry(),
                "dataResidency", o.getDataResidency());
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        UUID tenantId = TenantContext.tenantId();
        return organizations.findByTenantIdAndDeletedAtIsNull(tenantId).stream().map(this::dto).toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('org.write')")
    public ResponseEntity<?> create(@RequestBody CreateRequest body) {
        UUID tenantId = TenantContext.tenantId();
        if (organizations.existsByTenantIdAndSlug(tenantId,
                Organization.create(tenantId, body.name(), null, null, null).getSlug())) {
            throw ApiException.conflict("Organization slug already exists in this tenant");
        }
        Organization saved = organizations.save(Organization.create(
                tenantId, body.name(), null, body.industry(), body.dataResidency()));
        return ResponseEntity.status(HttpStatus.CREATED).body(dto(saved));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable UUID id) {
        UUID tenantId = TenantContext.tenantId();
        Organization org = organizations.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("Organization", id));
        return ResponseEntity.ok(dto(org));
    }
}
