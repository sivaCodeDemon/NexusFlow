package com.nexusflow.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Strips identity headers coming from the internet. Identity headers reaching
 * the platform (X-User-Id, X-User-Email, X-User-Roles, X-Org-Id) are only
 * trustworthy when produced at the edge — Phase 2 signs them from the
 * validated JWT. Until then they are removed here so the platform cannot be
 * driven by a client forging them.
 */
@Component
public class EdgeHeaderSanitizerFilter implements GlobalFilter, Ordered {

    private static final List<String> STRIP = List.of(
            "X-User-Id", "X-User-Email", "X-User-Roles", "X-Org-Id", "X-Trace-Id");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest().mutate().headers(headers -> {
            STRIP.forEach(headers::remove);
        }).build();
        return chain.filter(exchange.mutate().request(request).build());
    }

    @Override
    public int getOrder() {
        return -100; // before routing and rate limiting
    }
}
