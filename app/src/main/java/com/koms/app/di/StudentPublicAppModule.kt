package com.koms.app.di

import com.koms.app.BuildConfig
import com.koms.app.core.common.KomsAppConfig
import com.koms.app.domain.model.PortalRole
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StudentPublicAppModule {
    @Provides
    @Singleton
    fun provideKomsAppConfig(): KomsAppConfig = KomsAppConfig(
        apiBaseUrl = BuildConfig.API_BASE_URL,
        isDebug = BuildConfig.DEBUG,
        appTitle = "Welcome to KOMS",
        appSubtitle = "Karate Organisation Management System\nSign in with your verified student or senior account.",
        allowedRoles = setOf(PortalRole.STUDENT, PortalRole.SENIOR, PortalRole.PUBLIC),
        rejectedRoleMessage = "Grand Master and Dojo Master accounts must sign in using the KOMS Management app.",
    )
}
