package com.nexusflow.iam.web;

import com.nexusflow.common.tenant.TenantContext;
import com.nexusflow.iam.domain.User;
import com.nexusflow.iam.service.AuthService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Authentication endpoints. Controllers stay thin; all logic in AuthService. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    public record RegisterRequest(
            @NotBlank String tenantName,
            @NotBlank String orgName,
            @NotBlank String email,
            @NotBlank String fullName,
            @NotBlank String password) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password, String totp) {}
    public record RefreshRequest(@NotBlank String refreshToken) {}
    public record ResetRequestRequest(@NotBlank String email) {}
    public record ResetConfirmRequest(@NotBlank String token, @NotBlank String newPassword) {}

    /** Self-service registration: creates tenant, organization, admin user. */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest body) {
        User user = auth.register(body.tenantName(), body.orgName(), body.email(),
                body.fullName(), body.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "userId", user.getId().toString(),
                "tenantId", user.getTenantId().toString(),
                "orgId", user.getOrganizationId().toString(),
                "email", user.getEmail()));
    }

    /**
     * Login. Tenant comes from the X-Tenant-Id header (the UI resolves the
     * tenant at the login screen; emails are unique per tenant, not globally).
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest body,
                                    @RequestHeader("X-Tenant-Id") UUID tenantId,
                                    @RequestHeader(value = "X-Forwarded-For", required = false) String ip,
                                    @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        AuthService.LoginResult result = auth.login(tenantId, body.email(), body.password(),
                body.totp(), ip, userAgent);
        if (result.mfaRequired()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mfaRequired", true, "userId", result.userId().toString()));
        }
        return ResponseEntity.ok(Map.of(
                "accessToken", result.accessToken(),
                "refreshToken", result.refreshToken(),
                "roles", result.roles()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody RefreshRequest body) {
        AuthService.LoginResult result = auth.refresh(body.refreshToken());
        return ResponseEntity.ok(Map.of(
                "accessToken", result.accessToken(),
                "refreshToken", result.refreshToken(),
                "roles", result.roles()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String authorization) {
        auth.logout(authorization.substring(7));
        return ResponseEntity.noContent().build();
    }

    /**
     * Always 204 whether or not the email exists. In non-production profiles the
     * raw token is echoed in a header to exercise the flow until the
     * notification service lands (Phase 8).
     */
    @PostMapping("/password-reset/request")
    public ResponseEntity<?> requestReset(@RequestBody ResetRequestRequest body,
                                          @RequestHeader("X-Tenant-Id") UUID tenantId,
                                          @RequestHeader(value = "X-NexusFlow-Env", required = false) String env) {
        String raw = auth.requestPasswordReset(tenantId, body.email());
        HttpHeaders headers = new HttpHeaders();
        if (!"production".equalsIgnoreCase(env) && raw != null) {
            headers.set("X-Dev-Reset-Token", raw);
        }
        return ResponseEntity.noContent().headers(headers).build();
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmReset(@RequestBody ResetConfirmRequest body) {
        auth.confirmPasswordReset(body.token(), body.newPassword());
        return ResponseEntity.noContent().build();
    }

    /** Enrolls TOTP MFA for the current user. */
    @PostMapping("/mfa/enroll")
    public ResponseEntity<?> enrollMfa() {
        UUID userId = TenantContext.current()
                .map(TenantContext.Principal::userId)
                .orElseThrow(() -> new IllegalStateException("Authenticated user required"));
        return ResponseEntity.ok(auth.enrollMfa(userId));
    }

    /** Lists the effective permission authorities of the current principal. */
    @GetMapping("/me")
    public ResponseEntity<?> me() {
        return ResponseEntity.ok(Map.of(
                "tenantId", TenantContext.tenantId() == null ? "" : TenantContext.tenantId().toString(),
                "userId", TenantContext.current().map(TenantContext.Principal::userId).map(UUID::toString).orElse(""),
                "email", TenantContext.current().map(TenantContext.Principal::email).orElse(""),
                "roles", TenantContext.current().map(TenantContext.Principal::roles).orElse(List.of())));
    }
}
