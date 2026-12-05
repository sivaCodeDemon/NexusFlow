package com.nexusflow.platform.web;

import com.nexusflow.common.tenant.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Minimal Phase 1 surface: system identity + a tenant-context smoke endpoint.
 * Domain REST APIs are added per phase with real behavior; no placeholder CRUD.
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    @GetMapping("/info")
    public Map<String, Object> info() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", "nexusflow-platform");
        info.put("version", "0.1.0-SNAPSHOT");
        info.put("phase", 1);
        info.put("time", Instant.now().toString());
        return info;
    }

    /** Verifies the tenant context pipeline (gateway headers → TenantContext). */
    @GetMapping("/context")
    public ResponseEntity<Map<String, Object>> context() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tenantId", TenantContext.tenantId());
        body.put("organizationId", TenantContext.current().map(TenantContext.Principal::organizationId).orElse(null));
        body.put("userId", TenantContext.current().map(TenantContext.Principal::userId).orElse(null));
        body.put("roles", TenantContext.current().map(TenantContext.Principal::roles).orElse(java.util.List.of()));
        body.put("traceId", TenantContext.traceId());
        return ResponseEntity.ok(body);
    }
}
