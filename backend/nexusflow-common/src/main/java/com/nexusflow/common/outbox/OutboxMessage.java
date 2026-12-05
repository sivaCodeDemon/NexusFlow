package com.nexusflow.common.outbox;

import com.nexusflow.common.events.DomainEvent;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional outbox row. Bounded contexts insert an OutboxMessage in the
 * same transaction as their state change; the {@link OutboxRelay} publishes
 * to Kafka afterwards and stamps {@code publishedAt}. This guarantees
 * at-least-once delivery without dual-write inconsistency.
 */
@Entity
@Table(name = "outbox",
       indexes = @Index(name = "idx_outbox_unpublished", columnList = "publishedAt"))
public class OutboxMessage {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Column(nullable = false, length = 100)
    private String aggregateType;

    @Column(nullable = false)
    private UUID aggregateId;

    /** Serialized {@link DomainEvent} JSON payload. */
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant publishedAt;

    /** Non-zero while a relay claimed the row; optimistic claim guard. */
    @Version
    private long version;

    @PrePersist
    void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public static OutboxMessage from(DomainEvent event, String aggregateType, UUID aggregateId, String payloadJson) {
        OutboxMessage m = new OutboxMessage();
        m.id = event.id();
        m.tenantId = event.tenantId();
        m.eventType = event.type();
        m.aggregateType = aggregateType;
        m.aggregateId = aggregateId;
        m.payload = payloadJson;
        m.createdAt = event.occurredAt();
        return m;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getEventType() { return eventType; }
    public String getAggregateType() { return aggregateType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }

    public void markPublished(Instant at) { this.publishedAt = at; }
}
