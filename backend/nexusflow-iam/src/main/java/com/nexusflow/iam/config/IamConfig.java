package com.nexusflow.iam.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Wires the IAM bounded context into an assembly. */
@Configuration
@ComponentScan("com.nexusflow.iam")
@EnableJpaRepositories(basePackages = "com.nexusflow.iam")
@EntityScan(basePackages = "com.nexusflow.iam")
public class IamConfig {
}
