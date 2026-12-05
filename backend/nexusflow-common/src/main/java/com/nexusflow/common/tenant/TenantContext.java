package com.nexusflow.common.tenant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Thread-scoped execution context holding the authenticated principal's
 * tenant/org scope, user identity, roles, and the current W3C trace id.
 *
 * <p>Populated by the gateway-validated JWT and the {@link TenantContextFilter};
 * read by repositories (mandatory tenant predicate) and by logging MDC.
 * Must be cleared at request end to avoid context bleed across pooled threads.
 */
public final class TenantContext {

    public record Principal(UUID tenantId, UUID organizationId, UUID userId, String email, List<String> roles) {}

    private static final ThreadLocal<Principal> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<String> TRACE_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> CORRELATION_ID = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(Principal principal) { CURRENT.set(principal); }
    public static void setTraceId(String traceId) { TRACE_ID.set(traceId); }
    public static void setCorrelationId(String correlationId) { CORRELATION_ID.set(correlationId); }

    public static Optional<Principal> current() { return Optional.ofNullable(CURRENT.get()); }

    /** Tenant id of the executing request, or null for platform-level (non-tenant) operations. */
    public static UUID tenantId() {
        return current().map(Principal::tenantId).orElse(null);
    }

    public static String traceId() { return TRACE_ID.get(); }
    public static String correlationId() { return CORRELATION_ID.get(); }

    public static boolean hasRole(String role) {
        return current().map(p -> p.roles().contains(role)).orElse(false);
    }

    /** Clears the whole context; called in a {@code finally} block by the filter. */
    public static void clear() {
        CURRENT.remove();
        TRACE_ID.remove();
        CORRELATION_ID.remove();
    }
}
