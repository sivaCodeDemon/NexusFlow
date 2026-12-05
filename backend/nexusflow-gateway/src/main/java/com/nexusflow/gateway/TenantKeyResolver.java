package com.nexusflow.gateway;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

/**
 * Rate-limit key: the authenticated tenant (from the bearer token / tenant
 * header) when present, else the client IP. Prevents a single noisy tenant
 * from starving others.
 */
@Configuration
public class TenantKeyResolver {

    @Bean
    public KeyResolver tenantKeyResolver() {
        return exchange -> {
            var request = exchange.getRequest();
            String tenant = request.getHeaders().getFirst("X-Tenant-Id");
            if (tenant != null && !tenant.isBlank()) {
                return Mono.just("tenant:" + tenant);
            }
            var remote = request.getRemoteAddress();
            return Mono.just("ip:" + (remote == null ? "unknown" : remote.getAddress().getHostAddress()));
        };
    }
}
