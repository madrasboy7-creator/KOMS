# KOMS — Completed Features Inventory

Only features verified directly in code, build outputs, test runs, or live HTTP probes are listed as completed.

---

## 1. Phase 1 — Android & Backend Foundation
- **Android Single-Activity & Theme**: [MainActivity.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/MainActivity.kt), Material 3 theme (`ui/theme/Color.kt`, `Theme.kt`, `Type.kt`), `KomsApplication.kt`.
- **Hilt DI, Coroutines & Networking**: `CoreModule.kt`, `NetworkModule.kt` (60s Render cold-start timeouts), `AuthInterceptor.kt` (auto token refresh + 401 expiry flow), `ApiErrorParser.kt`, `KomsApiService.kt`.
- **Local Persistence & Background Sync**:
  - `KomsDatabase.kt` (Room `v4`, schemas `1.json`–`4.json` exported, non-destructive `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`).
  - `SessionPreferencesDataStore.kt` (non-authoritative portal hint preference).
  - `KeystoreTokenStorage` in [TokenStorage.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/core/security/TokenStorage.kt) (Android Keystore AES-256-GCM encryption).
  - `SyncHealthWorker.kt` & `WorkScheduler.kt` (Hilt WorkManager periodic liveness + offline public catalog sync).
- **Build Variants & Transport Security**:
  - [app/build.gradle.kts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/build.gradle.kts): `development`, `staging`, `production` (`https://koms.onrender.com/api/v1/`) flavors, R8 rules (`proguard-rules.pro`), conditional `keystore.properties` release signing.
  - Strict HTTPS `network_security_config.xml` (`cleartextTrafficPermitted="false"` on staging/production).
- **NestJS Backend Core**:
  - [main.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/main.ts), [app.module.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/app.module.ts), URI versioning (`/api/v1/*`), Swagger docs toggle, `GlobalHttpExceptionFilter`, `StructuredLogger`, `RequestLoggingInterceptor`, `RateLimitGuard`, `env.validation.ts`.
  - [health.controller.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/health/health.controller.ts): `GET /api/v1/health/live` & `GET /api/v1/health/ready` (`SELECT 1` connectivity check).
- **Database Schema & Migrations**:
  - All 42 PostgreSQL models in [schema.prisma](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/prisma/schema.prisma), 3 Prisma migrations + [0000_foundation_rls_helpers.sql](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/infrastructure/supabase/migrations/0000_foundation_rls_helpers.sql), triggers, RLS policies, roles, and 13 seeded `permissions`.
- **Git & CI Workflows**:
  - `.agents/hooks.json` (`guard-git-safety.ps1`, `verify-git-sync.ps1`), `.gitignore`, GitHub Actions (`android-build.yml`, `android-test.yml`, `backend-build.yml`, `backend-test.yml`), `render.yaml`, `backend/api/Dockerfile`.

## 2. Phase 2 — Authentication & Public Portal
- **Backend Auth & Public APIs**: `/api/v1/auth/*` (`login`, `refresh`, `logout`, `me`, `forgot-password`, HS256 + `ECC P-256` `ES256` IEEE-P1363 JWKS verification) and `/api/v1/public/*` (`home`, `dojos`, `dojos/:id`, `events`, `events/:id`, `tournaments`, `tournaments/:id`, `applications`).
- **Android Auth & Public UI**:
  - `LoginScreen.kt` / `LoginViewModel.kt`, `KomsRootViewModel.kt`, `PortalDestinationResolver` (`KomsRoute.kt`).
  - `PublicHomeScreen`, `DojoDirectoryScreen`, `DojoDetailsScreen`, `PublicEventsScreen`, `EventDetailsScreen`, `PublicTournamentsScreen`, `TournamentDetailsScreen`, `StudentRegistrationScreen` (creates pending application only, zero auto-STUDENT promotion), `RegistrationConfirmationScreen`.

