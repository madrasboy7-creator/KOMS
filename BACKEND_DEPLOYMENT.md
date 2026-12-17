# BACKEND_DEPLOYMENT.md — NestJS Cloud Hosting Configuration (Render Free)

## 1. Completed

- Prepared [backend/api/src/main.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/main.ts):
  - Binds `0.0.0.0:${PORT}` (default `3000`) for Render/Docker networking.
  - Calls `app.enableShutdownHooks()` for graceful Prisma `$disconnect()` during restarts/redeploys.
  - Supports configurable `CORS_ORIGIN` and disables Swagger when `NODE_ENV=production` unless `SWAGGER_ENABLED=true`.
- Added zero-dependency sliding-window [RateLimitGuard](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/common/guards/rate-limit.guard.ts) bound via `APP_GUARD` in [app.module.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/app.module.ts) (30 req/min/IP on `/auth/login`, `/auth/forgot-password`, `/public/applications`; configurable `RATE_LIMIT_MAX_PER_MINUTE`, bypassing `/api/v1/health/*`).
- Created Render Free Web Service Blueprint [render.yaml](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/render.yaml):
  - `plan: free`, `runtime: node`, `rootDir: backend/api`
  - Build: `npm ci && npm run prisma:generate && npm run build`
  - Start: `npm run prisma:migrate:deploy && npm run start:prod`
  - Health probe: `/api/v1/health/live` (plus `/api/v1/health/ready` verifying `SELECT 1` DB readiness without leaking secrets)
  - All secret env vars marked `sync: false` (`DATABASE_URL`, `DIRECT_URL`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_JWT_SECRET`, `QR_SIGNING_SECRET`).
- Created multi-stage non-root [Dockerfile](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/Dockerfile) + updated [backend/api/.env.example](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/.env.example) + updated [.github/workflows/backend-test.yml](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/.github/workflows/backend-test.yml).

### Free-Tier Spin-Down Behaviour (Honest Disclosure)
- Render Free Web Services sleep after **15 minutes of inactivity** and incur a **~30–60 second cold start** on the first request after sleep. No artificial periodic keep-alive pinger is configured. Android OkHttp client timeouts in [NetworkModule.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/core/network/NetworkModule.kt) were increased to **60s** (`connectTimeout`, `readTimeout`, `writeTimeout`) so cold-start wakeups succeed normally.

## 2. Tested successfully

- `npm --prefix backend/api run build` succeeded cleanly.
- `npm --prefix backend/api test` -> **7/7 suites, 34/34 tests passed**.
- `npm --prefix backend/api run test:e2e -- test/health.e2e-spec.ts test/phase2-api.e2e-spec.ts test/phase3-student.e2e-spec.ts test/phase4-master.e2e-spec.ts` -> **4/4 suites, 15/15 tests passed** (verifying `/api/v1/health/live`, `/api/v1/health/ready` 200 & 503 degradation, and all portal routes).

## 3. Configured but not verified

- Live Render HTTPS service startup, container health probe checks after cold start, and live PostgreSQL readiness on Render have not been executed against a remote host yet.

## 4. Requires owner action

- Connect `madrasboy7-creator/KOMS` in the Render Dashboard (`Blueprint` or Web Service using `render.yaml`), configure the secret env vars (after Supabase project setup), deploy staging/production, and share the assigned `https://*.onrender.com` service URLs.

## 5. Blocked

- Remote backend URL provisioning and post-restart live health verification depend on Supabase DB + Render dashboard deployment.

## 6. Not implemented

- Automatic Render deploy webhook in GitHub Actions (not needed while Render `autoDeploy: true` on `main` or deployment branch is used).
