package com.koms.app.core.network

import com.koms.app.core.common.KomsAppConfig
import com.koms.app.core.security.KeystoreTokenStorage
import com.koms.app.core.security.StoredAuthTokens
import com.koms.app.core.security.TokenStorage
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideTokenRefreshDelegate(
        json: Json,
        appConfig: KomsAppConfig,
    ): TokenRefreshDelegate {
        val bareClient = OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        return object : TokenRefreshDelegate {
            override fun refreshBlocking(
                refreshToken: String,
                rememberSession: Boolean,
            ): StoredAuthTokens? {
                val baseUrl = appConfig.apiBaseUrl.trimEnd('/')
                val payloadJson = json.encodeToString(
                    RefreshTokenRequestDto.serializer(),
                    RefreshTokenRequestDto(refreshToken = refreshToken),
                )
                val request = Request.Builder()
                    .url("$baseUrl/auth/refresh")
                    .post(payloadJson.toRequestBody("application/json".toMediaType()))
                    .build()

                return runCatching {
                    bareClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val body = response.body.string()
                        val parsed = json.decodeFromString(AuthTokensResponseDto.serializer(), body)
                        StoredAuthTokens(
                            accessToken = parsed.accessToken,
                            refreshToken = parsed.refreshToken ?: refreshToken,
                            expiresAtEpochMs = parsed.expiresAtEpochMs,
                            rememberSession = rememberSession,
                        )
                    }
                }.getOrNull()
            }
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: AuthInterceptor,
        appConfig: KomsAppConfig,
    ): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (appConfig.isDebug) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
        appConfig: KomsAppConfig,
    ): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(appConfig.apiBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideKomsApiService(retrofit: Retrofit): KomsApiService =
        retrofit.create(KomsApiService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityBindingsModule {
    @Binds
    @Singleton
    abstract fun bindTokenStorage(impl: KeystoreTokenStorage): TokenStorage
}
