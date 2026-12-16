# KOMS — REST API Specification

## 1. API Design Standards

- **Protocol & Format**: HTTPS REST returning `application/json`.
- **Base Prefix & URI Versioning**: `/api/v1` (configured globally in NestJS via `VersioningType.URI` + `setGlobalPrefix('api')`).
- **Interactive Spec**: OpenAPI / Swagger served at `/api/docs` (configurable per environment).
- **Validation**: Strict DTO validation via `ValidationPipe` (`whitelist: true`, `forbidNonWhitelisted: true`, `transform: true`).
- **Authentication**: `Authorization: Bearer <supabase_jwt>` for authenticated portals (`Grand Master`, `Master`, `Senior`, `Student`). Public Portal endpoints explicitly declare public access via metadata decorators.

## 2. Standard Error Envelope

All unhandled and HTTP exceptions are normalized by `GlobalHttpExceptionFilter` into a predictable structure:

```json
{
  "success": false,
  "statusCode": 403,
  "error": "Forbidden",
  "message": "Master scope required for target dojo",
  "path": "/api/v1/dojos/123/students",
  "timestamp": "2026-12-16T16:00:00.000Z",
  "requestId": "req-uuid"
}
```

## 3. Implemented Foundation Endpoints (Phase 1)

| Method | Path | Auth | Purpose |
| :----- | :--- | :--- | :------ |
| `GET` | `/api/v1/health/live` | Public | Liveness probe confirming the NestJS process is running and responsive. |
| `GET` | `/api/v1/health/ready` | Public | Readiness probe verifying application readiness and database connectivity status (delegating to `DatabaseModule`). |

### Sample Liveness Response (`200 OK`)

```json
{
  "status": "ok",
  "service": "koms-api",
  "version": "v1",
  "timestamp": "2026-12-16T16:00:00.000Z"
}
```

### Readiness Behavior (`GET /api/v1/health/ready`)

- Queries `DatabaseModule` to check PostgreSQL connectivity.
- Returns `200 OK` when the database connection check succeeds.
- Returns `503 Service Unavailable` when the database is not yet configured or fails connectivity verification, preventing traffic from routing to an unready instance.

## 4. Planned Endpoint Groups (Subsequent Phases)

| Prefix | Primary Portal(s) | Responsibility |
| :----- | :---------------- | :------------- |
| `/api/v1/public/*` | Public | Public dojos, public events/tournaments, registration application submission |
| `/api/v1/auth/*` | Authenticated | Session profile, active role & scoped permissions resolution |
| `/api/v1/org/*` | Grand Master | Organisation policies, dojo provisioning, Master assignments, aggregate reports, audit logs |
| `/api/v1/dojo/*` | Master, Senior (scoped) | Student approvals, student records, Senior permission grants, attendance, fees, branch events/reports |
| `/api/v1/student/*` | Student | Self-service profile, attendance, fees, certificates, achievements, QR ID, announcements |
