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

## 4. Implemented & Planned Portal Endpoint Groups

| Prefix | Primary Portal(s) | Status | Responsibility |
| :----- | :---------------- | :----- | :------------- |
| `/api/v1/public/*` | Public | Implemented (Phase 2) | Public dojos, public events/tournaments, registration application submission |
| `/api/v1/auth/*` | Authenticated | Implemented (Phase 2) | Supabase Auth login/refresh/logout, session profile, active role & scoped permissions resolution |
| `/api/v1/student/*` | Student | Implemented (Phase 3 + Phase 6 Hardening) | Self-service profile (`AuditLog` + active `isActive` guard), assigned dojo (`GET /dojo`), attendance (`GET /attendance` + `/attendance/summary`, IST + range validation), manual INR fees (`GET /fees`, `/fees/history`, `/fees/receipts` with paise math), gradings, achievements, certificates, tournaments (`GET /tournaments`), events (`GET /events`), QR ID, announcements, notifications, and FCM device tokens (`POST`/`DELETE /notifications/device-tokens`) |
| `/api/v1/dojo/:dojoId/*` | Master | Implemented (Phase 4 + Polish) | Application approve/reject/`request-correction`, students (`TRANSFERRED`/contact edit), Senior permission grants, attendance + QR check-in, manual INR fees, gradings, achievements/certificates, events & participant rosters, 5-judge tournaments, reports, targeted announcements, settings, audit logs |
| `/api/v1/senior/*` | Senior (Zero Auto Privileges) | Implemented (Phase 5) | Strictly permission-gated delegated operations (`APPLICATION_VIEW`..`DOJO_SETTINGS_VIEW`), immediate `403` on missing/revoked permission, read-only students/settings, QR check-in, manual INR fees, 5-judge assigned scoring |
| `/api/v1/org/*` | Grand Master | Planned (Phase 6) | Organisation policies, dojo provisioning, Master assignments, aggregate reports, org audit logs |
