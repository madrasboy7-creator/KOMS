# CLOUD_DATABASE_MIGRATION.md — Supabase PostgreSQL Migration Plan & Status

## 1. Completed

Audited the full PostgreSQL 15+ schema and migration chain:
1. **Foundation Schema & Extensions**: [0000_foundation_rls_helpers.sql](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/infrastructure/supabase/migrations/0000_foundation_rls_helpers.sql) creates schema `koms_security` and extension `pgcrypto`.
2. **Prisma Migration 1 (`20261216000000_koms_phase2_init`)**: Creates all 42 tables, enums, UUID PKs, composite FKs (`organisation_id`, `dojo_id`), and indexes.
3. **Prisma Migration 2 (`20261216000100_koms_constraints_triggers_rls`)**: Installs CHECK constraints (`fee_assessments_status_consistency_chk`, 5-judge score bounds), business invariant triggers (`trg_validate_membership_application`, `trg_validate_user_role_assignment`, `trg_validate_senior_permission_grant`, `trg_fee_record_history`, `trg_attendance_record_history`, `recalculate_tournament_participant_result`), security definer helpers in `koms_security`, and RLS policies.
4. **Prisma Migration 3 (`20261216000200_koms_reference_catalog`)**: Seeds baseline `roles` (`GRAND_MASTER`, `MASTER`, `SENIOR`, `STUDENT`) and the 13 `permissions` catalog rows.

No destructive migrations exist or were added. Android never connects directly to PostgreSQL; only the NestJS backend uses `DATABASE_URL` (pooled PgBouncer port `6543` with `?pgbouncer=true`) and `DIRECT_URL` (direct PostgreSQL port `5432` with `?sslmode=require` for migrations only).

## 2. Tested successfully

- `npm --prefix backend/api run prisma:validate` passed cleanly against `backend/api/prisma/schema.prisma`.
- Prisma client generation verified across CI (`backend-test.yml`, `backend-build.yml`) and local build.
- **Production Migration Deployed via Render Startup**: `npm run prisma:migrate:deploy` ran against Supabase (`kunyrivlavezsqacdpjj`) during Render boot, and `GET https://koms.onrender.com/api/v1/health/ready` confirmed `connected: true` (`SELECT 1` + Public queries against `organisations`, `dojos`, `events`, `tournaments` all succeeded with HTTP 200).

## 3. Configured but not verified

- Runtime execution order on fresh staging/production Supabase PostgreSQL:
  1. Apply `infrastructure/supabase/migrations/0000_foundation_rls_helpers.sql` once in Supabase SQL Editor or via `psql "$DIRECT_URL"`.
  2. Run `npm --prefix backend/api run prisma:migrate:deploy`.
  3. Verify `SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public';` (`>= 42` + `_prisma_migrations`) and run `test/phase2-database.e2e-spec.ts` against staging (`TEST_DIRECT_URL`, `TEST_POOLED_URL`).

## 4. Requires owner action

- Sign in to Supabase (`supabase` plugin) or create free Supabase **staging** and **production** projects and supply `DATABASE_URL` / `DIRECT_URL` securely to Render / CI secrets (never commit `.env`).

## 5. Blocked

- Staging and production database migration deployment (`prisma migrate deploy`) and `phase2-database.e2e-spec.ts` live execution are blocked awaiting an authenticated Supabase project.

## 6. Not implemented

- Least-privilege `koms_runtime` DB role creation in live Supabase (scripted step to apply right after staging DB provisioning).
