# BACKUP_AND_RECOVERY.md — Encrypted Database & Media Backup Strategy

## 1. Completed

- Created cross-platform encrypted backup scripts (storing all dump artifacts outside Git repositories):
  - Windows PowerShell: [backup-postgres.ps1](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/infrastructure/scripts/backup-postgres.ps1)
  - Linux / macOS Bash: [backup-postgres.sh](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/infrastructure/scripts/backup-postgres.sh)
- Verified `.gitignore` ignores `*.secret`, `*.key`, `*.pem`, `.env`, and dump files never live inside the repo.
- Documented that **Supabase Free does NOT include automatic point-in-time recovery (PITR) or daily automated downloadable backups**, making scheduled manual or CI encrypted `pg_dump` exports mandatory.

### Restore Procedure (Standard Operating Procedure)
1. Decrypt archive cleanly onto a secure local workstation:
   `openssl enc -d -aes-256-cbc -pbkdf2 -in koms-db-YYYYMMDD-HHMMSS.dump.enc -out koms-db-restore.dump`
2. Provision a clean staging Supabase/PostgreSQL target database (never restore over production blindly).
3. Restore via `pg_restore --clean --if-exists --no-owner --no-acl --dbname="$STAGING_DIRECT_URL" koms-db-restore.dump`.
4. Verify table row counts across `organisations`, `dojos`, `memberships`, `fee_assessments`, `attendance_records`, and `audit_logs`, then delete plaintext `koms-db-restore.dump`.

## 2. Tested successfully

- Verified script syntax and `.gitignore` secret protection rules locally.

## 3. Configured but not verified

- Automated GitHub Actions scheduled encrypted backup workflow (can be added once `STAGING_DIRECT_URL` / `DIRECT_URL` + encryption passphrase GitHub Secrets exist, uploading encrypted artifacts or private backup bucket copies).

## 4. Requires owner action

- Provide Supabase `DIRECT_URL` to execute the initial baseline encrypted backup and run a staging restore verification drill.
- Decide media storage provider (Supabase Storage vs R2) so object-level mirror/sync backup (`rclone` or S3 sync) matches the chosen bucket.

## 5. Blocked

- Executing a real `pg_dump` + restore drill against staging/production PostgreSQL is blocked until Supabase projects are created.

## 6. Not implemented

- Automated scheduled media-bucket replication (pending storage provider activation).
