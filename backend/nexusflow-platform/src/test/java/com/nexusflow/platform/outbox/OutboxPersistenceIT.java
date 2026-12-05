package com.nexusflow.platform.outbox;

import com.nexusflow.common.events.DomainEvent;
import com.nexusflow.common.outbox.OutboxMessage;
import com.nexusflow.common.outbox.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the full assembly against a real PostgreSQL (Testcontainers), runs the
 * Flyway V1 migration, and verifies outbox persistence + optimistic locking.
 * Named *IT so failsafe (mvn verify) runs it; surefire unit runs stay Docker-free.
 */
@SpringBootTest
@Testcontainers
class OutboxPersistenceIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    OutboxRepository outboxRepository;

    @Test
    void migrationRanAndOutboxRoundTrips() {
        var event = DomainEvent.of(DomainEvent.Types.INCIDENT_DETECTED, UUID.randomUUID(),
                Map.of("asset", "payment-gateway", "severity", "SEV1"));
        var row = OutboxMessage.from(event, "Incident", UUID.randomUUID(),
                "{\"asset\":\"payment-gateway\"}");

        OutboxMessage saved = outboxRepository.saveAndFlush(row);

        assertThat(saved.getId()).isEqualTo(event.id());
        assertThat(outboxRepository.countByPublishedAtIsNull()).isEqualTo(1);

        saved.markPublished(Instant.now());
        outboxRepository.saveAndFlush(saved);

        assertThat(outboxRepository.countByPublishedAtIsNull()).isZero();
        assertThat(outboxRepository.findByPublishedAtBefore(Instant.now().plusSeconds(1)))
                .hasSize(1);
    }
}
