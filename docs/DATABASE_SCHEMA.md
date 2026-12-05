# NexusFlow — Database Schema

PostgreSQL (system of record, Flyway migrations in `backend/nexusflow-platform/src/main/resources/db/migration`), Neo4j (dependency graph), Redis (cache/sessions), pgvector (RAG embeddings — same PostgreSQL cluster, separate schema).

## 1. ER Overview

```mermaid
erDiagram
  TENANTS ||--o{ ORGANIZATIONS : has
  ORGANIZATIONS ||--o{ USERS : employs
  ORGANIZATIONS ||--o{ ASSETS : owns
  ROLES ||--o{ USERS : assigned
  ROLES ||--o{ PERMISSIONS : grants
  ASSETS ||--o{ ASSET_METADATA : describes
  ASSETS ||--o{ ASSET_DEPENDENCIES : "depends on"
  ORGANIZATIONS ||--o{ INTEGRATIONS : configures
  ASSETS ||--o{ INCIDENTS : implicated
  INCIDENTS ||--o{ INCIDENT_EVENTS : timeline
  INCIDENTS ||--o{ INCIDENT_IMPACTS : assessed
  INCIDENTS ||--o{ AI_RECOMMENDATIONS : suggests
  RECOVERY_WORKFLOWS ||--o{ RECOVERY_EXECUTIONS : runs
  RECOVERY_WORKFLOWS ||--o{ APPROVAL_REQUESTS : gated
  NOTIFICATION_RULES ||--o{ NOTIFICATIONS : emits
  ORGANIZATIONS ||--o{ AUDIT_LOGS : records
  ORGANIZATIONS ||--o{ KNOWLEDGE_DOCUMENTS : stores
```

## 2. Table Catalog

Common columns on every business table: `id UUID PK`, `tenant_id UUID NOT NULL` (FK `tenants`), `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`, `updated_at TIMESTAMPTZ`, `version BIGINT NOT NULL DEFAULT 0` (optimistic lock). Soft-deletable tables add `deleted_at TIMESTAMPTZ`. Audit logs are append-only, no soft delete, no update.

### Identity, Tenancy, Organization

| Table | Key columns | Constraints / indexes |
|---|---|---|
| `tenants` | id, name, plan, status, retention_days | uq(name); idx(status) |
| `organizations` | id, tenant_id, name, slug, industry, data_residency | uq(tenant_id, slug); idx(tenant_id) |
| `users` | id, tenant_id, org_id, email, password_hash, mfa_secret_encrypted, status | uq(tenant_id, email); idx(org_id) |
| `roles` | id, name (7 fixed roles), description | uq(name) |
| `permissions` | id, code, description | uq(code) |
| `role_permissions` | role_id, permission_id | PK(role_id, permission_id) |
| `user_roles` | user_id, role_id, scope (TENANT/ORG/ASSET), scope_id | PK(user_id, role_id, scope, scope_id) |
| `api_keys` | id, tenant_id, org_id, name, key_hash, scopes, expires_at, revoked_at | idx(key_hash); uq(tenant_id, name) |
| `sessions` | id, user_id, token_hash, ip, user_agent, expires_at, revoked_at | idx(user_id), idx(expires_at) |

### Asset & Dependency

| Table | Key columns | Constraints / indexes |
|---|---|---|
| `assets` | id, org_id, external_ref, name, asset_type (enum: APPLICATION, API, DATABASE, SERVER, CLOUD_SERVICE, VENDOR, BUSINESS_PROCESS, INFRASTRUCTURE), description, owner_user_id, criticality (1-5), rto_minutes, rpo_minutes, availability_target_pct, status (enum), environment (enum: DEV, TEST, STAGING, PROD), tags jsonb | uq(org_id, external_ref); idx(asset_type, status); GIN(tags) |
| `asset_metadata` | id, asset_id, metadata_key, metadata_value | uq(asset_id, metadata_key) |
| `asset_dependencies` | id, org_id, source_asset_id, target_asset_id, dependency_type (enum: USES, HOSTS, CALLS, DEPENDS_ON, CONSUMES), criticality, is_optional | uq(source, target, dependency_type); chk(source <> target) |
| `dependency_snapshots` | id, org_id, captured_at, graph_version, snapshot jsonb (S3 ref in prod) | idx(org_id, captured_at) |

### Events & Incidents

