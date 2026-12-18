# KOMS — Secret & Credential Audit and Rotation Log (Phase 5.1)

**Audit Date:** 2026-12-18  
**Policy:** Zero private keys, passwords, or tokens are ever stored or displayed in this document.

---

## 1. Repository & Git History Scan Results

Scanned tracked files and Git commit history (`main` through `5babdb2`):
- **Tracked repository files (`git ls-files`)**: **0 exposed credentials**. Only redacted prefix documentation references (`sb_secret_` warnings) appeared in audit docs.
- **Git commit history (`git log -S`)**: **0 database passwords, 0 PEM private keys, and 0 actual `sb_secret_` credentials**.
- **`SUPABASE_ANON_KEY` (`sb_publishable_...`)**: Intentionally public client/publishable key protected by Supabase Auth + PostgreSQL RLS; **no rotation required**.

---

## 2. Credentials Requiring Rotation (Exposed in Earlier Chat / Dashboard Screenshots)

| Credential Category | Where Exposed | Dependent Systems | Rotation Sequence | Status |
| :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL DB Password (`postgres.kunyrivlavezsqacdpjj`)** | Earlier user Supabase/Render setup screenshots in conversation | Render `DATABASE_URL`, `DIRECT_URL`, manual `psql`/migration CLI | 1. Generate new strong DB password in Supabase DB Settings.<br>2. Update `DATABASE_URL` (port `6543?pgbouncer=true`) & `DIRECT_URL` (port `5432`) in Render Environment.<br>3. Trigger Render redeploy & verify `GET /api/v1/health/ready` (`connected: true`). | **PENDING OWNER DASHBOARD ACTION** |
| **Supabase Secret Key (`sb_secret_...`)** | Earlier user chat prompt | Backend admin operations / manual QA seed CLI (`SUPABASE_SERVICE_ROLE_KEY`) | 1. Create a new Secret key in Supabase → **API Keys → Secret keys**.<br>2. Test admin/seed script with replacement key.<br>3. Revoke/delete the old exposed key in Supabase. | **PENDING OWNER DASHBOARD ACTION** |
| **QR HMAC Signing Secret (`QR_SIGNING_SECRET`)** | Earlier Render environment screenshot in conversation | NestJS `StudentService.generateQrId` & `MasterService`/`SeniorService` `qrCheckIn` | 1. Click **Generate** on `QR_SIGNING_SECRET` in Render Environment.<br>2. Save & redeploy.<br>3. Students automatically fetch newly signed short-lived QR tokens on next view. | **PENDING OWNER DASHBOARD ACTION** |
| **Resend API Key / Firebase Service Account** | Not configured in codebase/env yet | N/A | N/A until Phase 4+/Release 1.0 integrations are activated | `NOT CONFIGURED` |

---

## 3. Rotation Verification Checklist

- [ ] Supabase DB password rotated and Render `DATABASE_URL` / `DIRECT_URL` updated without breaking `/api/v1/health/ready`.
- [ ] Old `sb_secret_` key revoked after confirming replacement key works with `seed-qa.ts`.
- [ ] `QR_SIGNING_SECRET` regenerated in Render Environment.
