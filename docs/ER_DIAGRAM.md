# KOMS — Entity Relationship Diagrams

## 1. Organisation, Identity & Registration ER Diagram

```mermaid
erDiagram
    organisations ||--o{ dojos : owns
    dojos ||--|| dojo_settings : configures
    profiles ||--o{ user_role_assignments : holds
    roles ||--o{ user_role_assignments : defines
    roles ||--o{ role_permissions : maps
    permissions ||--o{ role_permissions : grants
    organisations ||--o{ user_role_assignments : scopes
    dojos ||--o{ user_role_assignments : scopes
    dojos ||--o{ senior_permission_grants : scopes
    profiles ||--o{ senior_permission_grants : receives
    permissions ||--o{ senior_permission_grants : authorizes
    dojos ||--o{ student_applications : receives
    profiles ||--o{ student_applications : submits
    student_applications ||--o| memberships : activates
    dojos ||--o{ memberships : enrolls
    profiles ||--o{ memberships : holds
    memberships ||--o{ membership_history : logs
```

## 2. Karate, Attendance & Fees ER Diagram

```mermaid
erDiagram
    organisations ||--o{ karate_styles : defines
    karate_styles ||--o{ belt_ranks : orders
    karate_styles ||--o{ grading_policies : governs
    belt_ranks ||--o{ grading_policies : targets
    memberships ||--o{ grading_records : earns
    dojos ||--o{ attendance_sessions : hosts
    attendance_sessions ||--o{ attendance_records : contains
    memberships ||--o{ attendance_records : attends
    attendance_records ||--o{ attendance_record_history : audits
    dojos ||--o{ fee_types : defines
    fee_types ||--o{ fee_assessments : billed_as
    memberships ||--o{ fee_assessments : owes
    fee_assessments ||--o{ fee_record_history : logs
```

## 3. Events, Tournaments, Achievements, Communication & Admin ER Diagram

```mermaid
erDiagram
    organisations ||--o{ events : schedules
    events ||--o{ event_registrations : registers
    memberships ||--o{ event_registrations : joins
    organisations ||--o{ tournaments : hosts
    tournaments ||--o{ tournament_categories : divides
    tournament_categories ||--o{ tournament_participants : enters
    memberships ||--o{ tournament_participants : competes
    tournament_categories ||--o{ judge_assignments : assigns
    tournament_participants ||--o{ judge_scores : receives
    judge_assignments ||--o{ judge_scores : submits
    tournament_participants ||--o| tournament_results : computes
    memberships ||--o{ student_achievements : earns
    achievements ||--o{ student_achievements : awards
    memberships ||--o{ certificates : receives
    announcements ||--o{ announcement_targets : targets
    profiles ||--o{ notifications : receives
    notifications ||--o{ notification_deliveries : tracks
    notifications ||--o{ notification_outbox : queues
    profiles ||--o{ device_tokens : registers
    organisations ||--o{ media_objects : stores
    organisations ||--o{ audit_logs : records
    organisations ||--o{ app_settings : configures
```
