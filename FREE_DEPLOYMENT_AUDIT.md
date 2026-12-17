# FREE_DEPLOYMENT_AUDIT.md — Technical Audit for KOMS Free Cloud Deployment

## 1. Completed

- Inspected the full backend (`backend/api/`), database schema/migrations (`backend/api/prisma/` & `infrastructure/supabase/`), Android module (`app/`), CI workflows (`.github/workflows/`), and installed plugin/CLI tooling.

### Audit Matrix (Codebase vs. Requirements)

| Area | Audited Implementation State |
| :--- | :--- |
| **Backend Framework & Language** | NestJS 11 (`@nestjs/common ^11.0.0`), TypeScript 5.7 (`Node 22`), Express HTTP adapter at `backend/api/src/main.ts`. |
| **Database Engine & Schema** | PostgreSQL 15+ (Supabase PostgreSQL) via Prisma `6.19.3` (`pg ^8.23.1`). `backend/api/prisma/schema.prisma` defines all **42 models** across 12 modules matching `docs/DATABASE.md`, backed by 3 Prisma migrations + `infrastructure/supabase/migrations/0000_foundation_rls_helpers.sql` (`koms_security` schema, `pgcrypto`, triggers, RLS policies). |
| **API Endpoints Implemented** | `/api/v1/health/*`, `/api/v1/auth/*`, `/api/v1/public/*`, `/api/v1/student/*`, `/api/v1/dojo/:dojoId/*`. |
| **Authentication Mechanism** | `AuthService` integrates with Supabase Auth GoTrue REST API (`SUPABASE_URL`, `SUPABASE_ANON_KEY`) + JWT/JWKS validation (`SUPABASE_JWT_SECRET`) + PostgreSQL `profiles`/`user_role_assignments` resolution. |
| **Database Connection Currently Active** | None configured locally (`backend/api/.env` absent; `DATABASE_URL`/`DIRECT_URL` unset in workspace). Existing backend Jest suites run with mocked Prisma services, and `test/phase2-database.e2e-spec.ts` skips without `TEST_DIRECT_URL`/`TEST_POOLED_URL`. |
| **File Upload Implementation** | `media_objects` table exists in PostgreSQL, **but zero object-storage upload or signed-URL endpoints exist** in `backend/api/src/`. |
| **Push Notification & Email Implementation** | `notifications`, `notification_deliveries`, `notification_outbox`, `device_tokens` tables exist, plus Student in-app notification endpoints. **Zero Firebase Admin push dispatchers and zero transactional email (Resend) senders exist** in `backend/api/src/`. |
| **Android API Base URL & Variants** | Previously hardcoded `http://10.0.2.2:3000/api/v1/`. Now split into 3 product flavors (`development`, `staging`, `production`) in `app/build.gradle.kts`, with strict HTTPS `network_security_config.xml` for `staging`/`production` and 60s OkHttp timeouts for Render cold starts. |
| **Real Backend vs. Local/Mock Audit** | Android repositories (`PublicPortalRepositoryImpl`, `StudentPortalRepositoryImpl`, `MasterPortalRepositoryImpl`, `AuthRepositoryImpl`) make **real Retrofit HTTP calls** with no hardcoded mock responses (Room serves only as an offline cache after prior real API sync). Without a deployed backend URL, a physical Android phone cannot reach `10.0.2.2:3000`. |

## 2. Tested successfully

- `npm --prefix backend/api run prisma:validate` -> Valid schema (`42` models).
- `npm --prefix backend/api run build` -> NestJS compiled cleanly.
- `npm --prefix backend/api test` -> 7/7 unit suites (34/34 tests) passed (mocked Prisma).
- `npm --prefix backend/api run test:e2e -- test/health.e2e-spec.ts test/phase2-api.e2e-spec.ts test/phase3-student.e2e-spec.ts test/phase4-master.e2e-spec.ts` -> 4/4 suites (15/15 tests) passed.
- `.\gradlew.bat assembleDevelopmentDebug assembleProductionDebug testDevelopmentDebugUnitTest assembleProductionRelease bundleProductionRelease` -> Built cleanly; 37/37 Android unit tests passed; R8 minified Release APK & AAB succeeded.

## 3. Configured but not verified

- Backend containerization (`backend/api/Dockerfile`), Render Blueprint (`render.yaml`), sliding-window `RateLimitGuard`, graceful `SIGTERM` shutdown hooks, `0.0.0.0` bind, and Android `staging`/`production` HTTPS URLs are configured in source and awaiting live cloud deployment.

## 4. Requires owner action

- Sign in to the installed `supabase` plugin/MCP account (`<plugin-card catalog-id="supabase"></plugin-card>`), or supply Supabase staging/production project credentials (`DATABASE_URL`, `DIRECT_URL`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_JWT_SECRET`).
- Confirm preference on **Cloudflare R2** (requires a credit card / billing profile on Cloudflare even for the free tier) vs **Supabase Free Storage** (1 GB card-free).
- Create Render Web Service, Firebase Spark project (`google-services.json`), Resend API key, and local release signing keystore (`keystore.properties`).

## 5. Blocked

- **Step 5+ Live Cloud Provisioning & Remote Verification** (`Deploy staging database`, `Deploy backend`, `Verify live API connectivity`, `Signed Release 1.0`) are blocked until external cloud accounts are authenticated/created by the owner.

## 6. Not implemented

- Object-storage upload/download endpoints (`media_objects` backend integration with R2 or Supabase Storage).
- Firebase Cloud Messaging (`google-services.json`, Android `FirebaseMessagingService`, device token registration, backend Firebase Admin sender) and Firebase Crashlytics SDK wiring.
- Resend transactional email dispatcher.
