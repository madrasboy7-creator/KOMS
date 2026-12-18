# KOMS — Pending, Partial & Missing Features

---

## 1. Incomplete Portals (Not Started)

1. **Phase 5 — Senior Instructor Portal (`PortalRole.SENIOR`)**
   - Current state: `KomsNavHost.kt` routes `SeniorPortal` to `ProtectedPortalGate` (`AuthenticatedPortalPlaceholder`).
   - Missing:
     - Backend `/api/v1/senior/*` (or permission-scoped delegated endpoints) enforcing explicit `senior_permission_grants` from `PORTALS.md` & `ROLE_PERMISSION_MATRIX.md` (`APPLICATION_VIEW`, `STUDENT_APPROVE`, `STUDENT_VIEW`, `ATTENDANCE_VIEW`, `ATTENDANCE_MARK`, `FEE_VIEW`, `FEE_RECORD`, `GRADING_VIEW`, `GRADING_RECORD`, `EVENT_MANAGE`, `TOURNAMENT_SCORE`, `ANNOUNCEMENT_PUBLISH`, `DOJO_SETTINGS_VIEW`).
     - Immediate permission revocation checks on active sessions/UI.
     - Android Senior Dashboard & dynamically permission-gated screens (attendance marking / QR check-in, fee recording if granted, grading if granted, judge scoring if assigned & granted `TOURNAMENT_SCORE`, etc.).

2. **Phase 6 — Grand Master Portal (`PortalRole.GRAND_MASTER`)**
   - Current state: `KomsNavHost.kt` routes `GrandMasterPortal` to `ProtectedPortalGate` (`AuthenticatedPortalPlaceholder`).
   - Missing:
     - Organisation-wide dashboard, multi-dojo creation/activation, Master assignment & revocation endpoints/UI, cross-dojo analytics & reports, organisation karate style/grading policy administration, and organisation-wide audit log management.

---

## 2. Cloud, Media, Messaging & Release Gaps (`Partial` / `Not Started`)

1. **Database Seeding & Live Data Verification (`Partial`)**
   - Schema is deployed to Supabase via Render (`https://koms.onrender.com/api/v1/health/ready` returns HTTP 200), **but 0 Organisations, Dojos, Karate Styles, Belts, or Users exist yet** (`GET /public/home` returns empty lists `[]`).
   - `backend/api/test/phase2-database.e2e-spec.ts` has not yet been executed against live PostgreSQL (`TEST_DIRECT_URL` / `TEST_POOLED_URL` unset).

2. **Security Credential Rotation (`Urgent Partial / Action Required`)**
   - Earlier user-uploaded screenshots/messages exposed the Supabase DB password, `QR_SIGNING_SECRET`, and `sb_secret_...` key; those must be rotated in Supabase & Render without unmasked sharing.

3. **Object Storage & File Uploads (`Not Started` / `Blocked`)**
   - `media_objects` table exists in PostgreSQL, and `koms-media` private bucket was documented for Supabase Storage, **but no backend presigned upload/download API or Android upload picker exists** (Cloudflare R2 is paused pending Cloudflare billing-method decision).
   - Certificate PDF binary downloads (`fetchCertificateFile`) have no live object-storage backing yet.

4. **Firebase Push Notifications (FCM), Crashlytics & App Distribution (`Not Started` / `Blocked`)**
   - `device_tokens` & `notification_outbox` tables exist, **but zero Firebase project `google-services.json`, Android FCM/Crashlytics Gradle dependencies, device-token endpoint, or backend `firebase-admin` sender exist**.

5. **Transactional Email via Resend (`Not Started`)**
   - No Resend SDK integration or email templates exist in `backend/api/src/` (and custom domain DNS verification is out of free no-domain scope unless using `onboarding@resend.dev` for owner-verified testing).

6. **Release 1.0 Signing Keystore & Play Store AAB Distribution (`Partial`)**
   - R8 Release APK/AAB build succeeded (`app-production-release-unsigned.apk`, `app-production-release.aab`), **but local `keystore.properties` + `.jks` signing key do not exist yet**, so final release binaries are unsigned.

7. **Automated PostgreSQL Encrypted Backups (`Partial`)**
   - Manual scripts exist (`infrastructure/scripts/backup-postgres.ps1`, `.sh`), **but no baseline encrypted backup or staging restore drill has been executed**, and no CI cron backup secrets exist yet (Supabase Free includes no PITR/daily downloadable backups).
