package com.nexusflow.tenant.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Wires the tenant/organization bounded context into an assembly. */
@Configuration
@ComponentScan("com.nexusflow.tenant")
@EnableJpaRepositories(basePackages = "com.nexusflow.tenant")
@EntityScan(basePackages = "com.nexusflow.tenant")
public class TenantConfig {}
