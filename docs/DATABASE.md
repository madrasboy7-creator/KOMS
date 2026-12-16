# KOMS — Database Architecture (PostgreSQL, Prisma & Supabase RLS)

## 1. Data Platform Strategy

- **Primary Database**: PostgreSQL hosted on **Supabase**.
- **ORM & Migrations**: **Prisma ORM** managed inside `backend/api/prisma/`, paired with SQL RLS/policy migrations in `infrastructure/supabase/migrations/`.
- **Local Mobile Cache**: **Room** (`androidx.room`) on Android for structured offline-capable projections and **DataStore** for lightweight session/UI preferences.

## 2. Multi-Tenant & Isolation Principles

1. **Organisation Isolation (`organization_id`)**: Every core entity carries an `organization_id` foreign key or derives it deterministically from its parent dojo/organisation.
2. **Dojo Isolation (`dojo_id`)**: All dojo-scoped tables (`students`, `registration_applications`, `senior_permissions`, `attendance_records`, `fee_records`, `events`) carry `dojo_id` and are indexed on `(organization_id, dojo_id)`.
3. **PostgreSQL Row-Level Security (RLS)**:
   - RLS is enabled on all application tables in Supabase PostgreSQL as a defense-in-depth enforcement layer beneath the NestJS API.
   - Direct client access via Supabase anon/authenticated keys is restricted by default; sensitive multi-step workflows (such as Master approval converting an application into an active Student) run through validated NestJS endpoints.
4. **No Unrestricted Grand Master Student PII Access**:
   - Database views and API queries for the Grand Master role expose aggregate metrics, dojo/master administration tables, policies, and audit logs without unrestricted row-level student PII dumps.

## 3. Core Logical Entity Groups (Planned Schema)

| Domain Group | Primary Tables (Planned) | Key Isolation Columns |
| :----------- | :----------------------- | :-------------------- |
| **Tenancy & Governance** | `organizations`, `dojos`, `global_policies`, `audit_logs` | `organization_id`, `dojo_id` |
| **Identity & RBAC** | `users`, `role_assignments`, `senior_permissions` | `user_id`, `organization_id`, `dojo_id`, `role` |
| **Onboarding** | `registration_applications` | `organization_id`, `dojo_id`, `status`, `reviewed_by_master_id` |
| **Members** | `students`, `certificates`, `achievements` | `organization_id`, `dojo_id`, `student_id` |
| **Dojo Operations** | `attendance_records`, `fee_records`, `events`, `announcements` | `organization_id`, `dojo_id` |

## 4. Planned Registration Approval Lifecycle

1. Unauthenticated visitor submits a `registration_applications` row via `PUBLIC PORTAL` targeting a valid, active `dojo_id` (status = `PENDING_MASTER_APPROVAL`).
2. Only the assigned `MASTER` of that `dojo_id` can transition the application to `APPROVED` or `REJECTED`.
3. Upon `APPROVED`, the backend creates/activates the `students` membership record, links `role_assignments(role = STUDENT)`, and writes an `audit_logs` entry atomically within a database transaction.

## 5. Android Room Cache Strategy

- Room stores read-optimized local caches scoped to the currently authenticated `user_id` and `role`.
- On sign-out or portal/account switch, local Room tables and sensitive DataStore entries are cleared to prevent cross-account data leakage on shared devices.
