# KOMS — Next Phase Decision & Implementation Plan

## 1. Evidence-Based Phase Decision

Based strictly on our codebase and infrastructure audit (not repeating completed Phases 1–4):
- **Phases 1, 2, 3, and 4 are COMPLETED** in source code and unit/UI/mock-e2e tests (`Public`, `Student`, `Master`, `Auth`, 42-table Prisma schema, and Render/Supabase connection).
- **The next incomplete portal phase in the KOMS hierarchy is:**

> **Phase 5 — Complete Senior Instructor Portal (`PortalRole.SENIOR`)**  
> *(with an immediate Pre-Phase-5 Cloud Verification & Security Hygiene step to rotate exposed credentials, seed initial Dojo/Master/Senior test records in Supabase, and verify live Android-to-Render-to-Supabase authentication)*

*(After Phase 5 is complete, only **Phase 6 — Grand Master Portal** and optional Release 1.0 integrations — Firebase FCM/Crashlytics, Object Storage uploads, Resend Email, Signed Play AAB — remain.)*

---

## 2. Exact Implementation Steps (In Priority Order)

### Pre-Phase-5 Step A: Security Rotation, Supabase Seeding & Live Verification
1. **Rotate Exposed Credentials Immediately**:
   - Reset Supabase DB password → update `DATABASE_URL` and `DIRECT_URL` on Render.
   - Rotate `sb_secret_...` in Supabase **API Keys → Secret keys**.
   - Regenerate `QR_SIGNING_SECRET` in Render.
2. **Verify Supabase Internals & Seed Initial Organisation/Dojo/Master**:
   - Confirm in Supabase SQL Editor (`information_schema.tables`, `pg_policies`, `storage.buckets`) that all 42 tables, triggers, RLS policies, roles, 13 permissions, and `koms-media` exist.
   - Create initial Master Auth user + seed `organisations`, `dojos`, `dojo_settings`, `karate_styles`, `belt_ranks`, `fee_types`, `profiles`, and `user_role_assignments` (`MASTER`).
3. **Run Live End-to-End Verification**:
   - Execute `backend/api/test/phase2-database.e2e-spec.ts` against a staging Supabase project (`TEST_DIRECT_URL`, `TEST_POOLED_URL`).
   - Log in as Master & Student from the Motorola phone (`app-production-debug.apk` → `https://koms.onrender.com/api/v1/`) over Wi-Fi and mobile data.
4. **Fix Minor CI/Gradle Script Hygiene**:
   - Document flavor-specific unit task names (`testDevelopmentDebugUnitTest`, `testProductionDebugUnitTest`, `testStagingDebugUnitTest`) in `docs/TESTING.md` so contributors don't hit `testDebugUnitTest` ambiguity.

### Phase 5 Step B: Complete Senior Instructor Portal (`PortalRole.SENIOR`)
1. **Backend Senior Module (`backend/api/src/senior/`)**:
   - Guard all routes under `/api/v1/senior/*` with `@Portals(PortalRole.SENIOR)`.
   - Enforce per-endpoint permission checks directly against active `senior_permission_grants` for the Senior's active `(organisation_id, dojo_id)` assignment (zero automatic privilege inheritance!).
   - Supported delegated workflows gated strictly by the 13 `permissions` in `ROLE_PERMISSION_MATRIX.md`:
     - `GET /senior/dashboard` (returns Senior identity, assigned dojo, active granted permission codes, and authorized summary cards)
     - `APPLICATION_VIEW` / `STUDENT_APPROVE`: view pending dojo applications (and approve/reject only when explicitly granted)
     - `STUDENT_VIEW`: view dojo student directory & details
     - `ATTENDANCE_VIEW` / `ATTENDANCE_MARK`: list sessions, mark attendance roster, scan Student QR ID check-ins
     - `GRADING_VIEW` / `GRADING_RECORD`: view/record permitted grading results
     - `FEE_VIEW` / `FEE_RECORD`: view assessments and record manual INR payments (no payment gateway)
     - `EVENT_MANAGE` / `TOURNAMENT_SCORE`: manage permitted event check-ins & submit 5-judge tournament scores (only when explicitly assigned to judge slot `1..5` AND granted `TOURNAMENT_SCORE`)
     - `ANNOUNCEMENT_PUBLISH` / `DOJO_SETTINGS_VIEW`: publish permitted announcements & read-only settings view
   - Immediate revocation enforcement: revoking a permission in the Master Portal immediately causes subsequent Senior API calls for that capability to return `403 Forbidden`, and `GET /auth/me` / `/senior/dashboard` reflects updated permissions.
   - Audit-log every Senior operational action (`AuditLog` with `actorRole = 'SENIOR'`).
