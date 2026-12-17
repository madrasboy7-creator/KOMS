# FREE_SERVICES_CONFIGURATION.md — Zero-Cost Provider Architecture & Quotas

## 1. Completed

Evaluated each free-tier service against the KOMS NestJS + Prisma + PostgreSQL 15 + Supabase Auth + Jetpack Compose stack under strict **zero-cost, no unplanned charges** constraints.

| Service Role | Selected / Evaluated Provider | Compatibility | Free Tier Quotas | Payment Card / Billing Gate | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL Database & Auth** | **Supabase Free** | Native match (`schema.prisma`, `0000_foundation_rls_helpers.sql`, `AuthService` GoTrue/JWKS) | 500 MB PostgreSQL, 50,000 MAU, 5 GB egress, 1 GB file storage, max 2 projects; pauses after 7 days inactivity | **No credit card required** | **Requires owner action** (plugin sign-in / project creation) |
| **Backend API Hosting** | **Render Free Web Service** (`render.yaml`) | Native match (Node 22 + NestJS 11 + `dist/main`) | $0 Hobby workspace, 750 hrs/mo, automatic HTTPS, 5 GB egress; sleeps after 15 min inactivity (~30–60s cold start) | **No credit card required** for Web Service (Note: Render Free Postgres expires in 30 days, so DB stays on Supabase) | **Configured but not verified** (`render.yaml` & `Dockerfile` ready) |
| **Object Storage** | **Cloudflare R2** *(Evaluated)* vs **Supabase Storage** *(Card-Free Fallback)* | S3-compatible (needs `@aws-sdk/client-s3`) or Supabase REST/Storage SDK | Cloudflare R2: 10 GB/mo free, 1M Class A / 10M Class B ops, $0 egress. Supabase Storage: 1 GB included on Free plan | **GATE**: Cloudflare R2 **requires a valid payment method on file** (usage-based overage model) | **Blocked / Requires owner decision** |
| **Mobile Crash/Push/Distribution** | **Firebase Spark Plan** | Native Android (`com.koms.app`) | FCM unlimited messages ($0), Crashlytics unlimited reports ($0), App Distribution up to 500 testers & 1,000 releases ($0) | **No credit card required** (Spark plan) | **Not implemented / Requires owner action** (`google-services.json`) |
| **Transactional Email** | **Resend Free** | REST API / SDK from NestJS backend | 3,000 emails/month, 100 emails/day | **No credit card required** (sending without a purchased domain is restricted to account-verified addresses via `onboarding@resend.dev`) | **Not implemented / Requires owner action** (`RESEND_API_KEY`) |
| **CI/CD & Source Control** | **GitHub Free** | Already active (`madrasboy7-creator/KOMS`) | 2,000 CI minutes/month (public/private standard quota), workflow automation | **No credit card required** | **Completed & Configured** |

## 2. Tested successfully

- Verified CI workflow compatibility (`.github/workflows/backend-test.yml`, `android-build.yml`, `android-test.yml`) and local Render build commands (`npm ci && npm run prisma:generate && npm run build`).

## 3. Configured but not verified

- [render.yaml](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/render.yaml), [Dockerfile](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/Dockerfile), and [backend/api/.env.example](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/.env.example).

## 4. Requires owner action

- **Cost/Billing Decision**: Confirm whether to skip Cloudflare R2 for Release 1.0 (or add a billing card on Cloudflare) vs using card-free Supabase Storage (1 GB included) or deferring document binary uploads.
- Connect Supabase account via plugin card, create Firebase Spark project, create Render account linked to GitHub `madrasboy7-creator/KOMS`, and optionally create a Resend account.

## 5. Blocked

- Cloudflare R2 provisioning is intentionally stopped per cost-protection rules because Cloudflare requires a payment method before R2 activation.

## 6. Not implemented

- Resend email adapter, R2/S3 upload module, and Firebase Admin SDK integration (awaiting account setup & storage choice).