## 3. Phase 3 & Phase 6 — Student Portal & Backend/DB Hardening
- **Backend Student APIs (`/api/v1/student/*`)**: `dashboard`, `profile` read & audited `phone`/`email` patch, `dojo` (assigned dojo + settings), `qr-id`, `qr-id/verify`, `attendance` & standalone `attendance/summary` (`Asia/Kolkata` IST date handling + `from <= to` validation), `gradings`, `achievements`, `certificates` & signed download metadata, `fees`, `fees/history`, & `fees/receipts` (paise-exact INR math, zero payment gateway), `tournaments` (Kata/Kumite/Kobudo + 5-judge results), `events`, `announcements`, `notifications`, and `notifications/device-tokens` (`POST`/`DELETE` FCM token lifecycle), all enforced with `Profile.isActive` + `Membership.status = 'ACTIVE'` + PostgreSQL RLS.
- **Android Student UI & Caching**:
  - `StudentDashboardScreen`, `StudentProfileScreen`, `StudentQrIdScreen` (HMAC token + ZXing `QrCodeImage`), `StudentAttendanceScreen`, `StudentGradingsScreen`, `StudentAchievementsScreen`, `StudentCertificatesScreen` & `CertificatePreviewScreen`, `StudentFeesScreen` (manual INR display, no payment gateway), `StudentAnnouncementsScreen`, `StudentNotificationsScreen`.
  - Room `v3` user-partitioned cache (`StudentCacheDao`) cleared on logout/expiry/account switch.

## 4. Phase 4 — Master Portal (& Phase 4 Polish)
- **Backend Master APIs (`/api/v1/dojo/:dojoId/*`)**: Strict `MASTER` + active `dojoId` verification via `withMasterDojoContext` + `AuditLog` entries across dashboard, registration approve/reject/`request-correction` (`NEEDS_CORRECTION` + applicant notification), students (`TRANSFERRED` status + `MembershipHistory` + permitted phone/email updates), Senior assignment & 13-permission toggles (zero automatic inheritance), attendance + QR check-in, gradings, achievements/certificates (`CERT-<YEAR>-<SEQ>`), manual INR fee accounting (exact paise math), events visibility + participant registrations viewer (`GET /events/:eventId/registrations`), 5-judge tournaments (Kata/Kumite/Kobudo, slots `1..5`, drop lowest+highest & sum middle 3), reports, role-targeted announcements (`AnnouncementTarget` `STUDENT`/`SENIOR`), settings, and read-only audit logs.
- **Android Master UI & Caching**:
  - `MasterDashboardScreen` (multi-dojo `DojoSelector`), `MasterApplicationsScreen` + Detail, `MasterStudentsScreen` + Detail, `MasterSeniorsScreen` + `MasterSeniorPermissionsScreen`, `MasterAttendanceScreen` + Session Detail (`CameraQrScannerView` CameraX+ZXing live scanner), `MasterGradingsScreen`, `MasterAchievementsCertificatesScreen`, `MasterFeesScreen`, `MasterEventsScreen`, `MasterTournamentsScreen` + Detail, `MasterReportsScreen`, `MasterAnnouncementsScreen`, `MasterSettingsAndAuditScreen`.
  - Room `v4` `(userId, dojoId)`-partitioned cache (`MasterCacheDao`, `MIGRATION_3_4`).

## 5. Phase 5 — Senior Instructor Portal (`PortalRole.SENIOR`)
- **Backend Senior APIs (`/api/v1/senior/*`)**: Enforces `@Portals(PortalRole.SENIOR)` + active `userRoleAssignment` (`SENIOR`) + explicit active non-expired `seniorPermissionGrant` checks (zero automatic privileges, immediate `403` when revoked), logging `AuditLog` (`actorRole = 'SENIOR'`), reusing exact paise manual INR fee logic, HMAC Student QR check-in, read-only student/settings access, and double-gated 5-judge tournament scoring (`TOURNAMENT_SCORE` + explicit `JudgeAssignment` slot `1..5`).
- **Android Senior UI**: Replaced placeholder with `ProtectedSeniorContent`, `SeniorDashboardScreen` (multi-dojo selector + dynamic module cards rendered strictly from backend-confirmed `grantedPermissions` + Zero Automatic Privileges notice), and 9 permission-scoped operational screens in `SeniorScreens.kt` (reusing `CameraQrScannerView` and `MasterComponents`).
- Full details documented in [PHASE_5_IMPLEMENTATION.md](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/docs/PHASE_5_IMPLEMENTATION.md).
