# KOMS — Role & Permission Matrix

## 1. Portal Authority Order

```text
Grand Master (Org) ──▶ Master (Dojo) ──▶ Senior (Delegated Dojo) ──▶ Student (Self)
Public Portal: Unauthenticated outside administrative hierarchy
```

## 2. System Permission Codes (Explicitly Grantable to Seniors by Dojo Master)

| Code | Scope | Purpose |
| :--- | :---- | :------ |
| `APPLICATION_VIEW` | Dojo | View dojo student registration applications |
| `STUDENT_APPROVE` | Dojo | Approve, reject, or request corrections on student applications |
| `STUDENT_VIEW` | Dojo | View permitted dojo student memberships and profiles |
| `ATTENDANCE_VIEW` | Dojo | View dojo attendance sessions, records, and history |
| `ATTENDANCE_MARK` | Dojo | Create sessions and mark/update dojo attendance |
| `FEE_VIEW` | Dojo | View dojo fee types, assessments, and fee history |
| `FEE_RECORD` | Dojo | Create INR fee assessments and record manual payments/updates |
| `GRADING_VIEW` | Dojo | View dojo grading records |
| `GRADING_RECORD` | Dojo | Record belt grading outcomes |
| `EVENT_MANAGE` | Dojo | Manage dojo events and event registrations |
| `TOURNAMENT_SCORE` | Tournament | Submit judge scores for assigned tournament category |
| `ANNOUNCEMENT_PUBLISH` | Dojo | Publish dojo-scoped announcements |
| `DOJO_SETTINGS_VIEW` | Dojo | View dojo configuration settings |

## 3. Table-Level Portal Access Summary (Enforced by PostgreSQL RLS)

| Resource Group | Grand Master | Master (Assigned Dojo) | Senior (Explicit Grant Only) | Student (Active Self) | Public |
| :------------- | :----------- | :--------------------- | :--------------------------- | :-------------------- | :----- |
| `organisations`, `dojos` | Manage org & dojos | View/update own dojo | No admin write | View active | View active |
| `user_role_assignments` | Assign Masters & Org roles | Assign Seniors & Students in own dojo | View own | View own | Denied |
| `senior_permission_grants` | Denied | Full CRUD in own dojo | View own grants | Denied | Denied |
| `student_applications` | **Denied (no individual PII)** | Review/update own dojo | `APPLICATION_VIEW` read-only | View/correct own | Insert `PENDING` only |
| `memberships`, `membership_history` | **Denied** | Full dojo management | `STUDENT_VIEW` read-only | Read self | Denied |
| `attendance_sessions`, `attendance_records` | **Denied** | Full dojo CRUD | `ATTENDANCE_VIEW` / `ATTENDANCE_MARK` | Read own / dojo sessions | Denied |
| `fee_types`, `fee_assessments`, `fee_record_history` | **Denied** | Full dojo CRUD (INR) | `FEE_VIEW` / `FEE_RECORD` | Read own | Denied |
| `events` (`is_public`) | Org events CRUD | Dojo events CRUD | `EVENT_MANAGE` | Dojo + public events | `is_public = true` read |
| `tournaments`, `judge_scores`, `tournament_results` | Org oversight | Host dojo management | Assigned judge / `TOURNAMENT_SCORE` | Own entries/results | `is_public = true` read |
| `audit_logs`, `app_settings` | Org read & settings | Own dojo audit read | Denied | Denied | Denied |
