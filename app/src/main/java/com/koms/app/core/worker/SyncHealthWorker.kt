package com.koms.app.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.koms.app.core.network.KomsApiService
import com.koms.app.data.local.AppSyncMetadataDao
import com.koms.app.data.local.AppSyncMetadataEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * WorkManager foundation worker wired with HiltWorkerFactory.
 * Verifies backend liveness and records sync metadata timestamp.
 */
@HiltWorker
class SyncHealthWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val apiService: KomsApiService,
    private val syncMetadataDao: AppSyncMetadataDao,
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
