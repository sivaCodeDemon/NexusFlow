package com.nexusflow.iam.web;

import com.nexusflow.common.error.ApiException;
import com.nexusflow.common.error.ErrorCode;
import com.nexusflow.common.tenant.TenantContext;
import com.nexusflow.iam.domain.User;
import com.nexusflow.iam.domain.UserRepository;
import com.nexusflow.iam.service.AuthService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * User administration. Reads the tenant from the authenticated context
 * (never from the request), so cross-tenant listing is structurally impossible.
 */
@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasAuthority('user.read')")
public class UserController {

    private final UserRepository users;
    private final AuthService auth;

    public UserController(UserRepository users, AuthService auth) {
        this.users = users;
        this.auth = auth;
    }

    public record CreateRequest(@NotBlank String email, @NotBlank String fullName,
                                @NotBlank String password, @NotBlank String role) {}

    private Map<String, Object> dto(User u) {
        return Map.of(
                "id", u.getId().toString(),
                "email", u.getEmail(),
                "fullName", u.getFullName() == null ? "" : u.getFullName(),
                "orgId", u.getOrganizationId() == null ? "" : u.getOrganizationId().toString(),
                "roles", u.getRoles().stream().map(r -> r.getRole().getName()).distinct().toList(),
                "mfaEnabled", u.isMfaEnabled(),
                "status", u.getStatus());
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        UUID tenantId = requireTenantId();
        return users.findAllActiveWithRoles(tenantId).stream().map(this::dto).toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('user.write')")
    public ResponseEntity<?> create(@RequestBody CreateRequest body) {
        var principal = TenantContext.current().orElseThrow();
        User user = auth.createUser(principal.tenantId(), principal.organizationId(),
                body.email(), body.fullName(), body.password(), body.role());
        return ResponseEntity.status(HttpStatus.CREATED).body(dto(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable UUID id) {
        UUID tenantId = requireTenantId();
        User user = users.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("User", id));
        return ResponseEntity.ok(dto(user));
    }

    private UUID requireTenantId() {
        UUID tenantId = TenantContext.tenantId();
        if (tenantId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.TENANT_REQUIRED,
                    "A tenant-scoped principal is required");
        }
        return tenantId;
    }
}
