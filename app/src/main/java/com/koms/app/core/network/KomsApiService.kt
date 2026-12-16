package com.koms.app.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.GET

@Serializable
data class HealthLiveResponse(
    val status: String,
    val service: String,
    val version: String,
    val timestamp: String,
)

/**
 * Base Retrofit REST contract for KOMS backend (/api/v1/).
 * Feature-specific endpoints will be added in subsequent phases.
 */
interface KomsApiService {
    @GET("health/live")
    suspend fun getHealthLive(): HealthLiveResponse
}
