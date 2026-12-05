package com.nexusflow.common.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    /** Rows not yet published, oldest first; the relay's work queue. */
    List<OutboxMessage> findByPublishedAtIsNullOrderByCreatedAtAsc(Pageable pageable);

    default List<OutboxMessage> findUnpublished(Pageable pageable) {
        return findByPublishedAtIsNullOrderByCreatedAtAsc(pageable);
    }

    long countByPublishedAtIsNull();

    /** Retention purge, driven by each tenant's retention window. */
    List<OutboxMessage> findByPublishedAtBefore(Instant cutoff);
}
