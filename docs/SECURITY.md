# KOMS — Security & Access Control Architecture

## 1. Security Model Overview

KOMS enforces **defense-in-depth** across three independent layers:
1. **Authentication Layer (Supabase Auth)**: Issues signed JWT access tokens and manages user credentials/sessions.
2. **Application Authorization Layer (NestJS Guards & Services)**: Verifies JWTs, resolves authoritative role assignments and scoped permissions, and enforces business-rule boundaries on every request.
3. **Database Layer (Supabase PostgreSQL RLS)**: Enforces row-level tenant (`organization_id`), branch (`dojo_id`), and role boundaries directly inside PostgreSQL.

## 2. Critical Authority & Isolation Rules

- **Strict Organisation & Dojo Data Isolation**:
  - Every Master, Senior, and Student request is constrained to its verified `organization_id` and `dojo_id`.
- **Backend-Enforced RBAC & Scoped Permissions**:
  - Role-based navigation on Android never grants access on its own. Every API endpoint enforces role and scope guards server-side.
- **No Automatic Inheritance of Master Permissions by Seniors**:
  - Holding the `SENIOR` role grants zero operational permissions by default.
  - Each capability (e.g., marking attendance, viewing permitted dojo rosters, manual INR fee records, event management, assigned 5-judge scoring) must exist as an explicit, active grant in `senior_permission_grants` issued by the assigned Dojo Master (`backend/api/src/senior/senior.permissions.ts`).
  - Immediate revocation is enforced server-side (`403 Forbidden`) on the next request and reflected on Android `SeniorDashboardScreen` resume/refresh without restarting the app.
- **No Unrestricted Individual Student-Record Access for Grand Master**:
  - Grand Master authority covers organisation administration, dojo management, Master assignments, global policies, aggregate reports, and audit oversight.
  - Endpoints serving Grand Master must not expose unrestricted row-level student PII dumps.
- **Master Approval Gate for Public Registration**:
  - Submissions from the unauthenticated `PUBLIC PORTAL` create pending registration applications only.
  - Student portal access and active membership are provisioned **only** after explicit approval by the assigned Dojo Master.

## 3. Input Validation & Error Hygiene

- NestJS global `ValidationPipe` strips unknown fields (`whitelist: true`) and rejects unexpected payloads (`forbidNonWhitelisted: true`).
- `GlobalHttpExceptionFilter` prevents stack-trace or database internal leaks in production error responses.
- Startup environment validation rejects missing or invalid security/database configuration before accepting traffic.

## 4. Secret & Credential Management

- **Repository Policy (`AGENTS.md` & `.gitignore`)**:
  - Never commit `.env`, `.env.*`, `local.properties`, `*.jks`, `*.keystore`, `keystore.properties`, `secrets.properties`, service-account JSONs, tokens, or passwords.
  - `PreToolUse` hook (`guard-git-safety.ps1`) blocks explicit staging of sensitive files and prohibits `git push --force`.
- **Runtime Secrets**: Provided exclusively via environment variables / secret managers in CI/CD and deployment environments.
