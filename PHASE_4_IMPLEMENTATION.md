# PHASE_4_IMPLEMENTATION.md — Master Portal (Dojo Management & Operations)

## 1. Summary of Completed Phase 4 Work

Phase 4 delivers the complete **Master Portal** across both the NestJS backend (`backend/api/`) and the Jetpack Compose + Material 3 Android client (`app/`), enforcing strict backend-authoritative dojo isolation, zero automatic Senior privilege inheritance, manual INR fee accounting with zero payment gateway, CameraX QR check-in against signed student QR IDs, 5-judge tournament scoring, read-only dojo audit trails, and Room v4 offline caching.

---

## 2. Features & Screens Implemented

### Backend Master Module (`backend/api/src/master/`)
- Guarded at `/api/v1/dojo/:dojoId/*` using `@Portals(PortalRole.MASTER)` and `withMasterDojoContext` (verifying active `role_assignments` for `MASTER` on `dojoId` inside PostgreSQL RLS context).
- **Dashboard (`GET /dojo/:dojoId/dashboard`)**: Dojo-scoped statistics (`totalStudents`, `activeStudents`, `pendingApplications`, `rejectedApplications`, `totalSeniors`, `todayAttendanceSessions`, `attendancePercentage`, `totalGradingRecords`, `upcomingEvents`, `pendingFeeAssessments`, `outstandingFeeBalanceInr`, `upcomingTournaments`) + recent dojo `audit_logs`.
- **Registration Applications (`GET /applications`, `GET /applications/:id`, `POST /applications/:id/approve`, `POST /applications/:id/reject`)**: Approval activates or creates student membership (`KOMS-<DOJO>-<SEQ>`), sets decision audit trail, and rejects duplicate approvals; rejection requires a reason.
- **Student Management (`GET /students`, `GET /students/:membershipId`, `PATCH /students/:membershipId`)**: Directory search/filter, full student profile view, and permitted membership status changes (`ACTIVE`, `SUSPENDED`, `INACTIVE`).
- **Senior Instructor & Fine-Grained Permission Management (`GET /seniors`, `POST /seniors`, `DELETE /seniors/:seniorUserId`, `GET /permissions/catalog`, `PUT /seniors/:seniorUserId/permissions`)**: Assigning a Senior starts with **zero automatic permissions**; grants/revocations replace explicit rows in `senior_permission_grants` from the 13-permission catalog in `permissions`, audited immediately.
- **Attendance & QR Check-in (`GET /attendance/sessions`, `POST /attendance/sessions`, `GET /attendance/sessions/:sessionId`, `POST /attendance/sessions/:sessionId/mark`, `POST /attendance/sessions/:sessionId/qr-checkin`)**: Session creation, roster marking (`PRESENT`, `ABSENT`, `LATE`, `EXCUSED`), and HMAC-SHA256 student Digital QR ID verification scoped strictly to active membership in `:dojoId`.
- **Belt & Grading (`GET /gradings`, `POST /gradings`)**: Belt distribution summary, organisation style belt rank catalog, official grading log, and audited belt advancement (`passed = true`).
- **Achievements & Certificates (`GET /achievements`, `POST /achievements`, `GET /certificates`, `POST /certificates`)**: Official dojo achievement awards and backend-numbered certificate issuance (`CERT-<YEAR>-<SEQ>`).
- **Manual INR Fee Ledger (`GET /fees/types`, `POST /fees/types`, `GET /fees/assessments`, `POST /fees/assessments`, `POST /fees/assessments/:assessmentId/payment`, `GET /fees/assessments/:assessmentId/history`)**: Exact paise integer math enforcing `fee_assessments_status_consistency_chk` (`PENDING`, `PARTIAL`, `PAID`, `OVERDUE`, `WAIVED`) with `fee_record_history` audit trail and **no payment gateway**.
- **Events & Five-Judge Tournaments (`GET /events`, `POST /events`, `PATCH /events/:eventId/visibility`, `GET /tournaments`, `POST /tournaments`, `GET /tournaments/:tournamentId`, `POST /tournaments/:tournamentId/categories`, `POST /tournaments/:tournamentId/categories/:categoryId/participants`, `POST /tournaments/:tournamentId/categories/:categoryId/judges`, `POST /tournaments/:tournamentId/categories/:categoryId/scores`)**: Draft/public events, Kata/Kumite/Kobudo categories, slots `1..5` judge assignment, per-judge `1.00..10.00` score validation restricted strictly to assigned judges (`isCurrentUser`), and 5-judge final score computation (drop 1 lowest + 1 highest, sum middle 3 into `3.00..30.00`).
- **Reports, Announcements, Permitted Settings & Audit Log (`GET /reports`, `GET /announcements`, `POST /announcements`, `GET /settings`, `PATCH /settings`, `GET /audit-logs`)**.

