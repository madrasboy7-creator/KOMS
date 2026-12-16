package com.koms.app.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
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
}
