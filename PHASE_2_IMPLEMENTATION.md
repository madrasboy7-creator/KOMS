# KOMS — Phase 2 Implementation Summary
## Authentication, Role-Based Session Management & Complete Public Portal

## 1. Features Completed

### 1.1 Authentication & Secure Session Management
- **Member Login Workflow (`POST /api/v1/auth/login`)**:
  - Supports email or mobile identifier + password validation, show/hide password toggle, remember-session preference, loading indicator, field-level validation errors, and centralized backend/network error handling.
  - Forgot-password recovery dialog (`POST /api/v1/auth/forgot-password`) wired to Supabase Auth recovery.
- **Hardware/OS-Backed Token Persistence (`KeystoreTokenStorage`)**:
  - Access and refresh tokens are encrypted with an AES-256-GCM key stored in `AndroidKeyStore` (`koms_auth_session_aes_key`) inside `koms_secure_tokens` (`SharedPreferences`), excluded from Android cloud backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`).
  - Non-remembered sessions (`rememberSession = false`) remain in volatile memory only and clear persisted encrypted entries.
- **Backend-Authoritative Role & Permission Resolution**:
  - Startup restoration (`KomsRootViewModel` -> `AuthRepositoryImpl.restoreSession()`) validates tokens against `GET /api/v1/auth/me` (or refreshes expired tokens via `POST /api/v1/auth/refresh`) and resolves `GRAND_MASTER`, `MASTER`, `SENIOR`, or `STUDENT` strictly from backend `user_role_assignments`, `memberships` (`ACTIVE` check for students), and `senior_permission_grants` (non-inherited for seniors).
  - Locally stored `active_portal` in DataStore is treated strictly as non-authoritative UI metadata and never grants access to privileged portals.
- **401 Handling, Expiry & Logout**:
  - OkHttp `AuthInterceptor` attaches `Authorization: Bearer <token>` to authenticated calls, performs single-flight token refresh on `401`, and emits `SessionExpiryNotifier` on refresh failure—clearing tokens and routing back to Login/Public Portal.
  - Logout (`POST /api/v1/auth/logout`) clears Keystore tokens + DataStore preferences and clears the Navigation back stack so Android Back cannot reopen protected routes.

### 1.2 Complete Public Portal
- **Public Home**: Organisation introduction, recognised karate styles, quick-action cards (Browse Dojos, Public Events, Tournaments, Student Registration), public announcements, featured dojos, upcoming events, and upcoming tournaments.
- **Dojo Directory & Dojo Details**: Search by name/code/city/state, city filter chips, paginated loading (`Load more`), offline cached fallback, location & styles display, dojo-hosted upcoming public events, and direct registration CTA.
- **Public Events & Event Details**: `Upcoming`, `Past`, and `All` filter chips, paginated list of `is_public = true` events, full event details, and host dojo link.
- **Public Tournaments & Tournament Details**: `Upcoming`, `Past`, and `All` filter chips, paginated list of `is_public = true` tournaments, and public division/category details (`KATA`, `KUMITE`, `KOBUDO`) without 5-judge scoring controls.
- **Student Registration Application**:
  - Form strictly aligned with `student_applications` (`dojoId`, `applicantName`, `applicantEmail`, `applicantPhone`, optional `dateOfBirth`, conditional `guardianName` required for minors `< 18`, optional `previousExperience`).
  - Submits to `POST /api/v1/public/applications` (`status = PENDING`), handles `409 Conflict` duplicate pending applications, displays a confirmation screen with reference code (`KOMS-APP-...`), and **never** grants `STUDENT` role or Student Portal access upon submission.

### 1.3 Offline Public Catalog Cache & Background Sync
- Extended Room (`KomsDatabase` v1 -> v2) with non-destructive `MIGRATION_1_2` for public organisations, dojos, events, tournaments, and announcements.
- Repositories serve cached public records when offline with `KomsCachedDataBanner` (showing last synced timestamp and Refresh action), while never queuing personal registration forms offline.
- `SyncHealthWorker` safely refreshes the public catalog in the background when connectivity returns.

---

## 2. Screens Implemented
- `LoginScreen` (`app/src/main/java/com/koms/app/feature/auth/LoginScreen.kt`)
- `PublicHomeScreen` (`app/src/main/java/com/koms/app/feature/publicportal/PublicHomeScreen.kt`)
- `DojoDirectoryScreen` (`app/src/main/java/com/koms/app/feature/publicportal/DojoDirectoryScreen.kt`)
- `DojoDetailsScreen` (`app/src/main/java/com/koms/app/feature/publicportal/DojoDetailsScreen.kt`)
- `PublicEventsScreen` (`app/src/main/java/com/koms/app/feature/publicportal/PublicEventsScreen.kt`)
- `EventDetailsScreen` (`app/src/main/java/com/koms/app/feature/publicportal/EventDetailsScreen.kt`)
- `PublicTournamentsScreen` (`app/src/main/java/com/koms/app/feature/publicportal/PublicTournamentsScreen.kt`)
- `TournamentDetailsScreen` (`app/src/main/java/com/koms/app/feature/publicportal/TournamentDetailsScreen.kt`)
- `StudentRegistrationScreen` (`app/src/main/java/com/koms/app/feature/publicportal/StudentRegistrationScreen.kt`)
- `RegistrationConfirmationScreen` (`app/src/main/java/com/koms/app/feature/publicportal/RegistrationConfirmationScreen.kt`)
- Protected portal gate & authenticated verification shell (`ProtectedPortalGate` / `AuthenticatedPortalPlaceholder` in `KomsNavHost.kt`) for `STUDENT`, `SENIOR`, `MASTER`, and `GRAND_MASTER` routes (full portal UIs reserved for later phases).

---

## 3. Files Created & Modified

### 3.1 Android Created Files
- `app/src/debug/AndroidManifest.xml`
- `app/schemas/com.koms.app.data.local.KomsDatabase/2.json`
- `app/src/main/java/com/koms/app/core/security/TokenStorage.kt`
- `app/src/main/java/com/koms/app/core/network/ApiDtos.kt`
- `app/src/main/java/com/koms/app/core/network/ApiErrorParser.kt`
- `app/src/main/java/com/koms/app/core/network/AuthInterceptor.kt`
- `app/src/main/java/com/koms/app/data/local/PublicCatalogEntities.kt`
- `app/src/main/java/com/koms/app/data/local/PublicCatalogDao.kt`
- `app/src/main/java/com/koms/app/data/repository/AuthRepositoryImpl.kt`
- `app/src/main/java/com/koms/app/data/repository/PublicPortalRepositoryImpl.kt`
- `app/src/main/java/com/koms/app/data/repository/RepositoryModule.kt`
- `app/src/main/java/com/koms/app/domain/model/AuthModels.kt`
- `app/src/main/java/com/koms/app/domain/model/PublicModels.kt`
- `app/src/main/java/com/koms/app/domain/repository/AuthRepository.kt`
- `app/src/main/java/com/koms/app/domain/repository/PublicPortalRepository.kt`
- `app/src/main/java/com/koms/app/ui/components/KomsDateFormatter.kt`
- `app/src/main/java/com/koms/app/ui/components/KomsComponents.kt`
- `app/src/main/java/com/koms/app/ui/components/PublicCards.kt`
- `app/src/main/java/com/koms/app/feature/auth/LoginViewModel.kt`
- `app/src/main/java/com/koms/app/feature/auth/LoginScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/PublicHomeViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/PublicHomeScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/DojoDirectoryViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/DojoDirectoryScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/DojoDetailsViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/DojoDetailsScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/PublicEventsViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/PublicEventsScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/EventDetailsViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/EventDetailsScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/PublicTournamentsViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/PublicTournamentsScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/TournamentDetailsViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/TournamentDetailsScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/StudentRegistrationViewModel.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/StudentRegistrationScreen.kt`
- `app/src/main/java/com/koms/app/feature/publicportal/RegistrationConfirmationScreen.kt`
- `app/src/test/java/com/koms/app/TestFakes.kt`
- `app/src/test/java/com/koms/app/AuthRepositoryAndSessionTest.kt`
- `app/src/test/java/com/koms/app/LoginViewModelTest.kt`
- `app/src/test/java/com/koms/app/PublicPortalViewModelsTest.kt`
- `app/src/test/java/com/koms/app/StudentRegistrationViewModelTest.kt`
- `app/src/test/java/com/koms/app/PublicPortalRepositoryCacheTest.kt`
- `app/src/androidTest/java/com/koms/app/PublicPortalAndAuthUiTest.kt`

### 3.2 Android Modified Files
- `gradle/libs.versions.toml`
- `app/build.gradle.kts`
- `app/src/main/res/xml/backup_rules.xml`
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/main/java/com/koms/app/core/network/KomsApiService.kt`
- `app/src/main/java/com/koms/app/core/network/NetworkModule.kt`
- `app/src/main/java/com/koms/app/core/worker/SyncHealthWorker.kt`
- `app/src/main/java/com/koms/app/data/local/KomsDatabase.kt`
- `app/src/main/java/com/koms/app/data/local/StorageModule.kt`
- `app/src/main/java/com/koms/app/ui/theme/Color.kt`
- `app/src/main/java/com/koms/app/ui/theme/Theme.kt`
- `app/src/main/java/com/koms/app/ui/theme/Type.kt`
- `app/src/main/java/com/koms/app/ui/navigation/KomsRoute.kt`
- `app/src/main/java/com/koms/app/ui/navigation/KomsRootViewModel.kt`
- `app/src/main/java/com/koms/app/ui/navigation/KomsNavHost.kt`
- `app/src/test/java/com/koms/app/KomsRootViewModelTest.kt`

