# STORAGE_CONFIGURATION.md — Object Storage Evaluation & Readiness

## 1. Completed

- Audited PostgreSQL schema table `media_objects` (storing bucket, object key, MIME type, byte size, owner/dojo references) and `backend/api/.env.example`.
- Documented S3/R2 server-side placeholder variables (`R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET_NAME`) in [backend/api/.env.example](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/.env.example), keeping all secrets exclusively server-side (never inside the Android APK).

## 2. Tested successfully

- Verified zero storage credentials or S3 secrets exist anywhere in `app/` or Git-tracked files.

## 3. Configured but not verified

- Placeholder R2 environment variable documentation in `backend/api/.env.example`.

## 4. Requires owner action

- **Billing / Payment-Method Gate (Cloudflare R2)**: Cloudflare R2 offers 10 GB/month storage + $0 egress on the free tier, **but Cloudflare requires a payment method (credit card / billing profile) on file before R2 can be provisioned**. Per KOMS zero-cost/no-card protection rules, R2 provisioning has been **stopped** pending explicit owner decision:
  - **Option A (Card-Free)**: Use **Supabase Free Storage** (`1 GB` private bucket included on Supabase Free with zero credit card required) via backend-signed URLs for student photos, dojo logos, registration attachments, certificates, event images, and tournament documents.
  - **Option B (Payment Card on File)**: Owner enables R2 in the Cloudflare dashboard (stays $0/month within 10 GB / 1M Class A / 10M Class B ops) and supplies server-side R2 API token credentials to Render.

## 5. Blocked

- Provisioning R2 or Supabase Storage private buckets until owner account sign-in and billing-mode decision (Option A vs Option B).

## 6. Not implemented

- Backend media upload / MIME+size validation / short-lived signed download endpoints (`/api/v1/media/upload-url`, `/api/v1/media/:id/download-url`) backed by `media_objects` (awaiting provider selection above).
