# KOMS — Next Phase Decision & Implementation Plan

## 1. Evidence-Based Phase Decision

Based strictly on our codebase and infrastructure audit (not repeating completed Phases 1–5):
- **Phases 1, 2, 3, 4, and 5 are COMPLETED** in source code and unit/UI/mock-e2e tests (`Public`, `Student`, `Master`, `Senior`, `Auth`, 42-table Prisma schema, and Render/Supabase connection).
- **The next incomplete portal phase in the KOMS hierarchy is:**

> **Phase 6 — Complete Grand Master Portal (`PortalRole.GRAND_MASTER`)**  
> *(alongside immediate Cloud Security Rotation — rotating exposed DB password, `sb_secret_...`, and `QR_SIGNING_SECRET` — and seeding initial Organisation/Dojo/Master/Senior/Student test records in Supabase for live verification)*

---

## 2. Exact Implementation Steps (In Priority Order)

### Immediate Step A: Security Rotation, Supabase Seeding & Live Verification
1. **Rotate Exposed Credentials Immediately**:
   - Reset Supabase DB password → update `DATABASE_URL` and `DIRECT_URL` on Render.
   - Rotate `sb_secret_...` in Supabase **API Keys → Secret keys**.
   - Regenerate `QR_SIGNING_SECRET` in Render.
2. **Verify Supabase Internals & Seed Initial Organisation/Dojo/Master/Senior**:
   - Confirm in Supabase SQL Editor (`information_schema.tables`, `pg_policies`, `storage.buckets`) that all 42 tables, triggers, RLS policies, roles, 13 permissions, and `koms-media` exist.
   - Seed initial Organisation, Dojos, Karate Styles, Belt Ranks, Fee Types, and active Master/Senior/Student accounts.
3. **Run Live End-to-End Verification**:
   - Execute `backend/api/test/phase2-database.e2e-spec.ts` against a staging Supabase project (`TEST_DIRECT_URL`, `TEST_POOLED_URL`).
   - Test live authentication & portal workflows from `app-production-debug.apk` (`https://koms.onrender.com/api/v1/`).

### Phase 6 Step B: Complete Grand Master Portal (`PortalRole.GRAND_MASTER`)
1. **Backend Organisation Module (`backend/api/src/org/` or `grandmaster/`)**:
   - Guard all routes under `/api/v1/org/*` with `@Portals(PortalRole.GRAND_MASTER)`.
   - Enforce organisation-scoped authority (`user_role_assignments` `GRAND_MASTER`) without duplicating existing guards.
   - Implement cross-dojo dashboard analytics, dojo creation & activation/deactivation, Master assignment & revocation, organisation karate styles & belt grading policy governance, cross-dojo financial/attendance/grading reports, and organisation-wide audit logs.
2. **Android Grand Master Portal (`app/src/main/java/com/koms/app/feature/grandmasterportal/`)**:
   - Replace `ProtectedPortalGate(requiredRole = PortalRole.GRAND_MASTER)` in `KomsNavHost.kt` with `ProtectedGrandMasterContent`.
   - Build Dashboard, Dojo Provisioning & Management, Master Assignment & Governance, Grading Policy Management, Cross-Dojo Reports (INR manual financials + attendance), and Org Audit Logs screens.
3. **Verification**:
   - Backend unit + e2e tests covering `GRAND_MASTER`-only guards, cross-organisation isolation, Master assignment/revocation, and grading policy integrity.
   - Android unit + Compose UI tests + flavor-qualified Gradle builds/tests (`assembleDevelopmentDebug`, `assembleProductionDebug`, `testDevelopmentDebugUnitTest`, `testProductionDebugUnitTest`, `connectedDevelopmentDebugAndroidTest`).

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
