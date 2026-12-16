package com.koms.app.core.network

import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class ApiError(
    val statusCode: Int?,
    val message: String,
    val isUnauthorized: Boolean = statusCode == 401,
    val isForbidden: Boolean = statusCode == 403,
    val isConflict: Boolean = statusCode == 409,
    val isNetworkError: Boolean = false,
)

class ApiException(
    val apiError: ApiError,
    cause: Throwable? = null,
) : Exception(apiError.message, cause)

@Singleton
class ApiErrorParser @Inject constructor(
    private val json: Json,
) {
    fun parse(throwable: Throwable): ApiError {
        return when (throwable) {
            is ApiException -> throwable.apiError
            is HttpException -> {
                val code = throwable.code()
                val rawBody = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull()
                val envelope = rawBody?.let { body ->
                    runCatching { json.decodeFromString(BackendErrorEnvelope.serializer(), body) }.getOrNull()
                }
                val fallback = when (code) {
                    401 -> "Invalid credentials or session expired"
                    403 -> "You do not have permission to perform this action"
                    404 -> "Requested resource was not found"
                    409 -> "A conflicting record already exists"
                    503 -> "Service is temporarily unavailable"
                    else -> "Request failed with status $code"
                }
                ApiError(
                    statusCode = code,
                    message = envelope?.message?.takeIf { it.isNotBlank() } ?: fallback,
                )
            }
            is IOException -> ApiError(
                statusCode = null,
                message = "Unable to connect to the KOMS server. Please check your network connection.",
                isNetworkError = true,
            )
            else -> ApiError(
                statusCode = null,
                message = throwable.message?.takeIf { it.isNotBlank() } ?: "An unexpected error occurred",
            )
        }
    }
}