| Table | Key columns | Constraints / indexes |
|---|---|---|
| `ingested_events` | id, tenant_id, org_id, event_id (external), source, raw, normalized, received_at, dedup_hash, status | uq(tenant_id, event_id); idx(status); idx(received_at) |
| `incidents` | id, org_id, title, severity (SEV1-4), status (enum 8-state), detected_at, acknowledged_at, resolved_at, owner_user_id, root_cause_summary, is_false_positive, related_incident_id, sla_breach | idx(org_id, status); idx(severity, detected_at) |
| `incident_assets` | incident_id, asset_id, role (ORIGIN/AFFECTED) | PK(incident_id, asset_id, role) |
| `incident_events` | id, incident_id, kind, message, actor_id, occurred_at, metadata jsonb | idx(incident_id, occurred_at) |
| `incident_impacts` | id, incident_id, affected_apps, affected_processes, affected_customers, revenue_exposure, downtime_estimate_minutes, criticality, recovery_priority, data_source (MEASURED/ESTIMATED), rules_version | uq(incident_id, rules_version) |

### Recovery & Approvals

| Table | Key columns | Constraints / indexes |
|---|---|---|
| `recovery_workflows` | id, incident_id, name, definition jsonb (catalog step refs + params), status, timeout_seconds, created_by | idx(incident_id) |
| `recovery_executions` | id, workflow_id, step_id, step_type (closed catalog), params jsonb, attempt, status (PENDING/RUNNING/SUCCEEDED/FAILED/ROLLED_BACK/HELD/KILLED), started_at, finished_at, output, error | uq(workflow_id, step_id, attempt); idx(status) |
| `approval_requests` | id, workflow_id, execution_id, approval_level (STANDARD/DUAL), status (PENDING/APPROVED/REJECTED/EXPIRED), requested_by, decided_by, decided_at, reason, expires_at | idx(status, expires_at) |

### Notification, Audit, AI, Knowledge

| Table | Key columns | Constraints / indexes |
|---|---|---|
| `notification_rules` | id, org_id, channel (enum), min_severity, recipients jsonb, escalation_minutes | idx(org_id) |
| `notifications` | id, rule_id, incident_id, channel, payload, status (QUEUED/SENT/FAILED), sent_at | idx(status) |
| `audit_logs` | id, tenant_id, org_id, actor_id, actor_type (USER/SYSTEM/AI), action, resource_type, resource_id, before jsonb, after jsonb, request_id, occurred_at | BRIN(occurred_at); idx(tenant_id, resource_id); append-only |
| `ai_recommendations` | id, incident_id, kind (SUMMARY/ROOT_CAUSE/RECOVERY), content jsonb, evidence jsonb (doc/incident refs), confidence, risks jsonb, requires_approval, model, provider, status | idx(incident_id) |
| `knowledge_documents` | id, org_id, title, source_type (RUNBOOK/HISTORICAL_INCIDENT/POLICY), s3_key, checksum, ingested_at, tenant_visible | idx(org_id, source_type) |
| `knowledge_chunks` | id, document_id, chunk_index, content, embedding vector(1536) | pgvector HNSW idx (org filter) |
| `outbox` | id, tenant_id, aggregate_type, aggregate_id, event_type, payload jsonb, published_at | idx(published_at) partial where null |

## 3. Neo4j Graph Model

```
(:Asset {id, orgId, name, type, criticality, status, rto, rpo})
  -[:DEPENDS_ON {type, criticality, optional}]->
(:Asset)
(:Incident {id, orgId, severity, status, detectedAt}) -[:AFFECTS]->(:Asset)
```

- Sync: Asset Registry emits `asset.*` / `dependency.*` events → Graph Service upserts nodes/edges (org-scoped partitions by `orgId`).
- Queries: `blastRadius(assetId)` = variable-length outgoing traversal; `criticalPath(a, b)` = shortest path weighted by criticality; circular detection = cycle detection query on relationship creation.

## 4. Flyway Migration Plan

| Version | Content |
|---|---|
| V1 | tenants, organizations, users, roles, permissions, sessions, api_keys |
| V2 | assets, asset_metadata, asset_dependencies, dependency_snapshots |
| V3 | ingested_events, incidents, incident_assets, incident_events, incident_impacts, outbox |
| V4 | recovery_workflows, recovery_executions, approval_requests |
| V5 | notification_rules, notifications, audit_logs |
| V6 | ai_recommendations, knowledge_documents, knowledge_chunks (+ pgvector extension) |
| V7 | reporting read models + indexes |
| V8 | seed roles/permissions (idempotent reference data) |

All migrations are tenant-aware, forward-only, and tested with Testcontainers against real PostgreSQL (migration test asserts `flyway_schema_history` completeness + constraint smoke checks).

## 5. Retention & GDPR

- `tenants.retention_days` drives a scheduled purge job (soft-deleted rows → hard delete after retention, audit_logs summarized then deleted per legal-hold flags).
- Erasure workflow: user data anonymized (email → `anon_<uuid>@erased`), audit entries preserved with anonymized actor references, justified in `SECURITY.md` terms.
