# KOMS — Deployment & Infrastructure Status

**Audit Date:** 2026-12-18  
**Remote GitHub Repo:** `https://github.com/madrasboy7-creator/KOMS.git`  
**Live Backend URL:** `https://koms.onrender.com`

---

## 1. GitHub Repository Audit

- **Remote (`origin`):** `https://github.com/madrasboy7-creator/KOMS.git`
- **Branch Sync:** `## main...origin/main` (local & remote aligned at `cffe65434fc71e3e7ead0b978345ecd57bd71ec3`)
- **Commit History (Recent):** All 10 commits from initial repo bootstrap (`55ec7fe`) through Phase 1 (`7ff893f`), Phase 2 DB (`12731f4`), Phase 2 Auth/Public (`ec0d3c2`), Phase 3 (`7b19b7e`), Phase 4 (`e05a7f0`), Release prep (`3e74b43`), ES256 JWKS fix (`4ad40fe`), and live Render URL wiring (`cffe654`) are present on `origin/main`.
- **Hooks & Secret Protection:** `.agents/hooks.json` enforces `guard-git-safety.ps1` (`PreToolUse`) and `verify-git-sync.ps1` (`Stop`). `.gitignore` excludes `local.properties`, `.env`, `.env.*`, `*.jks`, `*.keystore`, `keystore.properties`, `service-account*.json`. Zero tracked secret files detected.
- **GitHub Actions:** `android-build.yml`, `android-test.yml`, `backend-build.yml`, `backend-test.yml`.

---

## 2. Render Cloud Deployment Verification

- **Repo & Branch Configured:** `madrasboy7-creator/KOMS`, branch `main`, Root Directory `backend/api/`, Docker runtime ([Dockerfile](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/Dockerfile)), Free plan ($0/mo, Singapore).
- **Environment Variable Names Verified (No Values Exposed):** `NODE_ENV`, `SWAGGER_ENABLED`, `DATABASE_URL`, `DIRECT_URL`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_JWT_AUDIENCE`, `QR_SIGNING_SECRET`.
- **Live Public Endpoint Probes Observed (`2026-12-18`):**
  - `GET https://koms.onrender.com/api/v1/health/live` → **HTTP 200** (`{"status":"ok","service":"koms-api","version":"v1",...}`)
  - `GET https://koms.onrender.com/api/v1/health/ready` → **HTTP 200** (`{"status":"ready","checks":{"database":{"connected":true,"status":"up"}}}`)
  - `GET https://koms.onrender.com/api/v1/public/home` → **HTTP 200** (`{"organisations":[],"featuredDojos":[],"upcomingEvents":[],"upcomingTournaments":[],"announcements":[]}`)
  - `GET https://koms.onrender.com/api/v1/auth/me`, `/student/dashboard`, `/dojo/11111111-1111-4111-8111-111111111111/dashboard` (unauthenticated) → **HTTP 401**
- **Render Dashboard Limitations:** Container log streams and Render UI dashboard history are not readable from local terminal tools (`Unresolved` for Render API-only details beyond HTTP probes and user-verified deploy).

---

## 3. Supabase Database Verification

- **Connectivity Verified Indirectly Through Live API:** `GET /health/ready` executes `SELECT 1` through `PrismaService` (`DATABASE_URL` pooler port `6543?pgbouncer=true`) and returns **connected = true**. Live `/public/home` & `/public/dojos` queries succeed against PostgreSQL tables without missing-table errors.
- **Database State Assessment:** **Implemented schema, empty dataset.** Migrations ran cleanly (`prisma migrate deploy` in container startup), **but 0 domain rows (`organisations`, `dojos`, `profiles`, `memberships`) exist yet**, and it is **not yet tested with real production user/financial records**.
- **Unresolved Direct Introspection Items:** Because `supabase_mcp` plugin is not signed in (`Needs Sign-In`), direct catalog inspection of exact live PostgreSQL table count, FK/index list, RLS policy enforcement, and `koms-media` Storage bucket existence from the Supabase side remains **unverified via MCP** (verify in Supabase SQL Editor or sign in to the Supabase plugin).

---

## 4. Build & Test Verification Observed in This Audit

| Suite / Command | Result | Scope & Notes |
| :--- | :--- | :--- |
| `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon` | **FAILED (Ambiguous task)** | `testDebugUnitTest` fails after adding 3 flavors (`development`, `staging`, `production`) — must specify flavor task names (`testDevelopmentDebugUnitTest`, etc.). |
| `.\gradlew.bat assembleDebug testDevelopmentDebugUnitTest testProductionDebugUnitTest --no-daemon` | **PASSED (`BUILD SUCCESSFUL`)** | All 3 flavor debug APKs compiled; `development` & `production` unit suites passed **37/37 tests** (0 failures, 0 skipped) across 12 suites (`MockWebServer` & fakes). |
| `.\gradlew.bat connectedDebugAndroidTest` *(Phase 4 baseline on Motorola Edge 70 Fusion)* | **PASSED (9/9)** | Executed earlier at Phase 4 completion (`MasterPortalUiTest`: 4, `PublicPortalAndAuthUiTest`: 2, `StudentPortalUiTest`: 3). Not re-run after URL flavor refactor. |
| `.\gradlew.bat assembleProductionRelease bundleProductionRelease` *(Pre-URL update)* | **PASSED (Unsigned)** | R8 & `lintVitalProductionRelease` succeeded; release outputs remain **unsigned** pending local `keystore.properties`. |
| `npm --prefix backend/api run build` | **PASSED** | Clean NestJS TypeScript build. |
| `npm --prefix backend/api test` | **PASSED (7/7 suites, 35/35 tests)** | Mocked Prisma & Auth unit tests (including ECC P-256 `ES256` JWKS verification). |
| `npm --prefix backend/api run test:e2e -- test/health.e2e-spec.ts test/phase2-api.e2e-spec.ts test/phase3-student.e2e-spec.ts test/phase4-master.e2e-spec.ts` | **PASSED (4/4 suites, 15/15 tests)** | Mocked database/service e2e tests; `test/phase2-database.e2e-spec.ts` **skipped** (`TEST_DIRECT_URL` / `TEST_POOLED_URL` unset). |
