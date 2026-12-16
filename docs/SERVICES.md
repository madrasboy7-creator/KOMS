# KOMS — Services & Integration Boundaries

## 1. Backend Modules & Services (`backend/api/`)

| Module | Status (Phase 1) | Responsibility |
| :----- | :--------------- | :------------- |
| `AppModule` | Implemented | Root NestJS module wiring configuration, logging, health, database, and auth boundaries |
| `ConfigModule` | Implemented | Loads and validates environment variables (`NODE_ENV`, `PORT`, `DATABASE_URL`, Supabase keys, Swagger flag) at startup |
| `HealthModule` | Implemented | Exposes `GET /api/v1/health/live` and `GET /api/v1/health/ready` |
| `DatabaseModule` | Placeholder + Probe Interface | Encapsulates PostgreSQL/Prisma lifecycle and provides `checkConnectivity()` for readiness probes |
| `AuthModule` | Placeholder | Encapsulates Supabase JWT verification, active portal resolution, and RBAC/permission guard contracts |

### Planned Domain Service Modules (Future Phases)
- `OrganizationsModule` & `DojosModule` (Grand Master governance)
- `MembershipsModule` & `RegistrationApplicationsModule` (Public intake + Master approval workflow)
- `PermissionsModule` (Master-managed explicit Senior grants)
- `AttendanceModule`, `FeesModule`, `EventsModule`, `CertificatesModule`, `AnnouncementsModule`
- `AuditModule` (Immutable governance & security audit trail)

## 2. External Managed Services (`infrastructure/`)

- **Supabase PostgreSQL**: Authoritative relational database with Row-Level Security (RLS) policies defined in `infrastructure/supabase/migrations/`.
- **Supabase Auth**: Identity provider issuing JWTs validated by `AuthModule`.
- **Firebase Cloud Messaging (FCM)**: Planned push notification delivery for Master approval alerts, dojo announcements, and event updates (`infrastructure/firebase/`).

## 3. Android Client Services (`app/src/main/java/com/koms/app/`)

- **Network Service (`core/network/`)**: OkHttp + Retrofit API client configured for `/api/v1/` with auth/session header interceptor boundaries.
- **Local Persistence (`data/local/`)**:
  - `KomsDatabase` (Room) for structured offline projections.
  - `SessionPreferencesDataStore` (DataStore Preferences) for lightweight user/session metadata.
- **Background Sync (`core/worker/`)**: `WorkManager` (`@HiltWorker`) foundation for deferred synchronisation when connectivity is restored.
- **Navigation (`ui/navigation/`)**: Single role-based Jetpack Compose Navigation host mapping authenticated/public portal states to destinations.
