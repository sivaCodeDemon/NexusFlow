package com.nexusflow.iam.security;

import com.nexusflow.common.tenant.TenantContext;
import com.nexusflow.iam.domain.ApiKey;
import com.nexusflow.iam.domain.RoleRepository;
import com.nexusflow.iam.domain.SessionRepository;
import com.nexusflow.iam.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Request authentication: bearer JWT (validated + session-checked + revoked)
 * or API key (hashed lookup). On success it installs:
 * <ul>
 *   <li>the Spring Security context with ROLE_* and permission authorities</li>
 *   <li>the {@link TenantContext} used by every tenant-scoped query</li>
 * </ul>
 * Permissions are expanded from the role's DB matrix; a Redis cache lands
 * with the performance phase.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final TokenService tokens;
    private final SessionRepository sessions;
    private final RoleRepository roles;
    private final AuthService authService;
    private final BCryptPasswordEncoder tokenHasher = new BCryptPasswordEncoder();

    public JwtAuthenticationFilter(TokenService tokens, SessionRepository sessions,
                                   RoleRepository roles, AuthService authService) {
        this.tokens = tokens;
        this.sessions = sessions;
        this.roles = roles;
        this.authService = authService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String apiKeyHeader = request.getHeader("X-API-Key");
        if (apiKeyHeader != null && !apiKeyHeader.isBlank()) {
            ApiKey key = authService.validateApiKey(apiKeyHeader);
            if (key != null) {
                TenantContext.set(new TenantContext.Principal(key.getTenantId(), key.getOrganizationId(),
                        null, "api-key:" + key.getName(), List.of()));
                authenticate("api-key", authoritiesFromScopes(key));
            }
        } else {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                tokens.parseAccessToken(header.substring(7)).ifPresent(claims -> {
                    boolean sessionValid = sessions
                            .findByTokenHashAndRevokedAtIsNull(tokenHasher.encode(header.substring(7)))
                            .filter(s -> s.getUserId().equals(claims.userId()) && s.isUsable())
                            .isPresent();
                    if (sessionValid) {
                        TenantContext.set(new TenantContext.Principal(claims.tenantId(), claims.orgId(),
                                claims.userId(), claims.email(), claims.roles()));
                        authenticate(claims.email(), authoritiesFromRoles(claims.roles()));
                    }
                });
            }
        }
        try {
            chain.doFilter(request, response);
        } finally {
            // TenantContext is also cleared by TenantContextFilter; clear here for safety
            // because this filter may have populated it before that filter's finally ran.
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(String principalName, List<SimpleGrantedAuthority> authorities) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principalName, null, authorities));
    }

    private List<SimpleGrantedAuthority> authoritiesFromRoles(List<String> roleNames) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        roleNames.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
        for (String roleName : roleNames) {
            roles.findByName(roleName).ifPresent(role ->
                    roles.permissionCodes(role.getId()).forEach(code ->
                            authorities.add(new SimpleGrantedAuthority(code))));
        }
        return authorities;
    }

    private List<SimpleGrantedAuthority> authoritiesFromScopes(ApiKey key) {
        List<SimpleGrantedAuthority> out = new ArrayList<>();
        out.add(new SimpleGrantedAuthority("ROLE_API_KEY"));
        // scopes stored as JSON array string, e.g. ["asset.read"]
        String s = key.getScopes().replaceAll("[\\[\\]\"]", "");
        for (String scope : s.split(",")) {
            if (!scope.isBlank()) {
                out.add(new SimpleGrantedAuthority(scope.trim()));
            }
        }
        return out;
    }
}