### Android Master Portal (`app/`)
- **`MasterDashboardScreen` & `MasterDashboardViewModel`**: Header with multi-dojo dropdown `DojoSelector` restricted strictly to backend-confirmed `MASTER` role assignments, 6 dojo KPI stat cards, 12 management quick actions, recent dojo activity, and Room cache freshness indicator.
- **`MasterApplicationsScreen` & `MasterApplicationDetailScreen`**: Status filters (`ALL`, `PENDING`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`), applicant/guardian detail inspection, Approve & Reject confirmation dialogs.
- **`MasterStudentsScreen` & `MasterStudentDetailScreen`**: Live search + status filter directory, student summary (attendance, grading history, manual INR fees, honours), and audited membership status change dialog.
- **`MasterSeniorsScreen` & `MasterSeniorPermissionsScreen`**: Senior directory, email-based dojo assignment (`ZERO` automatic privileges notice), grouped 13-permission toggles with save/revoke confirmation dialogs.
- **`MasterAttendanceScreen` & `MasterAttendanceSessionDetailScreen`**: Session creation dialog, roster status chips, live CameraX + ZXing `CameraQrScannerView` (`android.permission.CAMERA`) with manual QR token fallback.
- **`MasterGradingsScreen`**: Current belt breakdown, grading history, and official grading submission dialog.
- **`MasterAchievementsCertificatesScreen`**: Tabbed UI for awarding achievements, issuing backend-numbered certificates, and previewing certificates.
- **`MasterFeesScreen`**: Manual INR summary, assessment creation, partial/full/waive manual payment recording, and payment history audit dialog.
- **`MasterEventsScreen`, `MasterTournamentsScreen`, `MasterTournamentDetailScreen`**: Draft/public event toggle, tournament & Kata/Kumite/Kobudo category creation, participant registration, 5-slot judge assignment, and assigned-judge 5-judge scoring workflow.
- **`MasterReportsScreen`, `MasterAnnouncementsScreen`, `MasterSettingsAndAuditScreen`**: Date-filtered dojo reports, internal/public announcements, permitted dojo settings (`address`, `city`, `state`, `timezone`, `attendanceGraceMinutes`, `allowPublicRegistration`), and read-only audit log viewer.

---

## 3. Database Changes & Room Schema Continuity

- Bumped `KomsDatabase` from **`version = 3` -> `version = 4`** (`app/schemas/com.koms.app.data.local.KomsDatabase/4.json` exported).
- Added non-destructive `MIGRATION_3_4` creating `cached_master_snapshots` partitioned strictly by `(userId, dojoId)` so cached data never leaks across users or across dojos.
- Updated `AuthRepositoryImpl` to clear `MasterCacheDao` on logout, session expiry, and user account switches.

---

## 4. Files Created & Modified

### Created
- Backend:
  - `backend/api/src/master/master.dto.ts`
  - `backend/api/src/master/master.service.ts`
  - `backend/api/src/master/master.controller.ts`
  - `backend/api/src/master/master.module.ts`
  - `backend/api/src/master/master.service.spec.ts`
  - `backend/api/test/phase4-master.e2e-spec.ts`
- Android:
  - `app/src/main/java/com/koms/app/core/network/MasterApiDtos.kt`
  - `app/src/main/java/com/koms/app/domain/model/MasterModels.kt`
  - `app/src/main/java/com/koms/app/domain/repository/MasterPortalRepository.kt`
  - `app/src/main/java/com/koms/app/data/local/MasterCacheEntities.kt`
  - `app/src/main/java/com/koms/app/data/local/MasterCacheDao.kt`
  - `app/src/main/java/com/koms/app/data/repository/MasterPortalRepositoryImpl.kt`
  - `app/src/main/java/com/koms/app/ui/components/CameraQrScannerView.kt`
  - `app/src/main/java/com/koms/app/ui/components/MasterComponents.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterDashboardViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterDashboardScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterApplicationsViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterApplicationsScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterStudentsViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterStudentsScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterSeniorsViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterSeniorsScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterAttendanceViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterAttendanceScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterGradingsViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterGradingsScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterAchievementsCertificatesViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterAchievementsCertificatesScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterFeesViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterFeesScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterEventsTournamentsViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterEventsScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterTournamentsScreen.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterOperationsViewModel.kt`
  - `app/src/main/java/com/koms/app/feature/masterportal/MasterOperationsScreens.kt`
  - `app/schemas/com.koms.app.data.local.KomsDatabase/4.json`
  - `app/src/test/java/com/koms/app/MasterPortalRepositoryTest.kt`
  - `app/src/test/java/com/koms/app/MasterPortalViewModelsTest.kt`
  - `app/src/androidTest/java/com/koms/app/MasterPortalUiTest.kt`

### Modified
- `gradle/libs.versions.toml` & `app/build.gradle.kts` (CameraX `1.4.2`)
- `app/src/main/AndroidManifest.xml` (`CAMERA` permission & optional `android.hardware.camera`)
- `app/src/main/java/com/koms/app/core/network/KomsApiService.kt`
- `app/src/main/java/com/koms/app/data/local/KomsDatabase.kt` & `StorageModule.kt`
- `app/src/main/java/com/koms/app/data/repository/AuthRepositoryImpl.kt` & `RepositoryModule.kt`
- `app/src/main/java/com/koms/app/ui/navigation/KomsRoute.kt` & `KomsNavHost.kt`
- `app/src/test/java/com/koms/app/TestFakes.kt` & `AuthRepositoryAndSessionTest.kt`
- `backend/api/src/app.module.ts`

---

## 5. Verification Results (Observed)

- **Backend Unit Tests (`npm --prefix backend/api test`)**: **7/7 suites passed, 34/34 tests passed** (with mocked Prisma/Database context).
- **Backend E2E Tests (`npm --prefix backend/api run test:e2e -- test/health.e2e-spec.ts test/phase2-api.e2e-spec.ts test/phase3-student.e2e-spec.ts test/phase4-master.e2e-spec.ts`)**: **4/4 suites passed, 15/15 tests passed**.
- **Android Build (`.\gradlew.bat assembleDebug`)**: **Succeeded** (`app-debug.apk` built, Room `4.json` exported).
- **Android Unit Tests (`.\gradlew.bat testDebugUnitTest`)**: **37/37 tests passed, 0 failures, 0 skipped** across 12 test suites (`AuthRepositoryAndSessionTest`: 6, `KomsProjectSmokeTest`: 1, `KomsRootViewModelTest`: 2, `LoginViewModelTest`: 3, `MasterPortalRepositoryTest`: 1, `MasterPortalViewModelsTest`: 5, `PortalRoleHierarchyTest`: 3, `PublicPortalRepositoryCacheTest`: 1, `PublicPortalViewModelsTest`: 4, `StudentPortalRepositoryTest`: 2, `StudentPortalViewModelsTest`: 6, `StudentRegistrationViewModelTest`: 3).
- **Connected Instrumentation UI Tests (`.\gradlew.bat connectedDebugAndroidTest` on `motorola edge 70 fusion - 17`)**: **9/9 Compose UI tests passed, 0 failures, 0 skipped** (`MasterPortalUiTest`: 4, `PublicPortalAndAuthUiTest`: 2, `StudentPortalUiTest`: 3).
- **Physical Device Launch (`adb install -r app-debug.apk` + `adb shell am start -W -n com.koms.app/.MainActivity`)**: Install `Success`, cold launch `Status: ok`, `LaunchState: COLD`, `TotalTime: 1648 ms`.

---

## 6. Out of Scope / Remaining Phases

- **Phase 5 — Senior Instructor Portal**: Full delegated Senior Portal dashboard/operations gated strictly by per-dojo `senior_permission_grants`.
- **Phase 6 — Grand Master Portal**: Organisation-wide multi-dojo analytics, Master assignment management, and system-wide policy controls.
