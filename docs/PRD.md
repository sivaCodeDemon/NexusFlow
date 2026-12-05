# NexusFlow — Product Requirements Document

**Version:** 1.0 · **Status:** Approved for implementation · **Owner:** Product / Architecture

## 1. Problem Statement

Enterprises run business operations across applications, APIs, databases, cloud infrastructure, vendors, and internal processes, yet almost none of them maintain an accurate, queryable model of how these components depend on each other. When a component fails:

- Detection is reactive and slow (monitoring alerts fire, but nobody knows the business blast radius).
- Impact is guessed, not calculated (which customers, which revenue, which processes).
- Recovery is improvised (runbooks live in stale wikis; alternates are discovered during the outage).
- Audit is incomplete (regulators and insurers demand evidence the organization cannot produce).

NexusFlow closes this gap with a dependency-aware business continuity intelligence platform.

## 2. Target Users & Personas

| Persona | Role | Primary need |
|---|---|---|
| Platform Administrator | Operates the SaaS | Tenant lifecycle, system health |
| Organization Administrator | Owns a customer org | Users, roles, integrations |
| Business Continuity Manager | Owns continuity program | Impact analysis, RTO/RPO, reports |
| Incident Manager | Runs incidents | Timeline, severity, escalation |
| Operations Engineer | Executes recovery | Approved recovery actions |
| Auditor | Reviews evidence | Immutable audit trail, SLA compliance |
| Read-only User | Observes | Dashboards, reports |

## 3. Product Goals

1. **G1 — Dependency truth:** a continuously maintained graph of asset dependencies (direct, transitive, circular) in Neo4j.
2. **G2 — Automated impact:** on incident detection, calculate affected applications, processes, customers, revenue exposure, downtime estimate; separate *measured* from *estimated* values.
3. **G3 — Explainable AI:** incident summaries, root-cause assistance, and recovery recommendations grounded by RAG over internal runbooks and historical incidents, with citations, confidence, risks, and mandatory human approval for actions.
4. **G4 — Governed recovery:** idempotent, audited, time-boxed recovery workflows with approvals and a kill switch. Never execute AI-generated arbitrary commands.
5. **G5 — Evidence:** every state change audited; SLA/MTTD/MTTR reporting with CSV/PDF export.

## 4. Scope

### In scope (v1.0)
- Multi-tenant authentication (email/password + MFA TOTP, OAuth2/OIDC client support), RBAC with the 7 roles, tenant isolation.
- Asset registry (8 asset types, criticality, RTO/RPO, CSV + API import).
- Dependency graph with blast-radius, critical path, circular detection.
- Event ingestion (REST, Kafka, webhooks) with normalization, dedup, idempotency, DLQ.
- Incident lifecycle per the 8-state model, timeline, escalation, SLA tracking.
- Business impact analysis with configurable rules.
- AI intelligence engine (provider-independent LLM port; RAG; recommendations with evidence).
- Recovery orchestration with approvals, retries, timeouts, rollback hooks, kill switch.
- Notifications (email, SMS, Slack, Teams, web) with severity policies.
- Reports and analytics with exports.
- React enterprise dashboard (15 pages), SSE real-time updates.
- AWS deployment (ECS Fargate, RDS, ElastiCache, MSK, S3, EventBridge, Secrets Manager, KMS, CloudWatch, WAF) via Terraform.

### Out of scope (v1.0)
- Automatic execution of recovery actions without human approval for high-impact classifications.
- Mobile native apps.
- On-prem installation support.

## 5. Functional Requirements (summary)

Full detail lives in the section 5 of the master brief; each is tracked as an epic in the roadmap:

- **FR-A** Authentication & Authorization (registration, login, MFA, OIDC, sessions, API keys, tenant isolation).
- **FR-B** Asset Management (CRUD, CSV import, dependencies, environments, tags).
- **FR-C** Dependency Intelligence (graph, traversal, blast radius, circular detection, health overlay).
- **FR-D** Event Ingestion (normalize, correlate, dedup, replay, DLQ).
- **FR-E** Incident Management (lifecycle, severity, ownership, timeline, related incidents, escalation, SLA).
- **FR-F** Business Impact Analysis (affected counts, revenue exposure, priority, configurable rules, measured vs estimated).
- **FR-G** AI Intelligence (summarization, related incidents, root-cause assistance, dependency explanations, recommendations, NL search, pattern detection).
- **FR-H** Recovery Orchestration (configurable workflows, approvals, idempotency, timeout, retry, rollback, audit, kill switch).
- **FR-I** Notifications (channels, severity policies, escalation).
- **FR-J** Reporting (MTTD, MTTR, downtime, recovery rate, SLA compliance, exports).

## 6. Non-Functional Requirements

| ID | Requirement | Target |
|---|---|---|
| NFR-1 | Multi-tenancy | Row-level tenant isolation enforced in repository layer + tenant column on every table |
| NFR-2 | Scalability | Stateless services, horizontally scalable on ECS |
| NFR-3 | Availability | Fault-tolerant design; **no SLA claimed until operational testing is complete** |
| NFR-4 | Tracing | OpenTelemetry trace IDs on every request and Kafka message |
| NFR-5 | Logging | Structured JSON logs, correlation IDs |
| NFR-6 | Security | Encryption in transit (TLS) and at rest (KMS), OWASP ASVS-informed controls |
| NFR-7 | Privacy | GDPR-aware: data retention config, export, erasure workflows |
| NFR-8 | Accessibility | WCAG 2.1 AA-oriented frontend components |
| NFR-9 | Rate limiting | Per-tenant gateway rate limits |

## 7. Success Metrics

- Incident detected → impact assessed: < 60s (in-tenant).
- Recommendation presented with evidence: < 30s after impact.
- MTTD/MTTR trend visible in reports within 30 days of onboarding.
- Zero unauthorized recovery executions (audit-verified).

## 8. Constraints & Compliance

- All credentials via AWS Secrets Manager / env vars; none in code.
- LLM providers swappable (port/adapter); no vendor SDK leakage into domain code.
- Every AI recommendation carries confidence, evidence, risks, and approval requirements.
