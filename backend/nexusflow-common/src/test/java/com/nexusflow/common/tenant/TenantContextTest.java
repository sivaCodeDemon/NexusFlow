package com.nexusflow.common.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TenantContextTest {

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void principalRoundTrip() {
        var tenantId = UUID.randomUUID();
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        TenantContext.set(new TenantContext.Principal(
                tenantId, orgId, userId, "ops@example.com", List.of("INCIDENT_MANAGER")));

        assertThat(TenantContext.tenantId()).isEqualTo(tenantId);
        assertThat(TenantContext.hasRole("INCIDENT_MANAGER")).isTrue();
        assertThat(TenantContext.hasRole("AUDITOR")).isFalse();
        assertThat(TenantContext.current()).map(TenantContext.Principal::userId).hasValue(userId);
    }

    @Test
    void emptyWhenUnset() {
        assertThat(TenantContext.current()).isEmpty();
        assertThat(TenantContext.tenantId()).isNull();
        assertThat(TenantContext.hasRole("PLATFORM_ADMIN")).isFalse();
    }

    @Test
    void clearRemovesEverything() {
        TenantContext.set(new TenantContext.Principal(UUID.randomUUID(), null, UUID.randomUUID(),
                "x@example.com", List.of("READ_ONLY")));
        TenantContext.setTraceId("trace-1");

        TenantContext.clear();

        assertThat(TenantContext.current()).isEmpty();
        assertThat(TenantContext.traceId()).isNull();
    }
}
