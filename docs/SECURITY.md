# NexusFlow — Security Architecture

## 1. Trust Model

| Boundary | Controls |
|---|---|
| Internet → Edge | AWS WAF (OWASP + rate rules), ALB TLS 1.2+ |
| Edge → Gateway | mTLS-ready internal listener, header allow-list |
| Gateway → Platform | JWT validation (RS256), tenant header injection, per-tenant rate limit |
| Service → Data | TLS, least-privilege DB users, KMS at-rest, Secrets Manager rotation |
| Platform → LLM | Egress allow-list, prompt PII stripping, no credentials in prompts |

## 2. Authentication

- Argon2id password hashing; strength policy; breach-list check on set.
- TOTP MFA (RFC 6238) opt-in, mandatory for ADMIN roles; recovery codes hashed.
- OAuth2/OIDC for federated org logins; platform is its own authorization server for the SaaS.
- Sessions: opaque server-side tokens (hash stored), revocation list in Redis; access tokens 15 min, refresh 8 h sliding with reuse detection.
- API keys: SHA-256 hash at rest, scoped, expiring, revocable.

## 3. Authorization

- RBAC with 7 roles × permission matrix; checks at service layer (`@PreAuthorize` + programmatic for scope).
- Object-level checks: every query filtered by `tenant_id` (repository base enforces); cross-tenant access test suite is a release gate.
- Approvals enforce role + (for CRITICAL) dual control.

## 4. Data Protection

- KMS CMKs: separate keys for DB, S3, backups, secrets.
- Field-level encryption for MFA secrets, integration credentials (envelope encryption).
- TLS 1.2+ everywhere; HSTS; secure cookies.

## 5. Secure Development

- Dependency & container scanning in CI (OWASP dependency-check, Trivy), SonarQube quality gate, no merge on HIGH+.
- SAST on every PR; secrets scanning (no credential ever in code — env/Secrets Manager only).
- Threat model reviewed per bounded context (STRIDE); the recovery catalog is the single sanctioned action vocabulary.

## 6. AI Security

- Provider-independent ports; egress restricted to configured endpoints.
- Prompt-injection resistance: retrieved documents are content-tagged; model output never interpreted as instructions to execute; recommendations only select catalog actions with validated parameters.
- Every AI output stored with model/provider for audit; token budgets per tenant.

## 7. Incident Response & Audit

- Immutable audit log (append-only, BRIN-indexed, CloudWatch alarms on admin actions).
- Breach notification runbook (GDPR 72h), tenant data isolation verification quarterly.
- Kill switch: platform-admin global halt for recovery executions, itself audited.

## 8. Compliance Posture

- GDPR: retention config, erasure workflow, DPA-ready processing records (per-tenant export).
- WCAG 2.1 AA-oriented UI components and keyboard flows.
- No availability SLA is published until deployment architecture and operational testing support one (per NFR-3).

## 9. Reporting Vulnerabilities

Security contact: `security@nexusflow.example`. Please do not open public issues for vulnerabilities.
