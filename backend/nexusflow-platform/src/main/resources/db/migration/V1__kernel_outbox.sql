-- V1: kernel foundation. Business tables arrive per-phase (V2 identity/tenancy,
-- V3 assets, ...) so migration history stays aligned with the roadmap.
CREATE TABLE IF NOT EXISTS outbox (
    id             UUID PRIMARY KEY,
    tenant_id      UUID NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id   UUID NOT NULL,
    payload        JSONB NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ,
    version        BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_outbox_unpublished
    ON outbox (published_at) WHERE published_at IS NULL;
