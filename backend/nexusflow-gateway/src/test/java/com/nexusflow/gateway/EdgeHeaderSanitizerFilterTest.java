package com.nexusflow.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EdgeHeaderSanitizerFilterTest {

    private final EdgeHeaderSanitizerFilter filter = new EdgeHeaderSanitizerFilter();

    @Test
    void stripsSpoofableIdentityHeaders() {
        var request = MockServerHttpRequest.get("/api/v1/incidents")
                .header("X-User-Id", "00000000-0000-0000-0000-000000000001")
                .header("X-User-Roles", "PLATFORM_ADMIN")
                .header("X-User-Email", "attacker@example.com")
                .header("X-Tenant-Id", "11111111-1111-1111-1111-111111111111")
                .build();
        var exchange = MockServerWebExchange.from(request);
        var chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        var forwarded = exchange.getRequest().getHeaders();
        assertThat(forwarded.get("X-User-Id")).isNull();
        assertThat(forwarded.get("X-User-Roles")).isNull();
        assertThat(forwarded.get("X-User-Email")).isNull();
        // Tenant id survives: it is a routing key, not an identity claim.
        assertThat(forwarded.getFirst("X-Tenant-Id")).isNotBlank();
    }

    @Test
    void passesThroughWithoutIdentityHeaders() {
        var request = MockServerHttpRequest.get("/api/v1/system/info").build();
        var exchange = MockServerWebExchange.from(request);
        var chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        assertThat(exchange.getRequest().getHeaders().get("X-User-Id")).isNull();
    }
}