### 3.3 Backend Created & Modified Files (`backend/api/`)
- **Created**:
  - `src/auth/auth.dto.ts`
  - `src/auth/auth.controller.ts`
  - `src/auth/supabase-auth.guard.ts`
  - `src/auth/auth.service.spec.ts`
  - `src/public/public.dto.ts`
  - `src/public/public.service.ts`
  - `src/public/public.controller.ts`
  - `src/public/public.module.ts`
  - `src/public/public.service.spec.ts`
  - `test/phase2-api.e2e-spec.ts`
- **Modified**:
  - `.env.example`
  - `src/config/env.validation.ts`
  - `src/auth/auth.decorators.ts`
  - `src/auth/auth.service.ts`
  - `src/auth/auth.module.ts`
  - `src/app.module.ts`

---

## 4. Backend Endpoints Implemented & Used
All endpoints are prefixed with `/api/v1`:
- `GET /api/v1/health/live` (Public — existing)
- `POST /api/v1/auth/login` (Public — Supabase Auth password login + DB role/permission resolution)
- `POST /api/v1/auth/refresh` (Public — Supabase Auth refresh token + DB role/permission re-resolution)
- `POST /api/v1/auth/logout` (Authenticated — invalidates Supabase session)
- `GET /api/v1/auth/me` (Authenticated — returns authoritative `AuthUserSession`)
- `POST /api/v1/auth/forgot-password` (Public — Supabase Auth password recovery email)
- `GET /api/v1/public/home` (Public — active orgs, featured dojos, upcoming events/tournaments, public announcements)
- `GET /api/v1/public/dojos` (Public — search, city/state filter, pagination)
- `GET /api/v1/public/dojos/:dojoId` (Public — dojo details, styles, upcoming public events)
- `GET /api/v1/public/events` (Public — `upcoming`/`past`/`all` filter, pagination)
- `GET /api/v1/public/events/:eventId` (Public — event detail)
- `GET /api/v1/public/tournaments` (Public — `upcoming`/`past`/`all` filter, pagination)
- `GET /api/v1/public/tournaments/:tournamentId` (Public — tournament detail & public divisions)
- `POST /api/v1/public/applications` (Public — creates `PENDING` `student_applications` row)

