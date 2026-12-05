# NexusFlow — API Documentation (v1)

Base: `https://<host>/api/v1` · Auth: `Authorization: Bearer <JWT>` or `X-API-Key` · Tenant: `X-Tenant-Id` (validated server-side against the principal). OpenAPI 3 spec is generated at build time (`springdoc`) and served at `/v3/api-docs` / `/swagger-ui`.

Errors follow RFC 7807 (`application/problem+json`): `type`, `title`, `status`, `detail`, `instance`, plus `code`, `tenantId`, `traceId`.

## Authentication & Users
| Method | Path | Body → Response |
|---|---|---|
| POST | `/auth/register` | `{email, password, orgName}` → 201 `UserDto` |
| POST | `/auth/login` | `{email, password, totp?}` → 200 `{accessToken, refreshToken, mfaRequired?}` |
| POST | `/auth/refresh` | `{refreshToken}` → 200 tokens |
| POST | `/auth/logout` | — → 204 (revokes session) |
| POST | `/auth/password-reset/request` | `{email}` → 204 (always) |
| POST | `/auth/password-reset/confirm` | `{token, newPassword}` → 204 |
| POST | `/auth/mfa/enroll` | — → 200 `{secret, qrUri}` |
| POST | `/auth/mfa/verify` | `{code}` → 204 |
| GET | `/users` · POST `/users` · PATCH `/users/{id}` · DELETE `/users/{id}` | RBAC: ORG_ADMIN |
| POST | `/api-keys` · GET · DELETE `/api-keys/{id}` | ORG_ADMIN |

## Tenancy & Organization
| POST | `/tenants` | Platform Admin provisions a tenant → 201 `TenantDto` |
|---|---|---|
| POST | `/organizations` | 201 `OrganizationDto` |
| GET | `/organizations` · GET/PATCH `/organizations/{id}` | ORG_ADMIN |

## Assets & Dependencies
| POST | `/assets` | `AssetDto` → 201; validates type, criticality, RTO/RPO |
|---|---|---|
| GET | `/assets?type&status&environment&page&size` | 200 page `AssetDto` |
| GET · PATCH · DELETE | `/assets/{assetId}` | 200 / 200 / 204 (soft delete) |
| POST | `/assets/import` (multipart CSV) | 202 `{batchId}` → validation report |
| POST | `/dependencies` | `{sourceAssetId, targetAssetId, type, criticality, optional}` → 201; rejects self/cycle |
| GET | `/dependencies/graph?orgId&assetId&depth` | 200 `{nodes[], edges[]}` |
| GET | `/dependencies/blast-radius/{assetId}` | 200 `{affectedAssets[], affectedProcesses[], maxDepth}` |
| GET | `/dependencies/critical-path?from&to` | 200 path or 404 |
| GET | `/dependencies/cycles` | 200 list of cycles |

## Events
| POST | `/events` | normalized `EventDto` with `eventId` → 202 (idempotent; duplicate returns prior result) |
|---|---|---|
| GET | `/events?status&from&to` | 200 page |
| POST | `/events/{id}/replay` | 202 (ADMIN) |

## Incidents
| POST | `/incidents` | 201 `IncidentDto` (or correlates into existing) |
|---|---|---|
| GET | `/incidents?status&severity&orgId&page` | 200 page |
| GET | `/incidents/{id}` · PATCH (status/owner/severity) | 200 |
| GET | `/incidents/{id}/impact` | 200 `ImpactDto` (measured + estimated fields labelled) |
| POST | `/incidents/{id}/investigate` | 202 `{investigationId}` (AI assists, async) |
| GET | `/incidents/{id}/recommendations` | 200 `[RecommendationDto]` each with `evidence[]`, `confidence`, `risks[]`, `requiresApproval` |
| GET | `/incidents/{id}/timeline` | 200 `[IncidentEventDto]` |
| POST | `/incidents/{id}/escalate` | `{toRole, reason}` → 200 |
| POST | `/incidents/{id}/search` (NL) | `{query}` → 200 ranked incidents with matched snippets |

## Recovery
| POST | `/recovery-workflows` | `{incidentId, steps[]}` (catalog-typed) → 201; holds if approvals required |
|---|---|---|
| GET | `/recovery-workflows/{id}` | 200 with executions |
| POST | `/recovery-workflows/{id}/execute` | 202; idempotent per (workflow, run) |
| POST | `/recovery-workflows/{id}/cancel` | 202 (kill switch at workflow level) |
| POST | `/recovery-workflows/kill` | GLOBAL kill (PLATFORM_ADMIN) → 202 halts all RUNNING executions |
| GET | `/approvals?status=PENDING` | 200 (scoped by approver role) |
| POST | `/approvals/{id}/approve` | `{reason}` → 204; enforces dual control for CRITICAL |
| POST | `/approvals/{id}/reject` | `{reason}` → 204 |

## Reporting & Ops
| GET | `/reports/operational-health?orgId&from&to` | 200 (MTTD, MTTR, downtime, recovery rate, SLA compliance) |
|---|---|---|
| GET | `/reports/incident-frequency` · `/reports/critical-dependencies` · `/reports/vendor-incidents` | 200 |
| GET | `/reports/{reportId}/export?format=csv|pdf` | 200 file (S3 presigned in prod) |
| GET | `/integrations` · POST `/integrations` · POST `/integrations/{id}/test` | ORG_ADMIN |
| GET | `/audit-logs?resourceType&resourceId&from&to` | 200 page (AUDITOR) |
| GET | `/notifications/rules` · POST/PATCH | severity policies |

## Async & Realtime
- Domain events on Kafka: `incident.*`, `recovery.*`, `approval.*`, `impact.assessed`, `asset.*` (JSON, CloudEvents envelope, `tenantid` header).
- SSE: `GET /api/v1/stream/incidents` (org-scoped push of lifecycle changes).
- Webhooks outbound: registered per-org, HMAC-signed, retried with backoff.

## Conventions
- Pagination: `page`/`size` (max 100), response `{content[], page, size, totalElements}`.
- Idempotency: mutation endpoints accept `Idempotency-Key` header where noted (events, workflow execute).
- Rate limits (gateway, per tenant): 1000 req/min default, 429 with `Retry-After`.
- Versioning: additive-only within v1; breaking changes → `/api/v2` with 12-month overlap.
