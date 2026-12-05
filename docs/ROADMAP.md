# NexusFlow — Development Roadmap

Each phase ships working, verified increments; every phase ends with a regression check that the previous phases still build and pass.

| Phase | Scope | Exit criteria |
|---|---|---|
| 1 | Repo, parent build, common kernel (errors, tenant context, outbox, event envelope), platform assembly, gateway, docker-compose, CI, Actuator/observability scaffolding | `./mvnw verify` green; compose stack boots platform against local PG; health endpoint live |
| 2 | IAM (Argon2id, JWT, MFA, sessions, API keys, RBAC, tenant isolation), tenant/org management, Flyway V1, isolation test suite | auth flows E2E; cross-tenant access test suite green |
| 3 | Asset registry + CSV import, Neo4j graph service, blast radius/cycles/critical path, Flyway V2 | graph queries verified against seeded topology |
| 4 | Event ingestion (REST+Kafka), dedup/correlation, DLQ/replay, incident lifecycle + timeline + SLA, Flyway V3 | simulated vendor event → incident, end to end |
| 5 | Impact engine (rules, measured vs estimated), Flyway impact tables | impact correct on reference scenario (payment gateway outage) |
| 6 | LLM port + adapters, RAG (S3 → pgvector), recommendations with evidence/confidence/risks, NL incident search, Flyway V6 | recommendation grounded with resolvable citations; guardrail tests green |
| 7 | Recovery catalog, orchestration engine, approvals (incl. dual control), kill switch, compensations, Flyway V4 | recovery executes idempotently; unauthorized/timeout paths tested |
| 8 | React dashboard (15 pages), dependency graph viz, SSE, notification service, Flyway V5 | full incident flow demonstrated in UI |
| 9 | Reporting + exports, load tests (k6), security tests (OWASP ZAP baseline), performance tuning, audit completeness | quality gates green; MTTR/MTTD reports correct |
| 10 | Terraform AWS, GitHub Actions deploy pipeline, staging deploy, runbooks, rollback drills | staging environment running full stack |
