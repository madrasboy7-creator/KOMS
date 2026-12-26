package com.koms.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides
    @Singleton
    fun provideKomsDatabase(
        @ApplicationContext context: Context,
    ): KomsDatabase = Room.databaseBuilder(
        context,
        KomsDatabase::class.java,
        "koms.db",
    )
        .addMigrations(
            KomsDatabase.MIGRATION_1_2,
            KomsDatabase.MIGRATION_2_3,
            KomsDatabase.MIGRATION_3_4,
            KomsDatabase.MIGRATION_4_5,
            KomsDatabase.MIGRATION_5_6,
        )
        .build()

    @Provides
    fun provideAppSyncMetadataDao(database: KomsDatabase): AppSyncMetadataDao =
        database.appSyncMetadataDao()

    @Provides
    fun providePublicCatalogDao(database: KomsDatabase): PublicCatalogDao =
        database.publicCatalogDao()

    @Provides
    fun provideStudentCacheDao(database: KomsDatabase): StudentCacheDao =
        database.studentCacheDao()

    @Provides
    fun provideMasterCacheDao(database: KomsDatabase): MasterCacheDao =
        database.masterCacheDao()

    @Provides
    fun providePendingAttendanceDao(database: KomsDatabase): PendingAttendanceDao =
        database.pendingAttendanceDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("koms_session_preferences") },
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageBindingsModule {
    @Binds
    @Singleton
    abstract fun bindSessionPreferencesRepository(
        impl: SessionPreferencesDataStore,
    ): SessionPreferencesRepository
}
