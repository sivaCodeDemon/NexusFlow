# NexusFlow

**Autonomous Business Continuity Intelligence Platform.**

NexusFlow maintains a live model of how an organization's applications, APIs, databases, cloud infrastructure, vendors, business processes, and teams depend on each other — and uses that model to detect incidents, calculate business blast radius, recommend recovery, and govern execution with human approval and a complete audit trail.

## The Business Problem
When a payment gateway fails, most enterprises cannot quickly answer: which applications are affected, which business processes stop, how much revenue is at risk, what the fallback is, and what the regulator will want to see. NexusFlow answers all five from a dependency-aware intelligence engine instead of improvised tribal knowledge.

## Features
- **Multi-tenant SaaS** with 7-role RBAC, MFA, OIDC federation, API keys, tenant isolation enforced in the data layer.
- **Asset registry** for 8 asset types with criticality, RTO/RPO, environments, tags, CSV/API import.
- **Dependency intelligence** on Neo4j: visual graph, transitive analysis, circular detection, critical path, blast radius.
- **Event ingestion** via REST/Kafka/webhooks/EventBridge with normalization, dedup, idempotency, DLQ, replay.
- **Incident lifecycle** (DETECTED → … → RESOLVED) with timeline, escalation, SLA tracking, false-positive classification.
- **Business impact analysis** separating measured from estimated values, driven by configurable rules.
- **AI intelligence**: RAG-grounded summarization, root-cause assistance, recovery recommendations — every one with evidence, confidence, risks, and approval requirements. Provider-independent LLM integration.
- **Governed recovery orchestration**: closed catalog of typed actions, idempotent time-boxed execution, compensations, dual-control approvals, global kill switch.
- **Notifications** (email, SMS, Slack, Teams, web) with severity policies and escalation.
- **Reporting**: MTTD, MTTR, downtime, recovery rate, SLA compliance, CSV/PDF export.
- **Enterprise React dashboard** with interactive dependency graph and real-time updates (SSE).

## Architecture
Modular monolith (15 bounded contexts as Maven modules, single deployable `nexusflow-platform` behind Spring Cloud Gateway) evolving to selectively deployed services. Diagram and rationale: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Technology Stack
Java 21 · Spring Boot 3.x (Security, Cloud Gateway, Data JPA, Validation, Actuator, Kafka, WebClient, Hibernate) · PostgreSQL · Neo4j · Redis · Apache Kafka · pgvector (RAG) · React 18 + Vite + Material UI + Tailwind + Recharts + React Router + TanStack Query · AWS (ECS Fargate, RDS, ElastiCache, MSK, S3, EventBridge, SQS/SNS, Secrets Manager, KMS, CloudWatch, WAF) · Terraform · Maven · JUnit 5 · Mockito · Testcontainers · WireMock · SonarQube · GitHub Actions · Docker.

## Microservice Boundaries
| Service (logical) | Context | Extract-priority |
|---|---|---|
| API Gateway | Edge routing, auth, rate limit | deployed from day 1 |
| Identity & Access, Tenant, Organization | core SaaS | later (on scale) |
| Asset Registry, Dependency Graph | registry/graph | high (Neo4j coupling) |
| Event Ingestion | intake | high (throughput) |
| Incident, Impact, Intelligence, Recovery | incident chain | medium |
| Notification, Audit, Reporting, Integration | support | low |

## Database Architecture
PostgreSQL system of record (Flyway, tenant column, optimistic locking, soft delete), Neo4j dependency graph, Redis cache, pgvector RAG store. Full schema: [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md).

## API
Versioned REST (`/api/v1`), RFC 7807 errors, OpenAPI served from the app: [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md).

## Local Installation
```bash
# 1. infrastructure
cd deploy/docker && docker compose up -d
# 2. backend
cd ../../backend && ./mvnw verify && ./mvnw spring-boot:run -pl nexusflow-platform
# 3. frontend
cd ../frontend && npm install && npm run dev
```
Default: gateway `:8081`, platform `:8080`, UI `:5173`. Actuator: `/actuator/health`.

## Docker Setup
`deploy/docker/docker-compose.yml` brings up PostgreSQL, Neo4j, Redis, Kafka (+ UI), and (profile `app`) the built platform image. Build images with `docker build -f deploy/docker/Dockerfile.platform -t nexusflow-platform ./backend`.

## AWS Deployment
Terraform in `deploy/terraform` (ECS Fargate, RDS Multi-AZ, ElastiCache, MSK, S3, EventBridge, WAF, KMS, Secrets Manager). See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md). No availability SLA is claimed until deployment architecture and operational testing support one.

## Security
[docs/SECURITY.md](docs/SECURITY.md) — Argon2id, MFA, per-tenant rate limits, KMS/Secrets Manager, append-only audit, AI guardrails, kill switch.

## Testing
```bash
cd backend && ./mvnw verify           # unit + Testcontainers integration
cd ../frontend && npm test            # vitest
```
Layers: unit, integration (PostgreSQL/Neo4j/Kafka via Testcontainers), contract (WireMock), security & tenant-isolation gates, load (k6), E2E (Playwright).

## Documentation
[System Design](docs/SYSTEM_DESIGN.md) · [Architecture](docs/ARCHITECTURE.md) · [Database](docs/DATABASE_SCHEMA.md) · [API](docs/API_DOCUMENTATION.md) · [Security](docs/SECURITY.md) · [Deployment](docs/DEPLOYMENT.md) · [PRD](docs/PRD.md) · [Roadmap](docs/ROADMAP.md)

## Roadmap (phases)
1. Foundation & architecture 2. Auth & tenancy 3. Registry & graph 4. Ingestion & incidents 5. Impact analysis 6. AI & RAG 7. Recovery & approvals 8. Frontend 9. Hardening 10. AWS deployment. Detail: [docs/ROADMAP.md](docs/ROADMAP.md).

## Contributing
[docs/CONTRIBUTING.md](docs/CONTRIBUTING.md)

## License
Proprietary — © NexusFlow. (Switch to a license of choice before open-sourcing; no OSS license is granted by this repository.)
