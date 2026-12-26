package com.koms.app.data.repository

import com.koms.app.core.worker.AttendanceSyncScheduler
import com.koms.app.core.worker.WorkScheduler
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.domain.repository.MasterPortalRepository
import com.koms.app.domain.repository.PublicPortalRepository
import com.koms.app.domain.repository.SeniorPortalRepository
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindPublicPortalRepository(impl: PublicPortalRepositoryImpl): PublicPortalRepository

    @Binds
    @Singleton
    abstract fun bindStudentPortalRepository(impl: StudentPortalRepositoryImpl): StudentPortalRepository

    @Binds
    @Singleton
    abstract fun bindMasterPortalRepository(impl: MasterPortalRepositoryImpl): MasterPortalRepository

    @Binds
    @Singleton
    abstract fun bindSeniorPortalRepository(impl: SeniorPortalRepositoryImpl): SeniorPortalRepository

    @Binds
    @Singleton
    abstract fun bindGrandMasterPortalRepository(impl: GrandMasterPortalRepositoryImpl): GrandMasterPortalRepository

    @Binds
    @Singleton
    abstract fun bindAttendanceSyncScheduler(impl: WorkScheduler): AttendanceSyncScheduler
}