---

## 5. Missing / Deferred API Contracts & Schema Notes
- **Public Dojo Contact / Media / Instructor Fields**: The current `dojos` table in `backend/api/prisma/schema.prisma` stores `id, organisation_id, name, code, address, city, state, country, is_active` and does not include public `phone`, `email`, `logo_url`, `description`, or `instructor_summary` columns, and `dojo_settings` has no `PUBLIC` RLS read policy. Public screens render all schema-backed fields without inventing unbacked columns.
- **Unauthenticated Application Status Tracking**: `student_applications` PostgreSQL RLS allows `PUBLIC` `INSERT` (`PENDING`) only and restricts `SELECT` to authenticated `applicant_user_id`, Dojo Master, or `APPLICATION_VIEW` Senior. Unauthenticated status lookup was intentionally omitted to respect RLS.
- **Portal Operational APIs**: `/api/v1/org/*`, `/api/v1/dojo/*`, and `/api/v1/student/*` remain deferred to subsequent phases.

---

## 6. Database Changes & Migrations
- **PostgreSQL / Prisma**: No destructive or unrequested schema changes were made; existing Phase 2 PostgreSQL tables and RLS policies were reused directly via `PrismaService.withIdentityContext(...)`.
- **Android Room**: Upgraded `KomsDatabase` from `version = 1` to `version = 2` with non-destructive `KomsDatabase.MIGRATION_1_2` (`CREATE TABLE IF NOT EXISTS` for `cached_organisations`, `cached_dojos`, `cached_public_events`, `cached_public_tournaments`, `cached_public_announcements`) and exported schema `app/schemas/com.koms.app.data.local.KomsDatabase/2.json`.

