# KOMS — Database Architecture (Phase 2)

## 1. Technology & Standards

- **Database Engine**: PostgreSQL 15+ (Supabase PostgreSQL)
- **ORM**: Prisma (`6.19.3`) — `backend/api/prisma/schema.prisma`
- **Primary Keys**: `UUID` (`gen_random_uuid()` except `profiles.id`, which matches Supabase Auth `auth.users.id`)
- **Timestamps**: `TIMESTAMPTZ` (`@db.Timestamptz(6)`)
- **Currency**: `INR` (`NUMERIC(12,2)` with database `CHECK` constraints) — zero payment gateway, UPI, bank, card, payment method, or transaction ID fields.
- **Scores**: Exact decimal `NUMERIC(4,2)` (`1.00`–`10.00`) and `NUMERIC(6,2)` for final scores (`3.00`–`30.00`).

## 2. Complete Table Catalog (42 Tables across 12 Modules)

| Module | Tables |
| :----- | :----- |
| **Organisation** | `organisations`, `dojos`, `dojo_settings` |
| **Identity** | `profiles`, `roles`, `permissions`, `role_permissions`, `user_role_assignments`, `senior_permission_grants` |
| **Registration** | `student_applications`, `memberships`, `membership_history` |
| **Karate** | `karate_styles`, `belt_ranks`, `grading_policies`, `grading_records` |
| **Attendance** | `attendance_sessions`, `attendance_records`, `attendance_record_history` |
| **Fees** | `fee_types`, `fee_assessments`, `fee_record_history` |
| **Events** | `events`, `event_registrations` |
| **Tournaments** | `tournaments`, `tournament_categories`, `tournament_participants`, `judge_assignments`, `judge_scores`, `tournament_results` |
| **Achievements** | `achievements`, `student_achievements`, `certificates` |
| **Communication** | `announcements`, `announcement_targets`, `notifications`, `notification_deliveries`, `notification_outbox`, `device_tokens` |
| **Storage** | `media_objects` |
| **Administration** | `audit_logs`, `app_settings` |

## 3. Multi-Dojo Composite Ownership & Business Invariants

- **Organisation & Dojo Composite Keys**: `dojos` defines `UNIQUE (organisation_id, id)`. All dojo-owned tables reference `(organisation_id, dojo_id)` via composite foreign keys, preventing any record in one organisation from referencing another organisation's dojo.
- **Same-Dojo Operational Coupling**:
  - `memberships` exposes `UNIQUE (organisation_id, dojo_id, id)`.
  - `attendance_sessions` exposes `UNIQUE (organisation_id, dojo_id, id)`.
  - `attendance_records` enforces composite FKs to both `attendance_sessions(organisation_id, dojo_id, id)` and `memberships(organisation_id, dojo_id, id)`, plus `UNIQUE (session_id, membership_id)`.
  - `fee_assessments` enforces composite FKs to `memberships(organisation_id, dojo_id, id)` and `fee_types(organisation_id, dojo_id, id)`.
- **Student Registration Gate**:
  - Partial unique indexes prevent duplicate `PENDING` or `NEEDS_CORRECTION` applications per dojo by email (`LOWER(applicant_email)`) or `applicant_user_id`.
  - Database triggers prevent creating a `memberships` row linked to an unapproved application and prevent assigning `STUDENT` role without an `ACTIVE` membership.
- **Manual INR Fee Consistency**:
  - `fee_assessments` enforces `currency_code = 'INR'`, non-negative amounts, `amount_received_inr <= amount_due_inr`, and strict status consistency across `PAID`, `PENDING`, `PARTIAL`, and `WAIVED`.
  - Insert/update triggers append immutable audit entries to `fee_record_history`.
- **5-Judge Tournament Scoring**:
  - `judge_assignments` allows slots `1..5` (`UNIQUE (category_id, judge_slot)` and `UNIQUE (category_id, judge_user_id)`).
  - `judge_scores` enforces `1.00 <= raw_score <= 10.00` and `UNIQUE (participant_id, judge_assignment_id)`.
  - A PostgreSQL trigger recalculates `tournament_results` automatically when 5 scores exist: drops one lowest and one highest score, stores original scores and dropped bounds, and sums the middle 3 scores with exact `NUMERIC(6,2)`.

## 4. Indexing Strategy

Foreign-key and high-frequency filter columns are indexed across modules:
- `organisation_id`, `dojo_id`, `(organisation_id, dojo_id)`
- `user_id`, `membership_id`
- `attendance_sessions(session_date)`
- `student_applications(status)` and partial unique indexes on `(dojo_id, LOWER(applicant_email))` / `(dojo_id, applicant_user_id)`
- `fee_assessments(status)`
- `notifications(recipient_user_id)` and `notification_outbox(status, next_attempt_at)`
- `tournaments(tournament_date)`, `tournament_participants(category_id, membership_id)`, `judge_assignments(category_id, judge_user_id)`, `judge_scores(participant_id, judge_assignment_id)`
