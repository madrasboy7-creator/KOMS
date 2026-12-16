# KOMS — Database Security & Row-Level Security (RLS)

## 1. Role Separation & Least Privilege

| Role | Purpose | Privileges |
| :--- | :------ | :--------- |
| **Migration / Owner Role** (`postgres` / `koms_migrator`) | Executes `prisma migrate deploy` and DDL/RLS migrations via `DIRECT_URL` | Owns schema/tables; never used by NestJS runtime API queries |
| **Runtime Role** (`koms_runtime`) | Used by NestJS API via pooled `DATABASE_URL` | `NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS NOREPLICATION`; holds `SELECT, INSERT, UPDATE, DELETE` on `public` tables and `EXECUTE` on `koms_security.*` only; owns zero protected tables |

- **No Service-Role Bypass in API**: Normal NestJS API queries execute under `koms_runtime` so PostgreSQL RLS is always enforced.

## 2. Transaction-Local Identity Context (Connection-Pool Safe)

Because PgBouncer (transaction pooling) reuses backend PostgreSQL connections across requests, session-level `SET` variables would leak across requests. `PrismaService.withIdentityContext(...)` wraps each request's database work in `prisma.$transaction(...)` and executes:

```sql
SELECT
  set_config('koms.user_id', $1, true),
  set_config('koms.portal_role', $2, true),
  set_config('koms.organisation_id', $3, true),
  set_config('koms.dojo_id', $4, true);
```

Because `is_local = true`, PostgreSQL clears all four settings automatically at `COMMIT` or `ROLLBACK`.

## 3. Private `koms_security` Schema Functions

- Located in non-exposed schema `koms_security` (`REVOKE ALL FROM PUBLIC`, `GRANT EXECUTE ... TO koms_runtime`).
- Helper functions (`is_org_grand_master`, `is_dojo_master`, `has_senior_permission`, `has_active_dojo_member`, `is_active_member_self`, `is_assigned_judge`) run with `SECURITY DEFINER` and `SET search_path = ''`, always validating `koms_security.current_user_id()` and `koms_security.current_portal_role()` against `user_role_assignments` (and `senior_permission_grants` / `memberships`).
- RLS policies wrap helper calls in `(select ...)` so PostgreSQL caches the per-statement evaluation.

## 4. Critical Isolation Guarantees Enforced by RLS

1. **Organisation & Dojo Isolation**: Master and Senior policies match both `organisation_id` and `dojo_id`.
2. **No Unrestricted Grand Master Individual Student-Record Access**: `student_applications`, `memberships`, `membership_history`, `grading_records`, `attendance_records`, `attendance_record_history`, `fee_assessments`, `fee_record_history`, `student_achievements`, and `certificates` deliberately omit `is_org_grand_master` `SELECT` policies.
3. **No Automatic Senior Inheritance**: Senior policies check `koms_security.has_senior_permission(organisation_id, dojo_id, '<PERMISSION_CODE>')`, requiring an explicit, active, non-expired grant issued by the assigned Dojo Master.
4. **Public Portal Boundary**: Unauthenticated (`PUBLIC`) sessions can read only active `organisations`/`dojos` and `is_public = true` `events`, `tournaments`, and `announcements`, and can only `INSERT` `student_applications` with `status = 'PENDING'`.
5. **Immutable Audit & Score Integrity**: History tables (`membership_history`, `attendance_record_history`, `fee_record_history`) and computed `tournament_results` are written exclusively by database triggers (`SECURITY DEFINER`), preventing direct client tampering.
