package com.koms.app.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.koms.app.core.network.KomsApiService
import com.koms.app.data.local.AppSyncMetadataDao
import com.koms.app.data.local.AppSyncMetadataEntity
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * WorkManager worker wired with HiltWorkerFactory.
 * Verifies backend liveness, refreshes offline-readable public catalog data when connected,
 * and records sync metadata timestamp. Never queues or retries personal registration submissions.
 */
@HiltWorker
class SyncHealthWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val apiService: KomsApiService,
    private val syncMetadataDao: AppSyncMetadataDao,
    private val publicPortalRepository: PublicPortalRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            apiService.getHealthLive()
            syncMetadataDao.upsert(
                AppSyncMetadataEntity(
                    key = SYNC_KEY,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                ),
            )
            publicPortalRepository.syncPublicCatalogForOffline()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "koms_sync_health_worker"
        private const val SYNC_KEY = "backend_health_live"
    }
}
