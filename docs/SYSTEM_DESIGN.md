# NexusFlow — System Design

## 1. Module Map

```
nexusflow/
├── backend/
│   ├── pom.xml                        (parent)
│   ├── nexusflow-common/              kernel: errors, logging, tenant context, outbox, events
│   ├── nexusflow-iam/                 identity, roles, sessions, API keys
│   ├── nexusflow-tenant/              tenant & org management
│   ├── nexusflow-registry/            asset registry + imports
│   ├── nexusflow-graph/               Neo4j dependency graph
│   ├── nexusflow-ingestion/           event normalization, dedup, correlation
│   ├── nexusflow-incident/            lifecycle, timeline, SLA
│   ├── nexusflow-impact/              business impact analysis
│   ├── nexusflow-intelligence/         LLM port + RAG + recommendations
│   ├── nexusflow-recovery/            orchestration, approvals, kill switch
│   ├── nexusflow-notification/        channels & policies
│   ├── nexusflow-audit/               immutable audit log
│   ├── nexusflow-reporting/           aggregates & exports
│   ├── nexusflow-integration/         outbound integrations
│   ├── nexusflow-platform/            Spring Boot assembly (composition root)
│   └── nexusflow-gateway/             Spring Cloud Gateway
├── frontend/                          React + Vite + MUI + Tailwind
├── deploy/
│   ├── docker/                        Dockerfiles, compose
│   ├── terraform/                     AWS infra
│   └── github/                        CI pipelines (referenced by .github/workflows)
└── docs/
```

Each domain module exposes an `api` package (interfaces + DTOs) and an `internal` package (implementation). Only `api` packages may be imported across modules.

## 2. Key Sequences

### 2.1 Incident Detection → Impact → Recommendation → Recovery

```mermaid
sequenceDiagram
  participant V as Vendor/Monitor
  participant GW as Gateway
  participant ING as Ingestion
  participant K as Kafka
  participant INC as Incident
  participant DEP as Graph
  participant BIA as Impact
  participant AI as Intelligence
  participant ORCH as Recovery
  participant U as Human Approver

  V->>GW: POST /api/v1/events (or Kafka/EventBridge)
  GW->>ING: validated payload (tenant ctx)
  ING->>ING: normalize, dedup (event_id), correlate
  ING->>K: incident.candidate
  K->>INC: consume → open/triage incident (DETECTED)
  INC->>DEP: blast radius(incident assets)
  DEP-->>INC: affected assets + transitive closure
  INC->>BIA: assess(incident, affected set)
  BIA-->>INC: impact (measured + estimated, rules versioned)
  INC->>AI: summarize + recommend (RAG over runbooks + history)
  AI-->>INC: recommendation (evidence, confidence, risks)
  INC->>ORCH: propose workflow (RECOVERY_PROPOSED)
  ORCH->>U: approval request (APPROVAL_PENDING)
  U->>ORCH: approve
  ORCH->>ORCH: execute steps (idempotent, time-boxed, audited)
  ORCH->>INC: verify → RESOLVED
  INC->>AI: post-incident report + audit export
```

### 2.2 Approval Gate (high-impact actions)

Any recovery step flagged `requiresApproval=true` for an incident above configurable severity triggers `approval_requests`. Execution is blocked until an authorized role approves (dual control for CRITICAL). Approvals and refusals are audited with the approver identity and reason.

### 2.3 Outbox Relay

Domain writes → same-transaction insert into `outbox` → relay polls, publishes to Kafka with retry, marks `outbox.published_at`. Guarantees at-least-once delivery; consumers deduplicate by event id.

## 3. Domain Decisions

| # | Decision | Rationale |
|---|---|---|
| D1 | Neo4j only for the graph; PostgreSQL remains system of record | Consistency + transactions for business data; graph for traversal analytics |
| D2 | Impact values carry `source: MEASURED | ESTIMATED` | Regulatory honesty requirement (PRD G2) |
| D3 | LLM behind `LlmPort`; RAG retriever behind `KnowledgeRetriever` | Provider independence (OpenAI/Anthropic/Bedrock swap) |
| D4 | Recovery steps are a closed catalog of typed actions | Security: AI can pick and parameterize a catalog step, never emit raw commands |
| D5 | Optimistic locking (`@Version`) on mutable aggregates | Multi-user safety, conflict → 409 |
| D6 | Soft delete (`deleted_at`) on assets, users, integrations | Audit continuity; audit_logs are hard-immutable |

## 4. AI Design

- **Summarization/Investigation:** incident timeline + impact + related incidents assembled into a bounded prompt; LLM output restricted to JSON schema; citations must resolve to internal documents or incident records or the output is rejected.
- **RAG:** runbooks, historical incident reports, and approved docs ingested from S3 → chunked → embedded (provider-independent `EmbeddingPort`) → vector store (pgvector) with tenant scoping.
- **Recommendation engine:** rules-based candidates (type, criticality, RTO, alternates) + LLM narrative; every recommendation persisted with evidence links, confidence, risks, and approval requirement.
- **Guardrails:** no operational facts unless backed by retrieved context; outputs validated; token/cost budgeted per tenant; PII stripped from prompts.

## 5. Resilience & Failure Handling

- Kafka consumers: manual ack, retry topic, DLQ (`*.dlq`), replay admin endpoint.
- Recovery execution: per-step timeout, bounded retries with backoff, compensating actions where the catalog step defines one, global kill switch (feature flag → halt all executing workflows, audited).
- Cache: Redis with TTL; cache-aside; graceful degradation to PostgreSQL on cache failure.

## 6. Observability

- OpenTelemetry auto-instrumentation; W3C traceparent propagated through Kafka headers.
- Metrics: `nexusflow_incident_detected_total`, `nexusflow_impact_assessment_duration`, `nexusflow_recovery_step_result{outcome}`, `nexusflow_llm_tokens_total{provider}`.
- Structured JSON logs with `tenant_id`, `trace_id`, `user_id`, `event_id`.
