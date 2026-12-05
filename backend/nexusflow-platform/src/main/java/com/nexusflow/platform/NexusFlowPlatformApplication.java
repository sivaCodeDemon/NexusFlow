package com.nexusflow.platform;

import com.nexusflow.common.CommonKernelConfig;
import com.nexusflow.iam.config.IamConfig;
import com.nexusflow.tenant.config.TenantConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Composition root of the NexusFlow platform. Bounded contexts are wired as
 * modules; this assembly imports their configurations (starting with the
 * common kernel: error handling, tenant context, outbox).
 */
@SpringBootApplication
@EnableScheduling
@Import({CommonKernelConfig.class, IamConfig.class, TenantConfig.class})
public class NexusFlowPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(NexusFlowPlatformApplication.class, args);
    }
}
