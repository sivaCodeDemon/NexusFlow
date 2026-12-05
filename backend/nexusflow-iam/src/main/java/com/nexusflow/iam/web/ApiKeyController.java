package com.nexusflow.iam.web;

import com.nexusflow.common.error.ApiException;
import com.nexusflow.common.tenant.TenantContext;
import com.nexusflow.iam.domain.ApiKey;
import com.nexusflow.iam.domain.ApiKeyRepository;
import com.nexusflow.iam.service.AuthService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Machine-credential management. Plaintext key is shown exactly once. */
@RestController
@RequestMapping("/api/v1/api-keys")
@PreAuthorize("hasAuthority('org.write')")
public class ApiKeyController {

    private final ApiKeyRepository apiKeys;
    private final AuthService auth;

    public ApiKeyController(ApiKeyRepository apiKeys, AuthService auth) {
        this.apiKeys = apiKeys;
        this.auth = auth;
    }

    public record CreateRequest(@NotBlank String name, List<String> scopes) {}

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateRequest body) {
        var principal = TenantContext.current().orElseThrow();
        String raw = auth.issueApiKey(principal.tenantId(), principal.organizationId(),
                body.name(), body.scopes() == null ? List.of("asset.read") : body.scopes());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("apiKey", raw));
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        UUID tenantId = TenantContext.tenantId();
        if (tenantId == null) throw ApiException.notFound("Tenant", "current");
        return apiKeys.findByTenantIdAndRevokedAtIsNull(tenantId).stream()
                .map(k -> Map.<String, Object>of(
                        "id", k.getId().toString(),
                        "name", k.getName(),
                        "scopes", k.getScopes(),
                        "revoked", k.getRevokedAt() != null))
                .toList();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revoke(@PathVariable UUID id) {
        UUID tenantId = TenantContext.tenantId();
        ApiKey key = apiKeys.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("Api key", id));
        key.revoke();
        apiKeys.save(key);
        return ResponseEntity.noContent().build();
    }
}
