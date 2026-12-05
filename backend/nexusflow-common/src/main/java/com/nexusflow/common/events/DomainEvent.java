package com.nexusflow.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Envelope for all domain events crossing bounded contexts, both in-process
 * and over Kafka. Payloads are plain maps/records serialized as JSON; the
 * envelope carries tenant scoping so consumers never trust payload-only data.
 *
 * <p>CloudEvents-compatible: id, source, type, time.
 */
public record DomainEvent(
        UUID id,
        UUID tenantId,
        String type,
        String source,
        Instant occurredAt,
        int version,
        Object payload) {

    /** Canonical event type names. Append-only registry. */
    public static final class Types {
        public static final String TENANT_PROVISIONED = "tenant.provisioned";
        public static final String ASSET_REGISTERED = "asset.registered";
        public static final String ASSET_UPDATED = "asset.updated";
        public static final String INCIDENT_CANDIDATE = "incident.candidate";
        public static final String INCIDENT_DETECTED = "incident.detected";
        public static final String IMPACT_ASSESSED = "impact.assessed";
        public static final String RECOMMENDATION_CREATED = "recommendation.created";
        public static final String APPROVAL_REQUESTED = "approval.requested";
        public static final String RECOVERY_STEP_RESULT = "recovery.step.result";
        public static final String INCIDENT_RESOLVED = "incident.resolved";
        public static final String NOTIFICATION_SENT = "notification.sent";

        private Types() {}
    }

    public static DomainEvent of(String type, UUID tenantId, Object payload) {
        return new DomainEvent(UUID.randomUUID(), tenantId, type, "nexusflow-platform",
                Instant.now(), 1, payload);
    }
}