2. **Android Senior Portal (`app/src/main/java/com/koms/app/feature/seniorportal/`)**:
   - Replace `ProtectedPortalGate(requiredRole = PortalRole.SENIOR)` in `KomsNavHost.kt` with `ProtectedSeniorContent`.
   - Build `SeniorDashboardScreen` dynamically rendering **only** the quick-action modules matching the backend-confirmed `permissions` list (plus a clear "0 permissions granted — contact your Dojo Master" empty state when unassigned/ungranted).
   - Reuse existing attendance/QR CameraX scanner, student lookup, manual INR payment, grading, and 5-judge tournament scoring UI components cleanly without duplicating repository logic or elevating privileges to Master/Grand Master.
   - Handle mid-session `403 Forbidden` revocation gracefully by refreshing session permissions and removing revoked modules immediately.
3. **Senior Portal Verification**:
   - Backend unit + e2e tests covering zero default permissions, single-permission grant/revoke, cross-dojo isolation, and judge slot + `TOURNAMENT_SCORE` double-gate.
   - Android unit + Compose UI tests + `.\gradlew.bat assembleDevelopmentDebug assembleProductionDebug testDevelopmentDebugUnitTest testProductionDebugUnitTest connectedDebugAndroidTest` + physical device verification.

---

## 3. Exact Next Implementation Prompt

```text
# KOMS — Pre-Phase-5 Verification & Phase 5 Implementation: Complete Senior Instructor Portal

Continue work on the existing KOMS repository (`app/` and `backend/api/`), preserving Phases 1–4 without breaking existing routes, Room schemas (add clean Room migration if adding Senior cache), or database triggers/RLS.

## Part 1 — Mandatory Pre-Phase-5 Verification (Read-Only + Clean Ops)
1. Audit `docs/PROJECT_STATUS.md`, `docs/PORTALS.md`, `docs/ROLE_PERMISSION_MATRIX.md`, `backend/api/src/auth/auth.service.ts`, `backend/api/src/master/`, and `app/src/main/java/com/koms/app/ui/navigation/KomsNavHost.kt`.
2. Verify staging/production database schema, RLS policies, roles, and 13 permissions (asking user only if credentials/plugin login is needed; never commit secrets). Do not drop or reset any database.
3. Confirm whether initial Organisation, Dojo, and Master/Senior test records exist before running live device verification.

## Part 2 — Phase 5: Senior Instructor Portal (Zero Automatic Privileges)
Implement the complete Senior Portal across NestJS (`backend/api/src/senior/`) and Android (`app/src/main/java/com/koms/app/feature/seniorportal/`):
1. Enforce strict backend authorization: `@Portals(PortalRole.SENIOR)` + active `user_role_assignments` for `(userId, dojoId)` + per-endpoint verification against active `senior_permission_grants` (`APPLICATION_VIEW`, `STUDENT_APPROVE`, `STUDENT_VIEW`, `ATTENDANCE_VIEW`, `ATTENDANCE_MARK`, `FEE_VIEW`, `FEE_RECORD`, `GRADING_VIEW`, `GRADING_RECORD`, `EVENT_MANAGE`, `TOURNAMENT_SCORE`, `ANNOUNCEMENT_PUBLISH`, `DOJO_SETTINGS_VIEW`).
2. Never allow a Senior to escalate privileges, manage other Seniors, modify Master/Grand Master data, or access unassigned dojos. Record every mutating Senior action in `audit_logs`.
3. Replace the `KomsRoute.SeniorPortal` placeholder in `KomsNavHost.kt` with `ProtectedSeniorContent` and nested Senior screens dynamically driven by backend-confirmed permissions, reusing existing KOMS Material 3 components and `CameraQrScannerView` (CameraX + ZXing QR check-in when `ATTENDANCE_MARK` is granted).
4. Handle instant permission revocation cleanly (refresh permissions on 403 Forbidden and remove revoked cards without app restart).
5. Write backend Jest unit + e2e tests and Android unit + Compose UI tests verifying: 0 default permissions, explicit grant enforcement, revoked permission 403 rejection, cross-dojo isolation, manual INR fee recording without payment gateways, and 5-judge scoring double-check (assigned judge slot + `TOURNAMENT_SCORE`).
6. Update `PHASE_5_IMPLEMENTATION.md`, run Gradle flavor builds + unit/UI tests + backend tests, install & verify on the connected Android device, and sync cleanly to GitHub per `AGENTS.md`.
```
