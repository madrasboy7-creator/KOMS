package com.koms.management.di

import com.koms.app.core.common.KomsAppConfig
import com.koms.app.domain.model.PortalRole
import com.koms.management.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ManagementAppModule {
    @Provides
    @Singleton
    fun provideKomsAppConfig(): KomsAppConfig = KomsAppConfig(
        apiBaseUrl = BuildConfig.API_BASE_URL,
        isDebug = BuildConfig.DEBUG,
        appTitle = "KOMS Management",
        appSubtitle = "Grand Master & Dojo Master Administration\nSign in with your verified management account.",
        allowedRoles = setOf(PortalRole.GRAND_MASTER, PortalRole.MASTER),
        rejectedRoleMessage = "This account does not have Management access. Please use the KOMS Student & Public app.",
    )
}
