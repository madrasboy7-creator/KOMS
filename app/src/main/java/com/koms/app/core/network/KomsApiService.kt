package com.koms.app.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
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

    // --- Public Portal ---

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/home")
    suspend fun getPublicHome(): PublicHomeResponseDto

    @Headers(AuthInterceptor.NO_AUTH_HEADER)
    @GET("public/dojos")
    suspend fun getPublicDojos(
        @Query("q") query: String? = null,
        @Query("city") city: String? = null,
        @Query("state") state: String? = null,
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
    @POST("public/applications")
    suspend fun submitStudentApplication(
        @Body request: CreateStudentApplicationRequestDto,
    ): StudentApplicationAcknowledgementDto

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
}
