package com.nexusflow.platform.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import com.nexusflow.common.error.GlobalExceptionHandler;
import com.nexusflow.common.tenant.TenantContextFilter;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Verifies the tenant-context filter populates TenantContext from edge headers
 * and that trace ids are echoed back to the caller.
 */
@WebMvcTest(SystemController.class)
@Import({TenantContextFilter.class, GlobalExceptionHandler.class})
class SystemControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void contextReflectsEdgeHeaders() throws Exception {
        var tenant = UUID.randomUUID();
        var org = UUID.randomUUID();
        var user = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/system/context")
                        .header("X-Tenant-Id", tenant.toString())
                        .header("X-Org-Id", org.toString())
                        .header("X-User-Id", user.toString())
                        .header("X-User-Email", "ops@example.com")
                        .header("X-User-Roles", "INCIDENT_MANAGER,OPERATIONS_ENGINEER")
                        .header("X-Trace-Id", "trace-42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").value(tenant.toString()))
                .andExpect(jsonPath("$.organizationId").value(org.toString()))
                .andExpect(jsonPath("$.userId").value(user.toString()))
                .andExpect(jsonPath("$.traceId").value("trace-42"))
                .andExpect(jsonPath("$.roles[0]").value("INCIDENT_MANAGER"));
    }

    @Test
    void anonymousRequestYieldsEmptyContext() throws Exception {
        mockMvc.perform(get("/api/v1/system/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantId").doesNotExist())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void traceIdGeneratedWhenMissing() throws Exception {
        mockMvc.perform(get("/api/v1/system/context"))
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void infoEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("nexusflow-platform"))
                .andExpect(jsonPath("$.phase").value(1));
    }
}