---

## 7. Security Decisions
- **Zero Client-Side Authority**: `SessionPreferencesDataStore` (`active_portal`) is non-authoritative UI metadata. Entering `StudentPortal`, `SeniorPortal`, `MasterPortal`, or `GrandMasterPortal` requires `SessionState.Authenticated` verified by `GET /api/v1/auth/me` or `POST /api/v1/auth/login` + `ProtectedPortalGate` in `KomsNavHost`.
- **Keystore Encryption**: Tokens are encrypted at rest with `AES/GCM/NoPadding` (`AndroidKeyStore`) and excluded from Android backups.
- **No Mock Auth / No Offline Privilege Escalation**: Backend returns `503` if Supabase Auth is unconfigured rather than faking login; Android refuses to unlock privileged portals from stale local preferences when offline/unverified.
- **Release Cleartext Hardening**: Cleartext HTTP for local emulator dev (`http://10.0.2.2:3000/api/v1/`) is enabled in `app/src/debug/AndroidManifest.xml` only, keeping release builds HTTPS-only.

---

## 8. Tests Executed & Verification Results
- **Backend (`backend/api`)**:
  - `npm --prefix backend/api run build` — **Passed**
  - `npm --prefix backend/api test` — **5/5 suites passed (21/21 tests passed)** (`env.validation.spec.ts`, `prisma.service.spec.ts`, `health.controller.spec.ts`, `auth.service.spec.ts`, `public.service.spec.ts`)
  - `npm --prefix backend/api run test:e2e -- test/health.e2e-spec.ts test/phase2-api.e2e-spec.ts` — **2/2 suites passed (7/7 tests passed)** (note: `test/phase2-database.e2e-spec.ts` requires `TEST_DIRECT_URL` and `TEST_POOLED_URL` for live PostgreSQL and was not run in this environment)
- **Android Build & JVM Unit Tests**:
  - `.\gradlew.bat assembleDebug testDebugUnitTest` — **BUILD SUCCESSFUL**, **8/8 test suites passed (23/23 tests passed, 0 failures, 0 skipped)** (`AuthRepositoryAndSessionTest`, `KomsProjectSmokeTest`, `KomsRootViewModelTest`, `LoginViewModelTest`, `PortalRoleHierarchyTest`, `PublicPortalRepositoryCacheTest`, `PublicPortalViewModelsTest`, `StudentRegistrationViewModelTest`)
- **Android Instrumentation / Compose UI Tests (Connected Device: `motorola edge 70 fusion - 17`)**:
  - `.\gradlew.bat connectedDebugAndroidTest` — **BUILD SUCCESSFUL**, `PublicPortalAndAuthUiTest`: **2/2 tests passed (0 failures, 0 skipped)**
- **Device Install & Launch**:
  - `adb install -r app/build/outputs/apk/debug/app-debug.apk` — **Success**
  - `adb shell am start -W -n com.koms.app/.MainActivity` — **Status: ok**, `LaunchState: COLD`, `TotalTime: 2420ms`

---

## 9. Known Issues & Next-Phase Items
- A local `.env` with `DATABASE_URL`, `SUPABASE_URL`, and `SUPABASE_ANON_KEY` is not configured in this workspace; therefore live end-to-end calls from the physical Motorola device against a running Supabase/PostgreSQL instance were verified via `MockWebServer` (Android) and mocked NestJS e2e tests rather than a live Supabase project.
- Full portal UIs and operational workflows for Student, Senior, Master, and Grand Master remain out of scope for Phase 2 and are ready for Phase 3+.
