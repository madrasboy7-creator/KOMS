# KOMS — Phase 5 Implementation: Senior Instructor Portal & Master Portal Enhancements

**Date:** 2026-12-18  
**Android Package:** `com.koms.app`  
**Backend:** NestJS 11 (`backend/api/src/senior/`, `backend/api/src/master/`)  

---

## 1. Security Principle: Zero Automatic Privileges

- An authenticated `SENIOR` user receives **no operational permissions by default**.
- Every `/api/v1/senior/*` request verifies:
  1. Valid JWT & `@Portals(PortalRole.SENIOR)` guard.
  2. Active `user_role_assignments` (`SENIOR`) scoped to `(organisationId, dojoId)`.
  3. Explicit, active, non-expired `senior_permission_grants` row matching the endpoint's required permission code (out of the 13 approved catalogue permissions).
- Missing or Master-revoked permissions return HTTP `403 Forbidden` immediately on the backend and trigger `permissionRevoked` handling on the Android Senior Portal so the user refreshes their dashboard permissions without stale UI access.
- A Senior can never view unassigned dojos, modify another Senior, approve/modify Masters or Grand Masters, escalate privileges, or alter Grand Master-controlled grading policies.

---

## 2. Backend Implementation (`backend/api/src/senior/`)

### Modules & Files
- [senior.permissions.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/senior/senior.permissions.ts) — Typed `SENIOR_PERMISSIONS` 13-permission catalogue constants.
- [senior.dto.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/senior/senior.dto.ts) — `SeniorDojoScopeQueryDto` + validated DTOs reused from `master.dto.ts`.
- [senior.service.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/senior/senior.service.ts) — `withSeniorContext(...)` enforcement, AuditLog (`actorRole = 'SENIOR'`), HMAC Student QR ID verification, paise-exact manual INR fee tracking, duplicate-rejection 5-judge scoring gated by BOTH `TOURNAMENT_SCORE` and explicit `JudgeAssignment` slot `1..5`, and read-only student/settings inspection.
- [senior.controller.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/senior/senior.controller.ts) — `@Portals(PortalRole.SENIOR)` REST controller at `/api/v1/senior/*`.
- [senior.module.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/senior/senior.module.ts) & [app.module.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/app.module.ts).

### Senior Endpoints & Permission Mapping (`/api/v1/senior/*`)
| Endpoint | Permission Required | Behaviour |
| :--- | :--- | :--- |
| `GET /senior/dashboard` | Active `SENIOR` assignment | Returns dojo summary, verified `grantedPermissions`, and permission-scoped statistics |
| `GET /senior/applications` | `APPLICATION_VIEW` | Lists dojo student registration applications |
| `POST /senior/applications/:id/approve`, `/request-correction`, `/reject` | `STUDENT_APPROVE` | Atomically approves/activates Student role, requests `NEEDS_CORRECTION`, or rejects with reason & notification |
| `GET /senior/students`, `GET /senior/students/:id` | `STUDENT_VIEW` | Strictly read-only student directory & attendance summary |
| `GET /senior/attendance/sessions`, `/:sessionId` | `ATTENDANCE_VIEW` | Lists sessions & student rosters |
| `POST /senior/attendance/sessions`, `/:sessionId/mark`, `/:sessionId/qr-checkin` | `ATTENDANCE_MARK` | Creates sessions, marks statuses, and verifies same-dojo HMAC QR ID check-ins |
| `GET /senior/fees/assessments` | `FEE_VIEW` | Manual INR ledger summary & student assessments (zero payment gateway) |
| `POST /senior/fees/assessments`, `/:id/payments` | `FEE_RECORD` | Creates INR assessments & records manual payments/waivers with paise arithmetic & `FeeRecordHistory` |
| `GET /senior/gradings` | `GRADING_VIEW` | Lists organisation belt catalog & dojo grading history |
| `POST /senior/gradings` | `GRADING_RECORD` | Records student belt exam results |
| `GET`, `POST /senior/events`, `PATCH /senior/events/:id`, `GET /:id/registrations` | `EVENT_MANAGE` | Lists, creates, updates dojo-scoped events & inspects participant registrations |
| `GET /senior/tournaments`, `/:id` | `TOURNAMENT_SCORE` | Lists dojo tournaments & 5-judge category panels |
| `POST /senior/tournaments/:id/scores` | `TOURNAMENT_SCORE` + explicit `JudgeAssignment` | Submits 1.0–10.0 score for the Senior's assigned judge slot; rejects duplicates (`409`); auto-computes middle-3 total when 5 slots complete |
| `GET /senior/announcements`, `POST /senior/announcements` | `ANNOUNCEMENT_PUBLISH` | Lists & publishes targeted dojo announcements (`STUDENT`, `SENIOR`, or All Dojo) |
| `GET /senior/settings` | `DOJO_SETTINGS_VIEW` | Strictly read-only dojo settings |

---

## 3. Master Portal Enhancements (`Phase 4 Polish`)

Implemented cleanly across [master.controller.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/master/master.controller.ts), [master.service.ts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/src/master/master.service.ts), [MasterPortalRepositoryImpl.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/data/repository/MasterPortalRepositoryImpl.kt), and `feature/masterportal/`:
- **`NEEDS_CORRECTION` Workflow**: `POST /api/v1/dojo/:dojoId/applications/:applicationId/request-correction` updates application status, notifies applicant, records audit log, and exposes filter & correction dialog in `MasterApplicationsScreen`.
- **Permitted Student Updates & Transfer Lifecycle**: `PATCH /api/v1/dojo/:dojoId/students/:membershipId` supports `TRANSFERRED` (recording `MembershipHistory`) plus permitted contact `phone` and `email` updates in `MasterStudentsScreen`.
- **Event Participants Viewer**: `GET /api/v1/dojo/:dojoId/events/:eventId/registrations` paired with "View Participants" modal in `MasterEventsScreen`.
- **Role-Targeted Announcements**: Optional `targetRole` (`STUDENT` / `SENIOR`) persisted via `AnnouncementTarget` in `MasterOperationsScreens`.

---

## 4. Android Implementation (`app/`)

- **Network & Models**: [SeniorApiDtos.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/core/network/SeniorApiDtos.kt), [KomsApiService.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/core/network/KomsApiService.kt), [SeniorModels.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/domain/model/SeniorModels.kt).
- **Repository & DI**: [SeniorPortalRepository.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/domain/repository/SeniorPortalRepository.kt), [SeniorPortalRepositoryImpl.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/data/repository/SeniorPortalRepositoryImpl.kt), bound in [RepositoryModule.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/data/repository/RepositoryModule.kt).
- **ViewModels & Compose UI**: [SeniorDashboardViewModel.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/feature/seniorportal/SeniorDashboardViewModel.kt), [SeniorDashboardScreen.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/feature/seniorportal/SeniorDashboardScreen.kt), [SeniorOperationsViewModel.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/feature/seniorportal/SeniorOperationsViewModel.kt), [SeniorScreens.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/feature/seniorportal/SeniorScreens.kt) (reusing `CameraQrScannerView` and `MasterComponents`).
- **Navigation**: `ProtectedSeniorContent` + nested typed routes in [KomsRoute.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/ui/navigation/KomsRoute.kt) and [KomsNavHost.kt](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/java/com/koms/app/ui/navigation/KomsNavHost.kt).
