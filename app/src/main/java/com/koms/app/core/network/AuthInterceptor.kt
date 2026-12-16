package com.koms.app.core.network

import com.koms.app.core.security.StoredAuthTokens
import com.koms.app.core.security.TokenStorage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionExpiryNotifier @Inject constructor() {
    private val _expiredEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val expiredEvents: SharedFlow<String> = _expiredEvents.asSharedFlow()

    fun notifyExpired(reason: String) {
        _expiredEvents.tryEmit(reason)
    }
}

interface TokenRefreshDelegate {
    fun refreshBlocking(refreshToken: String, rememberSession: Boolean): StoredAuthTokens?
}

@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenStorage: TokenStorage,
    private val tokenRefreshDelegate: TokenRefreshDelegate,
    private val sessionExpiryNotifier: SessionExpiryNotifier,
) : Interceptor {

    private val refreshLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val isNoAuth = original.header(HEADER_NO_AUTH) == "true"

        val cleanRequestBuilder = original.newBuilder().removeHeader(HEADER_NO_AUTH)
        if (isNoAuth) {
            return chain.proceed(cleanRequestBuilder.build())
        }

        val currentTokens = tokenStorage.getTokens()
        if (currentTokens != null && original.header("Authorization") == null) {
            cleanRequestBuilder.header("Authorization", "Bearer ${currentTokens.accessToken}")
        }

        val response = chain.proceed(cleanRequestBuilder.build())
        if (response.code != 401 || currentTokens == null) {
            return response
        }

        val refreshedTokens = synchronized(refreshLock) {
            val latestTokens = tokenStorage.getTokens()
            if (latestTokens != null && latestTokens.accessToken != currentTokens.accessToken) {
                latestTokens
            } else {
                val refreshToken = latestTokens?.refreshToken
                if (refreshToken.isNullOrBlank()) {
                    null
                } else {
                    tokenRefreshDelegate.refreshBlocking(
                        refreshToken = refreshToken,
                        rememberSession = latestTokens.rememberSession,
                    )?.also { updated ->
                        tokenStorage.saveTokens(updated)
                    }
                }
            }
        }

        if (refreshedTokens == null) {
            tokenStorage.clearTokens()
            sessionExpiryNotifier.notifyExpired("Your session has expired. Please sign in again.")
            return response
        }

        response.close()
        val retriedRequest = original.newBuilder()
            .removeHeader(HEADER_NO_AUTH)
            .header("Authorization", "Bearer ${refreshedTokens.accessToken}")
            .build()
        return chain.proceed(retriedRequest)
    }

    companion object {
        const val HEADER_NO_AUTH = "No-Auth"
        const val NO_AUTH_HEADER = "No-Auth: true"
    }
}
