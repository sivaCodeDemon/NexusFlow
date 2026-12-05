package com.nexusflow.common.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class OutboxRelayTest {

    private OutboxRepository repository;
    private OutboxRelay.OutboxTransport transport;
    private OutboxRelay relay;

    @BeforeEach
    void setup() {
        repository = mock(OutboxRepository.class);
        transport = mock(OutboxRelay.OutboxTransport.class);
        relay = new OutboxRelay(repository, transport, new ObjectMapper());
    }

    @Test
    void publishesPendingAndMarksPublished() {
        var msg = messageOf("incident.detected");
        when(repository.findUnpublished(any())).thenReturn(List.of(msg));

        relay.relayPending();

        var payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(transport).publish(eq(msg.getTenantId()), eq("incident.detected"),
                eq(msg.getId()), payloadCaptor.capture());
        assertThat(payloadCaptor.getValue()).contains("payment-gateway");
        assertThat(msg.getPublishedAt()).isNotNull();
    }

    @Test
    void failureLeavesRowUnpublishedForRetry() {
        var msg = messageOf("impact.assessed");
        when(repository.findUnpublished(any())).thenReturn(List.of(msg));
        doThrow(new RuntimeException("kafka down"))
                .when(transport).publish(any(), any(), any(), any());

        relay.relayPending();

        assertThat(msg.getPublishedAt()).isNull();
    }

    private OutboxMessage messageOf(String type) {
        return OutboxMessage.from(
                new com.nexusflow.common.events.DomainEvent(UUID.randomUUID(), UUID.randomUUID(),
                        type, "nexusflow-platform", Instant.now(), 1,
                        new java.util.HashMap<>(java.util.Map.of("asset", "payment-gateway"))),
                "Incident", UUID.randomUUID(),
                "{\"asset\":\"payment-gateway\"}");
    }
}
