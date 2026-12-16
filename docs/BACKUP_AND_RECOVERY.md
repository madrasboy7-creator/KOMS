# KOMS — Backup & Recovery Plan

## 1. Backup Layers

1. **Managed Supabase Point-in-Time Recovery (PITR) & Daily Snapshots**:
   - Enables recovery to any second within the retention window for accidental deletions or corrupted state.
2. **Pre-Migration Logical Backups (`pg_dump`)**:
   - Before running `npm run prisma:migrate:deploy` in staging or production, capture a logical schema + data backup using the direct connection (`DIRECT_URL`):
     ```bash
     pg_dump --format=custom --no-owner --no-privileges "$DIRECT_URL" -f koms_pre_migration_$(date -u +%Y%m%dT%H%M%SZ).dump
     ```
   - Never commit `.dump` or `.sql` data exports containing real member PII to Git.

## 2. Immutability & Audit Trails

- `membership_history`, `attendance_record_history`, `fee_record_history`, and `audit_logs` preserve chronological state transitions for membership, attendance, INR fee recording, and administrative actions.
- `tournament_results` retains `raw_scores_snapshot` alongside `dropped_lowest_score`, `dropped_highest_score`, `counted_scores`, and `final_score` so every competition calculation is auditable.

## 3. Recovery Verification Procedure

1. Restore backup into an isolated staging/recovery database (`pg_restore` using migration/owner role).
2. Run `npm run prisma:migrate:status` to verify schema alignment.
3. Verify `koms_runtime` role exists with `NOBYPASSRLS` and owns zero protected tables.
4. Run the Phase 2 integration/RLS verification suite against the recovery instance before routing API traffic.
5. Verify `GET /api/v1/health/ready` returns `200 OK`.
