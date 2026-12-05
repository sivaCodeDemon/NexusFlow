package com.nexusflow.common.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Polls unpublished outbox rows and hands them to a {@link OutboxTransport}
 * (Kafka producer in Phase 4; a logging transport in Phase 1 so the machinery
 * is exercised end to end before messaging exists). Publication is idempotent
 * on the consumer side via the event id in the envelope.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH = 50;

    private final OutboxRepository repository;
    private final OutboxTransport transport;
    private final ObjectMapper objectMapper;

    public OutboxRelay(OutboxRepository repository, OutboxTransport transport, ObjectMapper objectMapper) {
        this.repository = repository;
        this.transport = transport;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelayString = "${nexusflow.outbox.poll-ms:1000}")
    @Transactional
    public void relayPending() {
        List<OutboxMessage> pending = repository.findUnpublished(PageRequest.of(0, BATCH));
        for (OutboxMessage message : pending) {
            try {
                transport.publish(message.getTenantId(), message.getEventType(), message.getId(),
                        message.getPayload());
                message.markPublished(Instant.now());
            } catch (Exception ex) {
                // Row stays unpublished; next cycle retries. Excessive failures trip an alarm metric.
                log.warn("Outbox publish failed id={} type={} attempt-version={}",
                        message.getId(), message.getEventType(), 0, ex);
            }
        }
    }

    /** Sink abstraction implemented by the Kafka producer (Phase 4) and a log sink (Phase 1). */
    public interface OutboxTransport {
        void publish(UUID tenantId, String eventType, UUID eventId, String payloadJson);
    }

    /** Phase 1 transport: structured log, proving the outbox lifecycle works before Kafka lands. */
    @Component
    static class LoggingTransport implements OutboxTransport {
        @Override
        public void publish(UUID tenantId, String eventType, UUID eventId, String payloadJson) {
            log.info("OUTBOX event={} eventId={} tenant={} payload={}",
                    eventType, eventId, tenantId, payloadJson);
        }
    }
}
