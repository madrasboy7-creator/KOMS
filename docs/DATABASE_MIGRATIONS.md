# KOMS — Database Migrations & Connection Architecture

## 1. Dual Connection Topology

| Env Variable | Target | Used By | Role |
| :----------- | :----- | :------ | :--- |
| `DATABASE_URL` | Pooled endpoint (Supabase Transaction Pooler / PgBouncer on port `6543`) | NestJS runtime (`PrismaService`) | `koms_runtime` (`NOBYPASSRLS`) |
| `DIRECT_URL` | Direct PostgreSQL endpoint (port `5432`) | Prisma CLI (`prisma migrate deploy`, `prisma migrate status`) | Migration/owner role |

- When using PgBouncer in **transaction pooling** mode with Prisma, `DATABASE_URL` should include `?pgbouncer=true&connection_limit=...` as appropriate for the deployment pool.

## 2. Version-Controlled Migrations (`backend/api/prisma/migrations/`)

1. **`20261216000000_koms_phase2_init`**:
   - Creates all PostgreSQL enums, 42 tables, primary keys, foreign keys, composite foreign keys, unique constraints, and indexes generated from `prisma/schema.prisma`.
2. **`20261216000100_koms_constraints_triggers_rls`**:
   - Creates `koms_security` schema, `koms_runtime` role, `koms_security.*` helper functions, business-invariant `CHECK` constraints, partial unique indexes for active applications, audit/scoring triggers, table grants, and RLS policies on all 42 tables.
3. **`20261216000200_koms_reference_catalog`**:
   - Inserts immutable system reference rows into `roles` and `permissions` (zero fake students, dojos, organisations, or admins).

## 3. Migration Commands (`backend/api/`)

```bash
# Validate schema syntax
npm run prisma:validate

# Regenerate Prisma Client
npm run prisma:generate

# Check pending migrations
npm run prisma:migrate:status

# Apply pending migrations forward-only (staging / production)
npm run prisma:migrate:deploy
```

## 4. Safety Rules

- **Never** run `prisma migrate reset` or `prisma db push --force-reset` against any database containing real records.
- Always inspect generated SQL (`prisma migrate diff`) before committing new migrations.
- Keep Supabase-specific extensions, RLS policies, and triggers inside version-controlled SQL migrations (`backend/api/prisma/migrations/` and `infrastructure/supabase/migrations/`).
