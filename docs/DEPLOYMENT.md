# NexusFlow — Deployment

## 1. Environments

| Env | Purpose | Infra |
|---|---|---|
| dev | Local compose | docker compose |
| staging | Pre-prod, prod-like | AWS, separate Terraform workspace |
| production | Live | AWS, Multi-AZ |

## 2. Local Development

```bash
cd deploy/docker
docker compose up -d          # postgres, neo4j, redis, kafka (+ui), localstack(optional)
cd ../../backend
./mvnw verify                 # unit + Testcontainers integration tests
./mvnw spring-boot:run -pl nexusflow-platform
# new terminal:
cd ../frontend && npm install && npm run dev   # Vite dev server, proxy /api → :8080
```

Required env (never hardcoded): `POSTGRES_URL/USER/PASSWORD`, `NEO4J_URI/USER/PASSWORD`, `REDIS_HOST`, `KAFKA_BOOTSTRAP`, `JWT_SIGNING_KEY`, `LLM_API_KEY`.

## 3. AWS Reference Architecture (Terraform: `deploy/terraform/`)

- **Networking:** VPC, private subnets for compute/data, public ALB with WAF.
- **Compute:** ECS Fargate — `gateway` service (public-path target), `platform` service (private), autoscaling on CPU/ALB request count.
- **Data:** RDS PostgreSQL Multi-AZ (CMK-encrypted, automated backups + PITR), ElastiCache Redis (cluster mode off, TLS), MSK (3 brokers), S3 buckets (reports, runbooks, tf-state), ECR repos.
- **Async:** EventBridge bus + SQS queue for vendor event intake; SNS for notification fan-out.
- **Secrets:** Secrets Manager entries per service; task roles with least-privilege IAM; KMS CMKs for DB/S3/backups.
- **Observability:** CloudWatch log groups (JSON structured), metric alarms (5xx, p95 latency, consumer lag, DLQ depth > 0), dashboards per service.

Terraform layout: `modules/` (network, ecs-service, rds, msk, elasticache, s3, observability) × `envs/{staging,production}` workspaces. `terraform plan` review required before apply.

## 4. CI/CD (GitHub Actions)

Pipeline stages: build (Maven, Node) → unit tests → Testcontainers integration → SonarQube quality gate → dependency & container vulnerability scans → build/push images (ECR, tagged with git SHA) → deploy staging (ECS rolling) → smoke tests → manual approval → deploy production.

Rollback: ECS task definition rollback to previous image tag + `aws rds` PITR runbook for data-level recovery; deployment history retained 90 days.

## 5. Operational Runbooks (summary)

- **Kafka consumer lag:** scale platform service, check DLQ, replay via admin endpoint.
- **Kill switch engaged:** audit entry → triage → deliberate re-enable by two platform admins.
- **RDS failover:** Multi-AZ automatic; manual failover documented for maintenance windows.
- **Backup restore:** nightly snapshots + PITR window 7d (prod); restore test monthly in staging.
