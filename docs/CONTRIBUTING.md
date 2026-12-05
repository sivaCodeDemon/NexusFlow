# Contributing to NexusFlow

## Workflow
1. Branch from `main`: `feat/<context>-<topic>` or `fix/<id>`.
2. Keep PRs scoped to one bounded context; include tests (unit mandatory, integration for behavior).
3. `./mvnw verify` and frontend `npm run lint && npm test` must pass; SonarQube gate must be green.
4. Every migration is forward-only; never edit an applied Flyway version.
5. No secrets in code or logs. No cross-context table access. No entity types in controllers.
6. Review by at least one context owner; security-sensitive paths (auth, recovery, approvals) need two.

## Definition of Done
- Code + tests + docs updated
- Migration provided where schema changes
- Audit trail covered for new state changes
- OpenAPI spec regenerated
- CHANGELOG entry

## Branch protection
`main`: required checks (build, tests, sonar, scans), no direct pushes, linear history.
