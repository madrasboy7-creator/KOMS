# KOMS — Deployment & Environment Strategy

## 1. Environments

| Environment | Purpose | Backend (`backend/api`) | Database & Auth | Android (`app/`) |
| :---------- | :------ | :---------------------- | :-------------- | :--------------- |
| **Local Development** | Feature development & verification | Node.js `>=22` / NestJS dev server | Local Postgres or dev Supabase project | Debug APK (`applicationId = com.koms.app`) |
| **Staging** | Integration & QA verification | Containerized NestJS API | Staging Supabase project + Prisma migrations | Internal test build pointing to staging API |
| **Production** | Live organisation operations | Managed Node/Container host | Production Supabase PostgreSQL + RLS + Auth | Signed Play/Release AAB (signing keys kept outside Git) |

## 2. Backend & Database Deployment Rules

1. **Pre-Deploy Verification Gate**:
   - No automated deployment runs until backend compilation, unit/e2e tests, Prisma schema validation, and database connectivity checks pass.
2. **Database Migrations**:
   - Schema changes are tracked via Prisma migrations (`backend/api/prisma/`) and PostgreSQL RLS/policy SQL migrations (`infrastructure/supabase/migrations/`).
   - Migrations run explicitly against target environments with backup/rollback procedures—never implicitly via destructive schema push in production.
3. **Health Probes**:
   - Container orchestrators / load balancers must probe:
     - Liveness: `GET /api/v1/health/live`
     - Readiness: `GET /api/v1/health/ready` (verifies database connectivity)

## 3. Android Release Hygiene

- Release keystores (`*.jks`, `*.keystore`, `keystore.properties`) and Firebase client config secrets must remain outside version control and be injected securely at release build time.

## 4. CI/CD Automation Boundaries

- GitHub Actions workflows in `.github/workflows/` validate Android builds, Android unit tests, Backend builds, and Backend tests with least-privilege `contents: read` permissions.
- Automated deployment workflows are intentionally withheld until backend database integration and staging environments are verified.
