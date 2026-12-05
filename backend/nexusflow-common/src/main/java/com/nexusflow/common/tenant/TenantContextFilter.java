package com.nexusflow.common.tenant;

import com.nexusflow.common.error.ApiException;
import com.nexusflow.common.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Populates {@link TenantContext} and the logging MDC for every request.
 *
 * <p>In Phase 1 the principal is derived from trusted headers injected by the
 * gateway (X-User-Id, X-Tenant-Id, ...). In Phase 2 the gateway starts
 * validating JWTs and re-issues these headers as a signed internal claim
 * set, so the platform never accepts them from outside the edge.
 */
@Component
@Order(10)
public class TenantContextFilter extends OncePerRequestFilter {

    public static final String H_TENANT = "X-Tenant-Id";
    public static final String H_ORG = "X-Org-Id";
    public static final String H_USER = "X-User-Id";
    public static final String H_EMAIL = "X-User-Email";
    public static final String H_ROLES = "X-User-Roles";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String traceId = headerOrGenerate(request, "X-Trace-Id");
        try {
            TenantContext.setTraceId(traceId);
            TenantContext.setCorrelationId(headerOrGenerate(request, "X-Correlation-Id"));
            MDC.put("traceId", traceId);
            MDC.put("tenantId", request.getHeader(H_TENANT));

            if (request.getHeader(H_USER) != null) {
                List<String> roles = splitRoles(request.getHeader(H_ROLES));
                TenantContext.set(new TenantContext.Principal(
                        parseUuid(request.getHeader(H_TENANT)),
                        parseUuid(request.getHeader(H_ORG)),
                        parseUuid(request.getHeader(H_USER)),
                        request.getHeader(H_EMAIL),
                        roles));
            }
            response.setHeader("X-Trace-Id", traceId);
            chain.doFilter(request, response);
        } catch (ApiException ex) {
            // Let the handler advice render it; this filter only guards context cleanup.
            response.setStatus(ex.status().value());
            response.setContentType("application/problem+json");
            response.getWriter().write(
                    "{\"code\":\"%s\",\"detail\":\"%s\"}".formatted(ex.code().code(), ex.getMessage()));
        } finally {
            TenantContext.clear();
            MDC.clear();
        }
    }

    private static List<String> splitRoles(String header) {
        if (header == null || header.isBlank()) return List.of();
        return List.of(header.split(","));
    }

    private static UUID parseUuid(String value) {
        return value == null || value.isBlank() ? null : UUID.fromString(value);
    }

    private static String headerOrGenerate(HttpServletRequest request, String header) {
        String value = request.getHeader(header);
        return value != null && !value.isBlank() ? value : UUID.randomUUID().toString();
    }
}
