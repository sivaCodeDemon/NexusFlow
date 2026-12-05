package com.nexusflow.common;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Imports the common kernel (error translation, tenant context, outbox) into
 * any consuming assembly. Assemblies add {@code @Import(CommonKernelConfig.class)}.
 */
@Configuration
@ComponentScan("com.nexusflow.common")
@EnableJpaRepositories(basePackages = "com.nexusflow.common")
@EntityScan(basePackages = "com.nexusflow.common")
public class CommonKernelConfig {
}
