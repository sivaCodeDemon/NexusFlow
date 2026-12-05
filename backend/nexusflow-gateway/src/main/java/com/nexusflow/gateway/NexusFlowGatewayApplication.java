package com.nexusflow.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Edge of the platform: routes /api/** to nexusflow-platform, applies
 * per-tenant rate limiting (Redis), and — from Phase 2 — validates JWTs and
 * re-issues signed internal identity headers (X-User-Id, X-Tenant-Id, ...).
 */
@SpringBootApplication
public class NexusFlowGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(NexusFlowGatewayApplication.class, args);
    }
}
