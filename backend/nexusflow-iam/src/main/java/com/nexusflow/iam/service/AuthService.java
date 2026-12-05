package com.nexusflow.iam.service;

import com.nexusflow.common.error.ApiException;
import com.nexusflow.common.error.ErrorCode;
import com.nexusflow.iam.api.TenantProvisioningPort;
import com.nexusflow.iam.domain.*;
import com.nexusflow.iam.security.PasswordHasher;
import com.nexusflow.iam.security.TokenService;
import com.nexusflow.iam.security.TotpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Authentication and account lifecycle: registration, login (with MFA gate),
 * refresh, logout, password reset, MFA enrollment, API keys. All credential
 * material is hashed before persistence; reset emails are delivered through
 * the Notification port (stub in Phase 2, real channels in Phase 8).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration RESET_TTL = Duration.ofMinutes(30);

    private final UserRepository users;
    private final RoleRepository roles;
    private final SessionRepository sessions;
    private final PasswordResetTokenRepository resets;
    private final ApiKeyRepository apiKeys;
    private final TenantProvisioningPort provisioning;
    private final PasswordHasher passwordHasher = new PasswordHasher();
    private final TotpService totp = new TotpService();
    private final TokenService tokens;
    /** Opaque-token hashing (access/refresh/API keys/reset tokens). */
    private final BCryptPasswordEncoder tokenHasher = new BCryptPasswordEncoder();

    public AuthService(UserRepository users, RoleRepository roles, SessionRepository sessions,
                       PasswordResetTokenRepository resets, ApiKeyRepository apiKeys,
                       TenantProvisioningPort provisioning, TokenService tokens) {
        this.users = users;
        this.roles = roles;
        this.sessions = sessions;
        this.resets = resets;
        this.apiKeys = apiKeys;
        this.provisioning = provisioning;
        this.tokens = tokens;
    }

    // ---------------------------------------------------------------- registration

    /** Self-service registration: provisions tenant + org, creates the ORG_ADMIN. */
    @Transactional
    public User register(String tenantName, String orgName, String email, String fullName, String password) {
        if (PasswordHasher.policyViolations(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                    "Password must be 12+ chars with upper, lower and digit");
        }
        var provisioned = provisioning.provisionTenantWithOrganization(tenantName, orgName);
        if (users.existsByTenantIdAndEmailAndDeletedAtIsNull(provisioned.tenantId(), email)) {
            throw ApiException.conflict("Email already registered in this tenant");
        }
        User user = User.register(provisioned.tenantId(), provisioned.organizationId(),
                email, fullName, passwordHasher.hash(password));
        Role orgAdmin = roles.findByName("ORG_ADMIN")
                .orElseThrow(() -> new IllegalStateException("Role seed missing"));
        user.assignRole(orgAdmin, UserRole.Scope.ORG, provisioned.organizationId());
        return users.save(user);
    }

    /** Admin-created user within an existing tenant. */
    @Transactional
    public User createUser(UUID tenantId, UUID orgId, String email, String fullName, String password,
                           String roleName) {
        if (users.existsByTenantIdAndEmailAndDeletedAtIsNull(tenantId, email)) {
            throw ApiException.conflict("Email already registered in this tenant");
        }
        if (PasswordHasher.policyViolations(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                    "Password must be 12+ chars with upper, lower and digit");
        }
        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                        "Unknown role: " + roleName));
        User user = User.register(tenantId, orgId, email, fullName, passwordHasher.hash(password));
        user.assignRole(role, UserRole.Scope.ORG, orgId);
        return users.save(user);
    }

    // ---------------------------------------------------------------- login / tokens

    /** Returns access+refresh, or an MFA challenge when the user enrolled MFA. */
    @Transactional
    public LoginResult login(UUID tenantId, String email, String password, String totpCode,
                             String ip, String userAgent) {
        User user = users.findByTenantIdAndEmailAndDeletedAtIsNull(tenantId, email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                        "Invalid credentials"));

        if (!passwordHasher.matches(password, user.getPasswordHash())) {
            log.warn("Failed login tenant={} email={}", tenantId, email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                    "Invalid credentials");
        }
        if (user.isMfaEnabled()) {
            if (totpCode == null || totpCode.isBlank()) {
                return LoginResult.mfaRequired(user.getId());
            }
            if (!totp.verify(user.getMfaSecret(), totpCode)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                        "Invalid MFA code");
            }
        }
        return openSession(user, ip, userAgent);
    }

    private LoginResult openSession(User user, String ip, String userAgent) {
        List<String> roleNames = user.getRoles().stream()
                .map(r -> r.getRole().getName()).distinct().toList();
        String access = tokens.issueAccessToken(new TokenService.Claims(
                user.getId(), user.getTenantId(), user.getOrganizationId(), user.getEmail(), roleNames));
        String refresh = tokens.issueRefreshToken();
        sessions.save(Session.open(user.getId(), tokenHasher(access), tokenHasher(refresh),
                Instant.now().plusSeconds(tokens.refreshTtlSeconds()), ip, userAgent));
        return LoginResult.tokens(access, refresh, roleNames);
    }

    /** Refresh rotation: old refresh token is single-use. */
    @Transactional
    public LoginResult refresh(String refreshToken) {
        Session session = sessions.findByRefreshHashAndRevokedAtIsNull(tokenHasher(refreshToken))
                .filter(Session::isUsable)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                        "Refresh token invalid or expired"));
        session.revoke(); // rotation: the presented token dies now
        User user = users.findById(session.getUserId())
                .filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                        "Session owner no longer active"));
        return openSession(user, null, null);
    }

    /** Logout revokes the session bound to this access token. */
    @Transactional
    public void logout(String accessToken) {
        sessions.findByTokenHashAndRevokedAtIsNull(tokenHasher(accessToken))
                .ifPresent(Session::revoke);
    }

    public record LoginResult(boolean mfaRequired, UUID userId, String accessToken,
                              String refreshToken, List<String> roles) {
        static LoginResult mfaRequired(UUID userId) {
            return new LoginResult(true, userId, null, null, null);
        }
        static LoginResult tokens(String access, String refresh, List<String> roles) {
            return new LoginResult(false, null, access, refresh, roles);
        }
    }

    // ---------------------------------------------------------------- password reset

    /** Always returns without revealing whether the email exists. */
    @Transactional
    public String requestPasswordReset(UUID tenantId, String email) {
        var user = users.findByTenantIdAndEmailAndDeletedAtIsNull(tenantId, email);
        if (user.isEmpty()) {
            return null; // indistinguishable from success
        }
        String raw = UUID.randomUUID() + "-" + UUID.randomUUID();
        resets.save(PasswordResetToken.issue(user.get().getId(), tokenHasher(raw),
                Instant.now().plus(RESET_TTL)));
        // Notification port delivers the email (Phase 8); logged now for dev.
        log.info("Password reset token issued (dev delivery) tenant={} user={}",
                tenantId, user.get().getId());
        return raw;
    }

    @Transactional
    public void confirmPasswordReset(String rawToken, String newPassword) {
        if (PasswordHasher.policyViolations(newPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                    "Password must be 12+ chars with upper, lower and digit");
        }
        PasswordResetToken token = resets.findByTokenHash(tokenHasher(rawToken))
                .filter(PasswordResetToken::usable)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                        "Reset token invalid or expired"));
        User user = users.findById(token.getUserId())
                .orElseThrow(() -> ApiException.notFound("User", token.getUserId()));
        token.consume();
        user.changePassword(passwordHasher.hash(newPassword));
        // Kill all sessions of this user on password change.
        sessions.findByUserIdAndRevokedAtIsNull(user.getId()).forEach(Session::revoke);
    }

    // ---------------------------------------------------------------- MFA

    @Transactional
    public Map<String, String> enrollMfa(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User", userId));
        String secret = totp.generateSecret();
        user.enableMfa(secret);
        return Map.of("secret", secret, "uri", totp.enrollmentUri(secret, user.getEmail()));
    }

    // ---------------------------------------------------------------- API keys

    /** Returns the plaintext key once; only the hash is persisted. */
    @Transactional
    public String issueApiKey(UUID tenantId, UUID orgId, String name, List<String> scopes) {
        String raw = "nfx_" + HexFormat.of().formatHex(
                MessageDigestHolder.random32());
        apiKeys.save(ApiKey.issue(tenantId, orgId, name, tokenHasher(raw), scopes, null));
        return raw;
    }

    /** Resolves an API key to its tenant for the request filter. */
    @Transactional
    public ApiKey validateApiKey(String rawKey) {
        return apiKeys.findByKeyHashAndRevokedAtIsNull(tokenHasher(rawKey))
                .filter(ApiKey::usable)
                .orElse(null);
    }

    static final class MessageDigestHolder {
        static byte[] random32() {
            byte[] b = new byte[32];
            new java.security.SecureRandom().nextBytes(b);
            return b;
        }
        private MessageDigestHolder() {}
    }
}

