# KOMS — Phase 5.1 Live Verification & QA Report

**Audit Date:** 2026-12-18  
**Commit Baseline:** `5babdb2` (`main`)  
**Deployed API:** `https://koms.onrender.com`  
**Android Package:** `com.koms.app`

---

## 1. Part 1 — Environment & Endpoint Audit (`COMPLETED`)

| Endpoint | HTTP Status | Observed Response |
| :--- | :--- | :--- |
| `GET /api/v1/health/live` | `200 OK` | `{"status":"ok","service":"koms-api","version":"v1"}` |
| `GET /api/v1/health/ready` | `200 OK` | `database.status = "up"`, PostgreSQL connectivity verified via Prisma |
| `GET /api/v1/public/home` | `200 OK` | All public lists empty (`[]`) — no seeded records yet |
| `GET /api/v1/public/dojos` | `200 OK` | `items: []`, `total: 0` |
| `GET /api/v1/auth/me` (unauthenticated) | `401` | Properly protected |

Catalog migrations (`20261216000000`–`20261216000200`) include all 4 official `RoleCode` values (`GRAND_MASTER`, `MASTER`, `SENIOR`, `STUDENT`) and all 13 `permissions` identifiers.

---

## 2. Part 2 — Secret & Credential Audit (`PARTIAL — OWNER ROTATION REQUIRED`)

- **Repository & Git History Scan**: `0` database passwords, private keys, or actual `sb_secret_...` credentials committed. See [SECRET_ROTATION.md](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/docs/SECRET_ROTATION.md).
- **Dashboard Rotation Pending Owner Action**:
  - Supabase PostgreSQL password (update `DATABASE_URL` & `DIRECT_URL` on Render)
  - Supabase `sb_secret_...` Secret key (issue new secret key, verify seed CLI, revoke old key)
  - Render `QR_SIGNING_SECRET` (click **Generate** in Render Environment)

---

## 3. Part 3–7 — Controlled QA Seed & Live E2E Verification (`BLOCKED — AWAITING OWNER ACTION`)

- Created idempotent manual CLI seed script [seed-qa.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/prisma/seed-qa.ts) (`npm --prefix backend/api run seed:qa`) and [QA_TEST_ACCOUNTS.md](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/docs/QA_TEST_ACCOUNTS.md) with zero hardcoded passwords or secrets.
- **Current Blocker**:
  1. **Supabase MCP plugin** is awaiting user sign-in (`supabase_mcp`).
  2. **Dashboard Credential Rotation** (`DATABASE_URL` password, `sb_secret_...`, `QR_SIGNING_SECRET`) must be completed by the project owner in Supabase & Render dashboards.
  3. **Owner Approval & QA Emails**: Confirm whether the isolated `koms-qa-india` QA organisation should be seeded into the live Supabase project (or a staging project) and provide the 6 controlled QA email addresses (`QA_GM_EMAIL`, `QA_MASTER_A_EMAIL`, `QA_MASTER_B_EMAIL`, `QA_SENIOR_A_EMAIL`, `QA_STUDENT_A_EMAIL`, `QA_STUDENT_B_EMAIL`).

Once unblocked, Parts 4–7 (Zero-Permission verification, Master A/B isolation, Senior grant/revoke `403`, QR check-in, manual INR fees, 5-judge scoring, PostgreSQL audit rows, and physical Motorola Edge 70 Fusion workflows) will be executed and appended here.
