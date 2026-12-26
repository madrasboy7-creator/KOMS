package com.koms.app.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class HealthLiveResponse(
    val status: String,
    val service: String,
    val version: String,
    val timestamp: String,
)

/**
 * Retrofit REST contract for KOMS backend (/api/v1/).
 */
interface KomsApiService {
    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("health/live")
    suspend fun getHealthLive(): HealthLiveResponse

    // --- Authentication ---

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthTokensResponseDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @POST("auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequestDto): AuthTokensResponseDto

    @POST("auth/logout")
    suspend fun logout(): LogoutResponseDto

    @GET("auth/me")
    suspend fun getCurrentSession(): AuthUserSessionDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequestDto): ForgotPasswordResponseDto

    @POST("auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequestDto): ChangePasswordResponseDto

    @POST("auth/device-tokens")
    suspend fun registerDeviceToken(@Body request: RegisterDeviceTokenRequestDto): RegisterDeviceTokenResponseDto

    // --- Public Portal ---

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/home")
    suspend fun getPublicHome(): PublicHomeResponseDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/dojos")
    suspend fun getPublicDojos(
        @Query("q") query: String? = null,
        @Query("city") city: String? = null,
        @Query("area") area: String? = null,
        @Query("state") state: String? = null,
        @Query("style") style: String? = null,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<PublicDojoSummaryDto>

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/dojos/{dojoId}")
    suspend fun getPublicDojoDetail(
        @Path("dojoId") dojoId: String,
    ): PublicDojoDetailDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/events")
    suspend fun getPublicEvents(
        @Query("timeframe") timeframe: String = "upcoming",
        @Query("dojoId") dojoId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<PublicEventItemDto>

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/events/{eventId}")
    suspend fun getPublicEventDetail(
        @Path("eventId") eventId: String,
    ): PublicEventItemDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/tournaments")
    suspend fun getPublicTournaments(
        @Query("timeframe") timeframe: String = "upcoming",
        @Query("dojoId") dojoId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<PublicTournamentItemDto>

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/tournaments/{tournamentId}")
    suspend fun getPublicTournamentDetail(
        @Path("tournamentId") tournamentId: String,
    ): PublicTournamentItemDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/gallery")
    suspend fun getPublicGallery(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<PublicGalleryItemDto>

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @POST("public/applications")
    suspend fun submitStudentApplication(
        @Body request: CreateStudentApplicationRequestDto,
    ): StudentApplicationAcknowledgementDto

    @POST("public/transfer-requests")
    suspend fun submitTransferRequest(
        @Body request: CreateTransferRequestDto,
    ): StudentApplicationAcknowledgementDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/categories")
    suspend fun getPublicCategories(): List<PublicCategoryDto>

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/styles")
    suspend fun getPublicStyles(): List<PublicKarateStyleDto>

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/announcements")
    suspend fun getPublicAnnouncements(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<PublicAnnouncementItemDto>

    // --- Student Portal (Authenticated STUDENT) ---

    @GET("student/dashboard")
    suspend fun getStudentDashboard(): StudentDashboardDto

    @GET("student/profile")
    suspend fun getStudentProfile(): StudentProfileDto

    @PATCH("student/profile")
    suspend fun updateStudentProfile(
        @Body request: UpdateStudentProfileRequestDto,
    ): StudentProfileDto

    @GET("student/qr-id")
    suspend fun getStudentQrId(): StudentQrTokenDto

    @POST("student/qr-id/verify")
    suspend fun verifyStudentQrId(
        @Body request: VerifyStudentQrRequestDto,
    ): StudentQrVerificationDto

    @GET("student/attendance")
    suspend fun getStudentAttendance(
        @Query("status") status: String? = null,
        @Query("month") month: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): StudentAttendanceResponseDto

    @GET("student/gradings")
    suspend fun getStudentGradings(): StudentGradingResponseDto

    @GET("student/achievements")
    suspend fun getStudentAchievements(
        @Query("category") category: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<StudentAchievementItemDto>

    @GET("student/certificates")
    suspend fun getStudentCertificates(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<StudentCertificateItemDto>

    @GET("student/certificates/{certificateId}")
    suspend fun getStudentCertificateDetail(
        @Path("certificateId") certificateId: String,
    ): StudentCertificateItemDto

    @GET("student/certificates/{certificateId}/file")
    suspend fun getStudentCertificateFile(
        @Path("certificateId") certificateId: String,
    ): StudentCertificateFileDto

    @GET("student/fees")
    suspend fun getStudentFees(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): StudentFeesResponseDto

    @GET("student/fees/history")
    suspend fun getStudentFeeHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<StudentFeeHistoryItemDto>

    @GET("student/fees/receipts")
    suspend fun getStudentFeeReceipts(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<StudentFeeReceiptDto>

    @GET("student/fees/receipts/{receiptId}")
    suspend fun getStudentFeeReceiptDetail(
        @Path("receiptId") receiptId: String,
    ): StudentFeeReceiptDto

    @GET("student/tournaments")
    suspend fun getStudentTournaments(): List<StudentTournamentParticipationDto>

    @GET("student/events")
    suspend fun getStudentEvents(): List<StudentEventRegistrationDto>

    @GET("student/announcements")
    suspend fun getStudentAnnouncements(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<StudentAnnouncementItemDto>

    @GET("student/announcements/{announcementId}")
    suspend fun getStudentAnnouncementDetail(
        @Path("announcementId") announcementId: String,
    ): StudentAnnouncementItemDto

    @GET("student/notifications")
    suspend fun getStudentNotifications(
        @Query("unreadOnly") unreadOnly: Boolean = false,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): StudentNotificationsResponseDto

    @PATCH("student/notifications/{notificationId}/read")
    suspend fun markStudentNotificationRead(
        @Path("notificationId") notificationId: String,
    ): StudentNotificationItemDto

    @POST("student/notifications/read-all")
    suspend fun markAllStudentNotificationsRead(): MarkAllNotificationsReadResponseDto

    // --- Master Portal (Authenticated MASTER scoped to assigned dojoId) ---

    @GET("dojo/{dojoId}/dashboard")
    suspend fun getMasterDashboard(@Path("dojoId") dojoId: String): MasterDashboardDto

    @GET("dojo/{dojoId}/applications")
    suspend fun getMasterApplications(
        @Path("dojoId") dojoId: String,
        @Query("status") status: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterApplicationItemDto>

    @GET("dojo/{dojoId}/applications/{applicationId}")
    suspend fun getMasterApplicationDetail(
        @Path("dojoId") dojoId: String,
        @Path("applicationId") applicationId: String,
    ): MasterApplicationItemDto

    @POST("dojo/{dojoId}/applications/{applicationId}/approve")
    suspend fun approveMasterApplication(
        @Path("dojoId") dojoId: String,
        @Path("applicationId") applicationId: String,
        @Body request: ReviewApplicationRequestDto,
    ): ApproveApplicationResponseDto

    @POST("dojo/{dojoId}/applications/{applicationId}/reject")
    suspend fun rejectMasterApplication(
        @Path("dojoId") dojoId: String,
        @Path("applicationId") applicationId: String,
        @Body request: RejectApplicationRequestDto,
    ): RejectApplicationResponseDto

    @POST("dojo/{dojoId}/applications/{applicationId}/request-correction")
    suspend fun requestCorrectionMasterApplication(
        @Path("dojoId") dojoId: String,
        @Path("applicationId") applicationId: String,
        @Body request: RequestCorrectionRequestDto,
    ): RejectApplicationResponseDto

    @GET("dojo/{dojoId}/batches")
    suspend fun getMasterBatches(@Path("dojoId") dojoId: String): List<TrainingBatchDto>

    @POST("dojo/{dojoId}/batches")
    suspend fun createMasterBatch(
        @Path("dojoId") dojoId: String,
        @Body request: CreateTrainingBatchRequestDto,
    ): TrainingBatchDto

    @PATCH("dojo/{dojoId}/batches/{batchId}")
    suspend fun updateMasterBatch(
        @Path("dojoId") dojoId: String,
        @Path("batchId") batchId: String,
        @Body request: UpdateTrainingBatchRequestDto,
    ): TrainingBatchDto

    @GET("dojo/{dojoId}/students/meta")
    suspend fun getMasterStudentFormMetadata(@Path("dojoId") dojoId: String): MasterStudentFormMetadataDto

    @GET("dojo/{dojoId}/students")
    suspend fun getMasterStudents(
        @Path("dojoId") dojoId: String,
        @Query("q") query: String? = null,
        @Query("status") status: String? = null,
        @Query("beltRankId") beltRankId: String? = null,
        @Query("batchId") batchId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterStudentSummaryDto>

    @POST("dojo/{dojoId}/students")
    suspend fun createMasterStudent(
        @Path("dojoId") dojoId: String,
        @Body request: CreateMasterStudentRequestDto,
    ): CreateMasterStudentResponseDto

    @GET("dojo/{dojoId}/students/{membershipId}")
    suspend fun getMasterStudentDetail(
        @Path("dojoId") dojoId: String,
        @Path("membershipId") membershipId: String,
    ): MasterStudentDetailDto

    @PATCH("dojo/{dojoId}/students/{membershipId}")
    suspend fun updateMasterStudent(
        @Path("dojoId") dojoId: String,
        @Path("membershipId") membershipId: String,
        @Body request: UpdateMasterStudentRequestDto,
    ): MasterStudentDetailDto

    @PATCH("dojo/{dojoId}/students/{membershipId}/status")
    suspend fun updateMasterStudentStatus(
        @Path("dojoId") dojoId: String,
        @Path("membershipId") membershipId: String,
        @Body request: UpdateStudentStatusRequestDto,
    ): MasterStudentDetailDto

    @POST("dojo/{dojoId}/students/{membershipId}/documents")
    suspend fun addMasterStudentDocument(
        @Path("dojoId") dojoId: String,
        @Path("membershipId") membershipId: String,
        @Body request: AddStudentDocumentRequestDto,
    ): StudentDocumentDto

    @DELETE("dojo/{dojoId}/students/{membershipId}/documents/{documentId}")
    suspend fun deleteMasterStudentDocument(
        @Path("dojoId") dojoId: String,
        @Path("membershipId") membershipId: String,
        @Path("documentId") documentId: String,
    ): DeleteResultDto

    @GET("dojo/{dojoId}/seniors")
    suspend fun getMasterSeniors(@Path("dojoId") dojoId: String): List<MasterSeniorItemDto>

    @POST("dojo/{dojoId}/seniors/assign")
    suspend fun assignMasterSenior(
        @Path("dojoId") dojoId: String,
        @Body request: AssignSeniorRequestDto,
    ): AssignSeniorResponseDto

    @POST("dojo/{dojoId}/seniors/{seniorUserId}/revoke")
    suspend fun revokeMasterSenior(
        @Path("dojoId") dojoId: String,
        @Path("seniorUserId") seniorUserId: String,
    ): LogoutResponseDto

    @GET("dojo/{dojoId}/permissions/catalog")
    suspend fun getMasterPermissionCatalog(@Path("dojoId") dojoId: String): List<PermissionCatalogItemDto>

    @PUT("dojo/{dojoId}/seniors/{seniorUserId}/permissions")
    suspend fun updateMasterSeniorPermissions(
        @Path("dojoId") dojoId: String,
        @Path("seniorUserId") seniorUserId: String,
        @Body request: UpdateSeniorPermissionsRequestDto,
    ): UpdateSeniorPermissionsResponseDto

    @GET("dojo/{dojoId}/attendance/dashboard")
    suspend fun getMasterAttendanceDashboard(
        @Path("dojoId") dojoId: String,
        @Query("date") date: String? = null,
        @Query("batchId") batchId: String? = null,
    ): AttendanceDashboardDto

    @GET("dojo/{dojoId}/attendance/reports")
    suspend fun getMasterAttendanceReport(
        @Path("dojoId") dojoId: String,
        @Query("period") period: String = "MONTHLY",
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("batchId") batchId: String? = null,
        @Query("membershipId") membershipId: String? = null,
    ): MasterAttendanceReportResponseDto

    @GET("dojo/{dojoId}/attendance/sessions")
    suspend fun getMasterAttendanceSessions(
        @Path("dojoId") dojoId: String,
        @Query("date") date: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("batchId") batchId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterAttendanceSessionDto>

    @POST("dojo/{dojoId}/attendance/sessions")
    suspend fun createMasterAttendanceSession(
        @Path("dojoId") dojoId: String,
        @Body request: CreateAttendanceSessionRequestDto,
    ): MasterAttendanceSessionDto

    @GET("dojo/{dojoId}/attendance/sessions/{sessionId}")
    suspend fun getMasterAttendanceSessionDetail(
        @Path("dojoId") dojoId: String,
        @Path("sessionId") sessionId: String,
    ): AttendanceSessionDetailDto

    @GET("dojo/{dojoId}/attendance/sessions/{sessionId}/history")
    suspend fun getMasterAttendanceSessionHistory(
        @Path("dojoId") dojoId: String,
        @Path("sessionId") sessionId: String,
    ): List<AttendanceSessionHistoryItemDto>

    @POST("dojo/{dojoId}/attendance/sessions/{sessionId}/mark")
    suspend fun markMasterAttendance(
        @Path("dojoId") dojoId: String,
        @Path("sessionId") sessionId: String,
        @Body request: BulkMarkAttendanceRequestDto,
    ): AttendanceSessionDetailDto

    @POST("dojo/{dojoId}/attendance/sessions/{sessionId}/qr-checkin")
    suspend fun qrCheckInMasterAttendance(
        @Path("dojoId") dojoId: String,
        @Path("sessionId") sessionId: String,
        @Body request: QrCheckInRequestDto,
    ): QrCheckInResponseDto

    @GET("dojo/{dojoId}/gradings")
    suspend fun getMasterGradings(@Path("dojoId") dojoId: String): MasterGradingOverviewDto

    @POST("dojo/{dojoId}/gradings")
    suspend fun recordMasterGrading(
        @Path("dojoId") dojoId: String,
        @Body request: RecordGradingRequestDto,
    ): LogoutResponseDto

    @GET("dojo/{dojoId}/achievements")
    suspend fun getMasterAchievements(@Path("dojoId") dojoId: String): List<MasterAchievementItemDto>

    @POST("dojo/{dojoId}/achievements")
    suspend fun awardMasterAchievement(
        @Path("dojoId") dojoId: String,
        @Body request: AwardAchievementRequestDto,
    ): MasterAchievementItemDto

    @GET("dojo/{dojoId}/certificates")
    suspend fun getMasterCertificates(@Path("dojoId") dojoId: String): List<MasterCertificateItemDto>

    @POST("dojo/{dojoId}/certificates")
    suspend fun issueMasterCertificate(
        @Path("dojoId") dojoId: String,
        @Body request: IssueCertificateRequestDto,
    ): MasterCertificateItemDto

    @GET("dojo/{dojoId}/fees/types")
    suspend fun getMasterFeeTypes(@Path("dojoId") dojoId: String): List<MasterFeeTypeDto>

    @POST("dojo/{dojoId}/fees/types")
    suspend fun createMasterFeeType(
        @Path("dojoId") dojoId: String,
        @Body request: CreateFeeTypeRequestDto,
    ): MasterFeeTypeDto

    @PATCH("dojo/{dojoId}/fees/types/{feeTypeId}")
    suspend fun updateMasterFeeType(
        @Path("dojoId") dojoId: String,
        @Path("feeTypeId") feeTypeId: String,
        @Body request: UpdateFeeTypeRequestDto,
    ): MasterFeeTypeDto

    @GET("dojo/{dojoId}/fees/assessments")
    suspend fun getMasterFeeAssessments(
        @Path("dojoId") dojoId: String,
        @Query("status") status: String? = null,
        @Query("billingPeriod") billingPeriod: String? = null,
        @Query("membershipId") membershipId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): MasterFeesOverviewDto

    @POST("dojo/{dojoId}/fees/assessments")
    suspend fun createMasterFeeAssessment(
        @Path("dojoId") dojoId: String,
        @Body request: CreateFeeAssessmentRequestDto,
    ): MasterFeeAssessmentItemDto

    @POST("dojo/{dojoId}/fees/assessments/{assessmentId}/payments")
    suspend fun recordMasterFeePayment(
        @Path("dojoId") dojoId: String,
        @Path("assessmentId") assessmentId: String,
        @Body request: RecordManualPaymentRequestDto,
    ): MasterFeePaymentOutcomeDto

    @GET("dojo/{dojoId}/fees/assessments/{assessmentId}/history")
    suspend fun getMasterFeeHistory(
        @Path("dojoId") dojoId: String,
        @Path("assessmentId") assessmentId: String,
    ): List<FeeHistoryEntryDto>

    @GET("dojo/{dojoId}/fees/payments")
    suspend fun getMasterFeePayments(
        @Path("dojoId") dojoId: String,
        @Query("membershipId") membershipId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterFeePaymentItemDto>

    @GET("dojo/{dojoId}/fees/receipts/{receiptId}")
    suspend fun getMasterFeeReceipt(
        @Path("dojoId") dojoId: String,
        @Path("receiptId") receiptId: String,
    ): FeeReceiptDetailDto

    @GET("dojo/{dojoId}/fees/reports/monthly")
    suspend fun getMasterMonthlyFeeReport(
        @Path("dojoId") dojoId: String,
        @Query("month") month: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): MonthlyFeeReportDto

    @GET("dojo/{dojoId}/events")
    suspend fun getMasterEvents(@Path("dojoId") dojoId: String): List<MasterEventItemDto>

    @POST("dojo/{dojoId}/events")
    suspend fun createMasterEvent(
        @Path("dojoId") dojoId: String,
        @Body request: CreateMasterEventRequestDto,
    ): MasterEventItemDto

    @PATCH("dojo/{dojoId}/events/{eventId}")
    suspend fun updateMasterEvent(
        @Path("dojoId") dojoId: String,
        @Path("eventId") eventId: String,
        @Body request: UpdateMasterEventRequestDto,
    ): MasterEventItemDto

    @GET("dojo/{dojoId}/events/{eventId}/registrations")
    suspend fun getMasterEventRegistrations(
        @Path("dojoId") dojoId: String,
        @Path("eventId") eventId: String,
    ): List<MasterEventRegistrationItemDto>

    @GET("dojo/{dojoId}/tournaments")
    suspend fun getMasterTournaments(@Path("dojoId") dojoId: String): List<MasterTournamentSummaryDto>

    @POST("dojo/{dojoId}/tournaments")
    suspend fun createMasterTournament(
        @Path("dojoId") dojoId: String,
        @Body request: CreateMasterTournamentRequestDto,
    ): MasterTournamentSummaryDto

    @GET("dojo/{dojoId}/tournaments/{tournamentId}")
    suspend fun getMasterTournamentDetail(
        @Path("dojoId") dojoId: String,
        @Path("tournamentId") tournamentId: String,
    ): MasterTournamentDetailDto

    @POST("dojo/{dojoId}/tournaments/{tournamentId}/categories")
    suspend fun addMasterTournamentCategory(
        @Path("dojoId") dojoId: String,
        @Path("tournamentId") tournamentId: String,
        @Body request: CreateTournamentCategoryRequestDto,
    ): TournamentCategoryDetailDto

    @POST("dojo/{dojoId}/tournaments/{tournamentId}/participants")
    suspend fun registerMasterTournamentParticipant(
        @Path("dojoId") dojoId: String,
        @Path("tournamentId") tournamentId: String,
        @Body request: RegisterTournamentParticipantRequestDto,
    ): TournamentParticipantDetailDto

    @POST("dojo/{dojoId}/tournaments/{tournamentId}/judges")
    suspend fun assignMasterJudgeSlot(
        @Path("dojoId") dojoId: String,
        @Path("tournamentId") tournamentId: String,
        @Body request: AssignJudgeSlotRequestDto,
    ): TournamentJudgeDto

    @POST("dojo/{dojoId}/tournaments/{tournamentId}/scores")
    suspend fun submitMasterJudgeScore(
        @Path("dojoId") dojoId: String,
        @Path("tournamentId") tournamentId: String,
        @Body request: SubmitJudgeScoreRequestDto,
    ): SubmitJudgeScoreResponseDto

    @GET("dojo/{dojoId}/reports")
    suspend fun getMasterReports(
        @Path("dojoId") dojoId: String,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): MasterReportsDto

    @GET("dojo/{dojoId}/announcements")
    suspend fun getMasterAnnouncements(@Path("dojoId") dojoId: String): List<MasterAnnouncementItemDto>

    @POST("dojo/{dojoId}/announcements")
    suspend fun createMasterAnnouncement(
        @Path("dojoId") dojoId: String,
        @Body request: CreateMasterAnnouncementRequestDto,
    ): MasterAnnouncementItemDto

    @GET("dojo/{dojoId}/settings")
    suspend fun getMasterDojoSettings(@Path("dojoId") dojoId: String): MasterDojoSettingsDto

    @PATCH("dojo/{dojoId}/settings")
    suspend fun updateMasterDojoSettings(
        @Path("dojoId") dojoId: String,
        @Body request: UpdateDojoSettingsRequestDto,
    ): MasterDojoSettingsDto

    @GET("dojo/{dojoId}/audit-logs")
    suspend fun getMasterAuditLogs(
        @Path("dojoId") dojoId: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterAuditLogItemDto>

    // --- SENIOR INSTRUCTOR PORTAL (Phase 5 — Zero Automatic Privileges) ---

    @GET("senior/dashboard")
    suspend fun getSeniorDashboard(@Query("dojoId") dojoId: String? = null): SeniorDashboardDto

    @GET("senior/applications")
    suspend fun getSeniorApplications(
        @Query("dojoId") dojoId: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterApplicationItemDto>

    @POST("senior/applications/{applicationId}/approve")
    suspend fun approveSeniorApplication(
        @Path("applicationId") applicationId: String,
        @Body request: ReviewApplicationRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): ApproveApplicationResponseDto

    @POST("senior/applications/{applicationId}/request-correction")
    suspend fun requestCorrectionSeniorApplication(
        @Path("applicationId") applicationId: String,
        @Body request: RequestCorrectionRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): RejectApplicationResponseDto

    @POST("senior/applications/{applicationId}/reject")
    suspend fun rejectSeniorApplication(
        @Path("applicationId") applicationId: String,
        @Body request: RejectApplicationRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): RejectApplicationResponseDto

    @GET("senior/batches")
    suspend fun getSeniorBatches(@Query("dojoId") dojoId: String? = null): List<TrainingBatchDto>

    @GET("senior/students")
    suspend fun getSeniorStudents(
        @Query("dojoId") dojoId: String? = null,
        @Query("q") query: String? = null,
        @Query("status") status: String? = null,
        @Query("beltRankId") beltRankId: String? = null,
        @Query("batchId") batchId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterStudentSummaryDto>

    @GET("senior/students/{membershipId}")
    suspend fun getSeniorStudentDetail(
        @Path("membershipId") membershipId: String,
        @Query("dojoId") dojoId: String? = null,
    ): MasterStudentDetailDto

    @PATCH("senior/students/{membershipId}")
    suspend fun updateSeniorStudentBiodata(
        @Path("membershipId") membershipId: String,
        @Body request: UpdateMasterStudentRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): MasterStudentDetailDto

    @GET("senior/attendance/dashboard")
    suspend fun getSeniorAttendanceDashboard(
        @Query("dojoId") dojoId: String? = null,
        @Query("date") date: String? = null,
        @Query("batchId") batchId: String? = null,
    ): AttendanceDashboardDto

    @GET("senior/attendance/reports")
    suspend fun getSeniorAttendanceReport(
        @Query("dojoId") dojoId: String? = null,
        @Query("period") period: String = "MONTHLY",
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("batchId") batchId: String? = null,
    ): MasterAttendanceReportResponseDto

    @GET("senior/attendance/sessions")
    suspend fun getSeniorAttendanceSessions(
        @Query("dojoId") dojoId: String? = null,
        @Query("date") date: String? = null,
        @Query("batchId") batchId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterAttendanceSessionDto>

    @POST("senior/attendance/sessions")
    suspend fun createSeniorAttendanceSession(
        @Body request: CreateAttendanceSessionRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): MasterAttendanceSessionDto

    @GET("senior/attendance/sessions/{sessionId}")
    suspend fun getSeniorAttendanceSessionDetail(
        @Path("sessionId") sessionId: String,
        @Query("dojoId") dojoId: String? = null,
    ): AttendanceSessionDetailDto

    @POST("senior/attendance/sessions/{sessionId}/mark")
    suspend fun markSeniorAttendance(
        @Path("sessionId") sessionId: String,
        @Body request: BulkMarkAttendanceRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): AttendanceSessionDetailDto

    @POST("senior/attendance/sessions/{sessionId}/qr-checkin")
    suspend fun seniorQrCheckIn(
        @Path("sessionId") sessionId: String,
        @Body request: QrCheckInRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): QrCheckInResponseDto

    @GET("senior/fees/types")
    suspend fun getSeniorFeeTypes(@Query("dojoId") dojoId: String? = null): List<MasterFeeTypeDto>

    @POST("senior/fees/types")
    suspend fun createSeniorFeeType(
        @Body request: CreateFeeTypeRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): MasterFeeTypeDto

    @GET("senior/fees/assessments")
    suspend fun getSeniorFeeAssessments(
        @Query("dojoId") dojoId: String? = null,
        @Query("status") status: String? = null,
        @Query("billingPeriod") billingPeriod: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): SeniorFeesOverviewDto

    @GET("senior/fees/payments")
    suspend fun getSeniorFeePayments(
        @Query("dojoId") dojoId: String? = null,
        @Query("membershipId") membershipId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<MasterFeePaymentItemDto>

    @GET("senior/fees/receipts/{receiptId}")
    suspend fun getSeniorFeeReceipt(
        @Path("receiptId") receiptId: String,
        @Query("dojoId") dojoId: String? = null,
    ): FeeReceiptDetailDto

    @POST("senior/fees/assessments")
    suspend fun createSeniorFeeAssessment(
        @Body request: CreateFeeAssessmentRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): SeniorFeeAssessmentCreatedDto

    @POST("senior/fees/assessments/{assessmentId}/payments")
    suspend fun recordSeniorFeePayment(
        @Path("assessmentId") assessmentId: String,
        @Body request: RecordManualPaymentRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): SeniorFeePaymentUpdatedDto

    @GET("senior/gradings")
    suspend fun getSeniorGradings(@Query("dojoId") dojoId: String? = null): SeniorGradingsOverviewDto

    @POST("senior/gradings")
    suspend fun recordSeniorGrading(
        @Body request: RecordGradingRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): SeniorGradingRecordedDto

    @GET("senior/events")
    suspend fun getSeniorEvents(@Query("dojoId") dojoId: String? = null): List<MasterEventItemDto>

    @POST("senior/events")
    suspend fun createSeniorEvent(
        @Body request: CreateMasterEventRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): MasterEventItemDto

    @PATCH("senior/events/{eventId}")
    suspend fun updateSeniorEvent(
        @Path("eventId") eventId: String,
        @Body request: UpdateMasterEventRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): MasterEventItemDto

    @GET("senior/events/{eventId}/registrations")
    suspend fun getSeniorEventRegistrations(
        @Path("eventId") eventId: String,
        @Query("dojoId") dojoId: String? = null,
    ): List<MasterEventRegistrationItemDto>

    @GET("senior/tournaments")
    suspend fun getSeniorTournaments(@Query("dojoId") dojoId: String? = null): List<MasterTournamentSummaryDto>

    @GET("senior/tournaments/{tournamentId}")
    suspend fun getSeniorTournamentDetail(
        @Path("tournamentId") tournamentId: String,
        @Query("dojoId") dojoId: String? = null,
    ): MasterTournamentDetailDto

    @POST("senior/tournaments/{tournamentId}/scores")
    suspend fun submitSeniorJudgeScore(
        @Path("tournamentId") tournamentId: String,
        @Body request: SubmitJudgeScoreRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): SubmitJudgeScoreResponseDto

    @GET("senior/announcements")
    suspend fun getSeniorAnnouncements(@Query("dojoId") dojoId: String? = null): List<MasterAnnouncementItemDto>

    @POST("senior/announcements")
    suspend fun createSeniorAnnouncement(
        @Body request: CreateMasterAnnouncementRequestDto,
        @Query("dojoId") dojoId: String? = null,
    ): SeniorAnnouncementCreatedDto

    @GET("senior/settings")
    suspend fun getSeniorDojoSettings(@Query("dojoId") dojoId: String? = null): MasterDojoSettingsDto

    // --- GRAND MASTER PORTAL (Phase 6 — Organisation-level Authority) ---

    @GET("grand-master/dashboard")
    suspend fun getGrandMasterDashboard(): GmDashboardDto

    @GET("grand-master/organisation")
    suspend fun getGrandMasterOrganisation(): GmOrganisationDetailDto

    @PATCH("grand-master/organisation")
    suspend fun updateGrandMasterOrganisation(
        @Body request: UpdateOrganisationRequestDto,
    ): GmOrganisationDetailDto

    @GET("grand-master/dojos")
    suspend fun getGrandMasterDojos(
        @Query("q") query: String? = null,
        @Query("status") status: String = "all",
        @Query("sort") sort: String = "name_asc",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<GmDojoItemDto>

    @POST("grand-master/dojos")
    suspend fun createGrandMasterDojo(
        @Body request: CreateGmDojoRequestDto,
    ): GmDojoItemDto

    @GET("grand-master/dojos/{dojoId}")
    suspend fun getGrandMasterDojoDetail(
        @Path("dojoId") dojoId: String,
    ): GmDojoDetailDto

    @PATCH("grand-master/dojos/{dojoId}")
    suspend fun updateGrandMasterDojo(
        @Path("dojoId") dojoId: String,
        @Body request: UpdateGmDojoRequestDto,
    ): GmDojoItemDto

    @PATCH("grand-master/dojos/{dojoId}/status")
    suspend fun updateGrandMasterDojoStatus(
        @Path("dojoId") dojoId: String,
        @Body request: UpdateGmDojoStatusRequestDto,
    ): GmDojoStatusResponseDto

    @GET("grand-master/masters")
    suspend fun getGrandMasterMasters(
        @Query("q") query: String? = null,
        @Query("status") status: String = "active",
        @Query("dojoId") dojoId: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<GmMasterAssignmentDto>

    @GET("grand-master/masters/eligible")
    suspend fun getGrandMasterEligibleUsers(
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<GmEligibleUserDto>

    @POST("grand-master/master-assignments")
    suspend fun createGrandMasterAssignment(
        @Body request: CreateGmMasterAssignmentRequestDto,
    ): GmMasterAssignmentResultDto

    @PATCH("grand-master/master-assignments/{assignmentId}")
    suspend fun reassignGrandMaster(
        @Path("assignmentId") assignmentId: String,
        @Body request: ReassignGmMasterRequestDto,
    ): GmMasterAssignmentResultDto

    @PATCH("grand-master/master-assignments/{assignmentId}/revoke")
    suspend fun revokeGrandMasterAssignment(
        @Path("assignmentId") assignmentId: String,
        @Body request: RevokeGmMasterRequestDto,
    ): GmMasterRevokeResultDto

    @GET("grand-master/announcements")
    suspend fun getGrandMasterAnnouncements(
        @Query("status") status: String = "ALL",
        @Query("q") query: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<GmAnnouncementDto>

    @POST("grand-master/announcements")
    suspend fun createGrandMasterAnnouncement(
        @Body request: CreateGmAnnouncementRequestDto,
    ): GmAnnouncementDto

    @PATCH("grand-master/announcements/{announcementId}")
    suspend fun updateGrandMasterAnnouncement(
        @Path("announcementId") announcementId: String,
        @Body request: UpdateGmAnnouncementRequestDto,
    ): GmAnnouncementDto

    @DELETE("grand-master/announcements/{announcementId}")
    suspend fun deleteGrandMasterAnnouncement(
        @Path("announcementId") announcementId: String,
    ): DeleteResultDto

    @GET("grand-master/analytics/overview")
    suspend fun getGrandMasterAnalyticsOverview(
        @Query("dojoId") dojoId: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): GmAnalyticsOverviewDto

    @GET("grand-master/analytics/dojos")
    suspend fun getGrandMasterAnalyticsDojos(): GmDojoAnalyticsListDto

    @GET("grand-master/analytics/attendance")
    suspend fun getGrandMasterAnalyticsAttendance(
        @Query("dojoId") dojoId: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): GmAttendanceAnalyticsDto

    @GET("grand-master/analytics/fees")
    suspend fun getGrandMasterAnalyticsFees(
        @Query("dojoId") dojoId: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): GmFeeSummaryDto

    @GET("grand-master/audit-logs")
    suspend fun getGrandMasterAuditLogs(
        @Query("q") query: String? = null,
        @Query("action") action: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): PaginatedResponseDto<GmAuditLogItemDto>

    @GET("grand-master/settings")
    suspend fun getGrandMasterSettings(): GmSettingsResponseDto

    @PATCH("grand-master/settings")
    suspend fun updateGrandMasterSettings(
        @Body request: UpdateGmSettingsRequestDto,
    ): GmSettingsResponseDto

    // --- GRAND MASTER NATIVE PUBLIC CMS, MEDIA, EVENTS & TOURNAMENTS ---

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/cms")
    suspend fun getPublicPublishedCms(): PublicPublishedCmsResponseDto

    @GET("grand-master/cms/summary")
    suspend fun getGmCmsSummary(): GmCmsSummaryDto

    @GET("grand-master/cms/pages")
    suspend fun getGmCmsPages(): CmsPagesListDto

    @GET("grand-master/cms/pages/{pageKey}")
    suspend fun getGmCmsPage(@Path("pageKey") pageKey: String): CmsPageDetailDto

    @PUT("grand-master/cms/pages/{pageKey}/draft")
    suspend fun saveGmCmsDraft(
        @Path("pageKey") pageKey: String,
        @Body request: SaveCmsDraftRequestDto,
    ): CmsPageDetailDto

    @POST("grand-master/cms/pages/{pageKey}/publish")
    suspend fun publishGmCmsPage(
        @Path("pageKey") pageKey: String,
        @Body request: PublishCmsPageRequestDto,
    ): PublishCmsPageResponseDto

    @POST("grand-master/cms/pages/{pageKey}/unpublish")
    suspend fun unpublishGmCmsPage(
        @Path("pageKey") pageKey: String,
    ): GmUnpublishCmsResponseDto

    @POST("grand-master/cms/pages/{pageKey}/archive")
    suspend fun archiveGmCmsPage(@Path("pageKey") pageKey: String): LogoutResponseDto

    @GET("grand-master/cms/pages/{pageKey}/revisions")
    suspend fun getGmCmsRevisions(@Path("pageKey") pageKey: String): CmsRevisionsListDto

    @POST("grand-master/cms/pages/{pageKey}/revisions/{revisionId}/restore")
    suspend fun restoreGmCmsRevision(
        @Path("pageKey") pageKey: String,
        @Path("revisionId") revisionId: String,
    ): LogoutResponseDto

    @POST("media/signed-upload")
    suspend fun createMediaSignedUpload(
        @Body request: MediaSignedUploadRequestDto,
    ): MediaSignedUploadResponseDto

    @GET("grand-master/media")
    suspend fun getGmMedia(): GmMediaListDto

    @POST("grand-master/media")
    suspend fun registerGmMedia(@Body request: RegisterGmMediaRequestDto): GmMediaItemDto

    @GET("grand-master/media/{mediaId}/preview-url")
    suspend fun getGmMediaPreviewUrl(@Path("mediaId") mediaId: String): MediaPreviewUrlDto

    @PUT("grand-master/media/{mediaId}/replace")
    suspend fun replaceGmMedia(
        @Path("mediaId") mediaId: String,
        @Body request: ReplaceMediaRequestDto,
    ): GmMediaItemDto

    @DELETE("grand-master/media/{mediaId}")
    suspend fun deleteGmMedia(@Path("mediaId") mediaId: String): DeleteResultDto

    // --- Categories, Styles & Public Dojo Info ---

    @GET("grand-master/categories")
    suspend fun getGmCategories(): GmCategoriesListDto

    @POST("grand-master/categories")
    suspend fun createGmCategory(@Body request: CreateGmCategoryRequestDto): GmCategoryDto

    @PATCH("grand-master/categories/{categoryId}")
    suspend fun updateGmCategory(
        @Path("categoryId") categoryId: String,
        @Body request: UpdateGmCategoryRequestDto,
    ): GmCategoryDto

    @PATCH("grand-master/categories/{categoryId}/status")
    suspend fun updateGmCategoryStatus(
        @Path("categoryId") categoryId: String,
        @Body request: UpdatePublishStatusRequestDto,
    ): GmCategoryDto

    @DELETE("grand-master/categories/{categoryId}")
    suspend fun deleteGmCategory(
        @Path("categoryId") categoryId: String,
        @Query("force") force: Boolean = false,
    ): DeleteResultDto

    @GET("grand-master/styles")
    suspend fun getGmStyles(): GmStylesListDto

    @POST("grand-master/styles")
    suspend fun createGmStyle(@Body request: CreateGmStyleRequestDto): GmStyleDto

    @PATCH("grand-master/styles/{styleId}")
    suspend fun updateGmStyle(
        @Path("styleId") styleId: String,
        @Body request: UpdateGmStyleRequestDto,
    ): GmStyleDto

    @PATCH("grand-master/styles/{styleId}/status")
    suspend fun updateGmStyleStatus(
        @Path("styleId") styleId: String,
        @Body request: UpdatePublishStatusRequestDto,
    ): GmStyleDto

    @DELETE("grand-master/styles/{styleId}")
    suspend fun deleteGmStyle(
        @Path("styleId") styleId: String,
        @Query("force") force: Boolean = false,
    ): DeleteResultDto

    @GET("grand-master/public-dojos")
    suspend fun getGmPublicDojos(): GmPublicDojosListDto

    @PATCH("grand-master/public-dojos/{dojoId}")
    suspend fun updateGmPublicDojo(
        @Path("dojoId") dojoId: String,
        @Body request: UpdateGmPublicDojoRequestDto,
    ): GmPublicDojoInfoDto

    @GET("grand-master/events")
    suspend fun getGmEvents(): GmEventsListDto

    @POST("grand-master/events")
    suspend fun createGmEvent(@Body request: CreateGmEventRequestDto): GmEventCreatedDto

    @PATCH("grand-master/events/{eventId}")
    suspend fun updateGmEvent(
        @Path("eventId") eventId: String,
        @Body request: UpdateGmEventRequestDto,
    ): GmEventItemDto

    @DELETE("grand-master/events/{eventId}")
    suspend fun deleteGmEvent(@Path("eventId") eventId: String): DeleteResultDto

    @GET("grand-master/tournaments")
    suspend fun getGmTournaments(): GmTournamentsListDto

    @POST("grand-master/tournaments")
    suspend fun createGmTournament(@Body request: CreateGmTournamentRequestDto): GmTournamentCreatedDto

    @POST("grand-master/tournaments/{tournamentId}/categories")
    suspend fun addGmTournamentCategory(
        @Path("tournamentId") tournamentId: String,
        @Body request: AddGmTournamentCategoryRequestDto,
    ): GmTournamentCategoryItemDto

    @GET("grand-master/tournaments/{tournamentId}/candidates")
    suspend fun getGmTournamentCandidates(
        @Path("tournamentId") tournamentId: String,
    ): GmTournamentCandidatesListDto

    @POST("grand-master/tournaments/{tournamentId}/candidates/{participantId}/decision")
    suspend fun decideGmTournamentCandidate(
        @Path("tournamentId") tournamentId: String,
        @Path("participantId") participantId: String,
        @Body request: TournamentCandidateDecisionRequestDto,
    ): TournamentCandidateDecisionResponseDto

    @GET("grand-master/gradings")
    suspend fun getGmGradings(): GmGradingsOverviewDto

    @POST("grand-master/gradings")
    suspend fun createGmGradingEvent(
        @Body request: CreateGmGradingEventRequestDto,
    ): GmGradingEventCreatedDto

    @POST("grand-master/gradings/{gradingRecordId}/approve")
    suspend fun approveGmGradingProgression(
        @Path("gradingRecordId") gradingRecordId: String,
        @Body request: ApproveGradingProgressionRequestDto,
    ): ApproveGradingProgressionResponseDto

    // --- GRAND MASTER AUTHORISATIONS, DOJO APPROVALS & FCM DISPATCH ---

    @GET("grand-master/authorisations")
    suspend fun getGmAuthorisations(
        @Query("status") status: String = "ALL",
        @Query("q") query: String? = null,
    ): GmMasterAuthorisationsListDto

    @POST("grand-master/authorisations")
    suspend fun createGmAuthorisation(
        @Body request: CreateGmMasterAuthorisationRequestDto,
    ): GmMasterAuthorisationItemDto

    @PATCH("grand-master/authorisations/{authId}/status")
    suspend fun updateGmAuthorisationStatus(
        @Path("authId") authId: String,
        @Body request: UpdateGmMasterAuthStatusRequestDto,
    ): GmMasterAuthorisationItemDto

    @GET("grand-master/dojo-applications")
    suspend fun getGmDojoApplications(
        @Query("status") status: String = "ALL",
        @Query("q") query: String? = null,
    ): GmDojoApplicationsListDto

    @POST("grand-master/dojo-applications/{applicationId}/approve")
    suspend fun approveGmDojoApplication(
        @Path("applicationId") applicationId: String,
        @Body request: ReviewDojoAppRequestDto,
    ): DojoApprovalDecisionResponseDto

    @POST("grand-master/dojo-applications/{applicationId}/reject")
    suspend fun rejectGmDojoApplication(
        @Path("applicationId") applicationId: String,
        @Body request: RejectDojoAppRequestDto,
    ): DojoApprovalDecisionResponseDto

    @POST("grand-master/dojo-applications/{applicationId}/request-correction")
    suspend fun requestCorrectionGmDojoApplication(
        @Path("applicationId") applicationId: String,
        @Body request: RejectDojoAppRequestDto,
    ): DojoApprovalDecisionResponseDto

    @POST("grand-master/notifications/dispatch")
    suspend fun dispatchGmNotifications(): FcmOutboxDispatchResponseDto

    @POST("grand-master/masters/register")
    suspend fun registerGmMasterAccount(
        @Body request: RegisterMasterAccountRequestDto,
    ): RegisterMasterAccountResponseDto

    @POST("grand-master/dojos/register")
    suspend fun registerGmDojoWithMaster(
        @Body request: RegisterDojoRequestDto,
    ): RegisterDojoResponseDto

    @POST("grand-master/dojos/{dojoId}/candidates")
    suspend fun registerGmCandidateAccount(
        @Path("dojoId") dojoId: String,
        @Body request: RegisterCandidateRequestDto,
    ): RegisterCandidateResponseDto

    @GET("grand-master/onboarding/overview")
    suspend fun getGmOnboardingOverview(): GmOnboardingOverviewDto

    @POST("grand-master/onboarding/master-dojo")
    suspend fun onboardGmMasterAndDojo(
        @Body request: OnboardingMasterDojoRequestDto,
    ): OnboardingMasterDojoResponseDto

    // --- DOJO MASTER APPROVALS & APPROVED MASTERS MANAGEMENT ---

    @GET("grand-master/master-applications")
    suspend fun getGmMasterApplications(
        @Query("status") status: String = "ALL",
        @Query("q") query: String? = null,
    ): GmMasterApplicationsListDto

    @GET("grand-master/master-applications/{authId}")
    suspend fun getGmMasterApplicationDetail(
        @Path("authId") authId: String,
    ): GmMasterApplicationDetailDto

    @POST("grand-master/master-applications/{authId}/approve")
    suspend fun approveGmMasterApplication(
        @Path("authId") authId: String,
        @Body request: ApproveMasterAppRequestDto,
    ): MasterApplicationDecisionResponseDto

    @POST("grand-master/master-applications/{authId}/reject")
    suspend fun rejectGmMasterApplication(
        @Path("authId") authId: String,
        @Body request: RejectMasterAppRequestDto,
    ): MasterApplicationDecisionResponseDto

    @POST("grand-master/master-applications/{authId}/request-correction")
    suspend fun requestCorrectionGmMasterApplication(
        @Path("authId") authId: String,
        @Body request: RequestCorrectionMasterAppRequestDto,
    ): MasterApplicationDecisionResponseDto

    @POST("grand-master/master-applications/{authId}/suspend")
    suspend fun suspendGmMaster(
        @Path("authId") authId: String,
        @Body request: SuspendOrReactivateMasterRequestDto,
    ): MasterApplicationDecisionResponseDto

    @POST("grand-master/master-applications/{authId}/reactivate")
    suspend fun reactivateGmMaster(
        @Path("authId") authId: String,
        @Body request: SuspendOrReactivateMasterRequestDto,
    ): MasterApplicationDecisionResponseDto

    @PATCH("grand-master/master-applications/{authId}/edit")
    suspend fun editGmApprovedMaster(
        @Path("authId") authId: String,
        @Body request: EditApprovedMasterRequestDto,
    ): GmMasterApplicationItemDto
}
