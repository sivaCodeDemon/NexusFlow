# NexusFlow — Architecture

## 1. Architectural Style

**Modular monolith evolving to selectively deployed services.**

The 15 domains from the brief are implemented as bounded contexts (separate Maven modules, no shared entities, communication via application interfaces and domain events). The deployment unit is a single Spring Boot service (`nexusflow-platform`) fronted by Spring Cloud Gateway. Modules with different scaling or isolation needs (event ingestion, AI) are the first candidates for extraction; their event contracts are versioned from day one so extraction does not break consumers.

Rationale: the brief explicitly permits modular implementation over 15 microservices; a monorepo modular monolith keeps migrations, testing, and CI coherent across the 10 phases while preserving service-boundary seams.

## 2. System Diagram

```mermaid
flowchart TB
  subgraph Client
    UI[React Dashboard - Vite/MUI/Tailwind]
  end
  subgraph Edge
    GW[Spring Cloud Gateway<br/>rate limiting, auth, routing]
    WAF[AWS WAF]
  end
  subgraph Platform[ nexusflow-platform - Spring Boot ]
    IAM[Identity & Access]
    TEN[Tenant Mgmt]
    ORG[Organization Mgmt]
    REG[Asset Registry]
    DEP[Dependency Graph]
    ING[Event Ingestion]
    INC[Incident Mgmt]
    BIA[Business Impact]
    AI[Intelligence & Recommendation]
    ORCH[Recovery Orchestration]
    NOT[Notification]
    AUD[Audit & Compliance]
    RPT[Reporting & Analytics]
    INTG[Integration Mgmt]
  end
  subgraph Data
    PG[(PostgreSQL / RDS<br/>system of record)]
  NEO[(Neo4j<br/>dependency graph)]
  RED[(Redis / ElastiCache<br/>cache, sessions, rate)]
  KAF[A / Kafka / MSK<br/>domain events]
  S3[(S3 - reports, runbooks)]
  end
  subgraph AWS
    EB[EventBridge]
    SQS[SQS]
    SNS[SNS]
    CW[CloudWatch]
    SM[Secrets Manager]
    KMS[KMS]
  end
  subgraph External
    LLML[LLM Providers]
    VD[Vendors / Monitoring tools]
  end
  UI --> WAF --> GW --> Platform
  IAM & TEN & ORG & REG & INC & RPT --> PG
  DEP --> NEO
  ING --> KAF
  Platform <--> RED
  Platform --> KAF
  KAF --> EB
  Platform --> SQS & SNS
  AI --> S3
  AI --> LLML
  ING <--> VD
  Platform --> CW & SM
```

## 3. Bounded Contexts

| Context | Owns | Key tables | Key events published |
|---|---|---|---|
| Identity & Access | users, roles, sessions, API keys | `users`, `roles`, `permissions`, `user_roles` | `user.created`, `user.login` |
| Tenant Mgmt | tenants, plans | `tenants`, `tenant_settings` | `tenant.provisioned` |
| Organization | orgs, departments | `organizations` | `org.created` |
| Asset Registry | assets, metadata, imports | `assets`, `asset_metadata`, `asset_dependencies` | `asset.registered`, `asset.updated` |
| Dependency Graph | graph projection, analytics | (Neo4j) + `dependency_snapshots` | `dependency.updated` |
| Event Ingestion | normalization, dedup, correlation | `ingested_events` | `incident.candidate` |
| Incident Mgmt | lifecycle, timeline, SLA | `incidents`, `incident_events`, `incident_impacts` | `incident.detected` … `incident.resolved` |
| Business Impact | impact calculation | `incident_impacts`, `impact_rules` | `impact.assessed` |
| Intelligence | AI, RAG, recommendations | `ai_recommendations`, `knowledge_documents` | `recommendation.created` |
| Recovery Orchestration | workflows, executions, approvals | `recovery_workflows`, `recovery_executions`, `approval_requests` | `recovery.*`, `approval.requested` |
| Notification | channels, policies | `notification_rules`, `notifications` | `notification.sent` |
| Audit & Compliance | immutable trail | `audit_logs` | — |
| Reporting | aggregates, exports | (read models, S3 exports) | — |
| Integration Mgmt | outbound integrations, credentials refs | `integrations` | `integration.tested` |

Contexts communicate only via (a) application interfaces injected across modules, or (b) Kafka domain events. No context reads another context's tables directly.

## 4. Runtime Topology (AWS)

- **Compute:** ECS Fargate services (gateway, platform; later split).
- **Data:** RDS PostgreSQL (Multi-AZ), ElastiCache Redis, MSK Kafka, S3, Neo4j on ECS (or AuraDB SaaS alternative).
- **Async:** EventBridge bus forwarding vendor events to SQS → ingestion; SNS for notifications fan-out.
- **Security:** WAF at ALB, TLS everywhere, Secrets Manager for all credentials, KMS CMKs for at-rest encryption.
- **Observability:** CloudWatch metrics/logs, OpenTelemetry distributed tracing.

## 5. Cross-Cutting Concerns

- **Tenant context:** `X-Tenant-Id` header, validated against the authenticated principal, propagated via ThreadLocal + Kafka headers.
- **Transactional outbox:** contexts publish events by writing to `outbox` in the same transaction; a relay publishes to Kafka. Applied to incident, recovery, and approval events.
- **Idempotency:** ingestion keyed by `event_id` unique constraint; recovery executions keyed by `(workflow_id, attempt, step_id)`.
- **Error handling:** centralized `@RestControllerAdvice` with RFC-7807 problem details.
- **API versioning:** URI versioning (`/api/v1`), additive-change policy within a version.

See `docs/SYSTEM_DESIGN.md` for sequence-level detail and `docs/DATABASE_SCHEMA.md` for the data model.
