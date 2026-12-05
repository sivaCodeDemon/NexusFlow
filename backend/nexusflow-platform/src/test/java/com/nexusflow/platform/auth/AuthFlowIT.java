package com.nexusflow.platform.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.iam.domain.User;
import com.nexusflow.iam.domain.UserRepository;
import com.nexusflow.iam.security.TotpService;
import com.nexusflow.iam.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end Phase 2 verification against real PostgreSQL:
 * registration → login → authenticated calls → tenant isolation → MFA gate →
 * session refresh/rotation/revocation → password reset.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthFlowIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper json;
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    private final TotpService totp = new TotpService();

    private String suffix() { return UUID.randomUUID().toString().substring(0, 8); }

    // ---------------------------------------------------------------- helpers

    private record TenantContext(String tenantId, String orgId, String userId, String email) {}

    private TenantContext register(String label) throws Exception {
        String suffix = suffix();
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType("application/json")
                        .content("""
                                {"tenantName":"Tenant %s %s","orgName":"Org %s",
                                 "email":"admin@%s.test","fullName":"Admin %s",
                                 "password":"AdminPassw0rd1"}
                                """.formatted(label, suffix, label, suffix, label)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return new TenantContext(body.get("tenantId").asText(), body.get("orgId").asText(),
                body.get("userId").asText(), body.get("email").asText());
    }

    private String login(TenantContext tenant, String password, String totpCode) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tenant-Id", tenant.tenantId())
                        .contentType("application/json")
                        .content("""
                                {"email":"%s","password":"%s"%s}
                                """.formatted(tenant.email(), password,
                                totpCode == null ? "" : ",\"totp\":\"" + totpCode + "\"")))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    // ---------------------------------------------------------------- tests

    @Test
    void registerLoginAndCallProtectedEndpoint() throws Exception {
        var tenant = register("Alpha");
        String token = login(tenant, "AdminPassw0rd1", null);

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value(tenant.email()))
                .andExpect(jsonPath("$[0].roles[0]").value("ORG_ADMIN"));
    }

    @Test
    void tenantIsolationIsStructural() throws Exception {
        var tenantA = register("Bravo");
        var tenantB = register("Charlie");
        String tokenA = login(tenantA, "AdminPassw0rd1", null);
        String tokenB = login(tenantB, "AdminPassw0rd1", null);

        // Each admin sees only their own organization and users.
        mockMvc.perform(get("/api/v1/organizations").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Org Bravo"));
        mockMvc.perform(get("/api/v1/organizations").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Org Charlie"));

        // A user id from tenant B is invisible to tenant A (404, not leaked).
        String userBId = users.findByTenantIdAndEmailAndDeletedAtIsNull(
                UUID.fromString(tenantB.tenantId()), tenantB.email()).orElseThrow().getId().toString();
        mockMvc.perform(get("/api/v1/users/" + userBId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + tokenA))
                .andExpect(jsonPath("$[0].email").value(tenantA.email()));
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + tokenB))
                .andExpect(jsonPath("$[0].email").value(tenantB.email()));
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mfaGatesLogin() throws Exception {
        var tenant = register("Delta");
        var enrollment = auth.enrollMfa(UUID.fromString(tenant.userId()));

        // Login now requires MFA...
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tenant-Id", tenant.tenantId())
                        .contentType("application/json")
                        .content("{\"email\":\"%s\",\"password\":\"AdminPassw0rd1\"}"
                                .formatted(tenant.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mfaRequired").value(true));

        // ...and succeeds with a valid code.
        String code = totp.currentCode(enrollment.get("secret"));
        login(tenant, "AdminPassw0rd1", code);
    }

    @Test
    void logoutRevokesTheSession() throws Exception {
        var tenant = register("Echo");
        String token = login(tenant, "AdminPassw0rd1", null);

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        var tenant = register("Foxtrot");
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tenant-Id", tenant.tenantId())
                        .contentType("application/json")
                        .content("{\"email\":\"%s\",\"password\":\"WrongPassw0rd9\"}"
                                .formatted(tenant.email())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetEndsOldCredentials() throws Exception {
        var tenant = register("Golf");
        String oldToken = login(tenant, "AdminPassw0rd1", null);

        String rawToken = auth.requestPasswordReset(
                UUID.fromString(tenant.tenantId()), tenant.email());

        mockMvc.perform(post("/api/v1/auth/password-reset/confirm")
                        .contentType("application/json")
                        .content("{\"token\":\"%s\",\"newPassword\":\"FreshPassw0rd2\"}"
                                .formatted(rawToken)))
                .andExpect(status().isNoContent());

        // Old password gone; new one works; old access token was revoked.
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Tenant-Id", tenant.tenantId())
                        .contentType("application/json")
                        .content("{\"email\":\"%s\",\"password\":\"AdminPassw0rd1\"}"
                                .formatted(tenant.email())))
                .andExpect(status().isUnauthorized());
        login(tenant, "FreshPassw0rd2", null);
        mockMvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void weakPasswordRegistrationIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType("application/json")
                        .content("""
                                {"tenantName":"Weak %s","orgName":"Weak Org",
                                 "email":"weak@%s.test","fullName":"Weak",
                                 "password":"short"}
                                """.formatted(suffix(), suffix())))
                .andExpect(status().isBadRequest());
    }
}
