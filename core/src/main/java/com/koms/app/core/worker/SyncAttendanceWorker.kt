package com.koms.app.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.koms.app.core.network.BulkMarkAttendanceRequestDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.MarkAttendanceEntryRequestDto
import com.koms.app.data.local.PendingAttendanceDao
import com.koms.app.data.local.PendingAttendanceSyncEntity
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import retrofit2.HttpException

/**
 * Synchronizes queued offline attendance entries when connectivity returns.
 * Uses stable clientMutationId keys to prevent duplicate submissions even if retried.
 */
@HiltWorker
class SyncAttendanceWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val pendingAttendanceDao: PendingAttendanceDao,
    private val apiService: KomsApiService,
    private val authRepository: AuthRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val authState = authRepository.sessionState.value
        val activeSession = (authState as? SessionState.Authenticated)?.session
            ?: return Result.success()

        val pending = pendingAttendanceDao.getAllPending()
            .filter { it.userId == activeSession.userId }
        if (pending.isEmpty()) return Result.success()

        var shouldRetryTransient = false
        val grouped = pending.groupBy { Triple(it.portalRole, it.dojoId, it.sessionId) }

        for ((key, items) in grouped) {
            val (roleName, dojoId, sessionId) = key
            val request = BulkMarkAttendanceRequestDto(
                entries = items.map { entry ->
                    MarkAttendanceEntryRequestDto(
                        membershipId = entry.membershipId,
                        status = entry.status,
                        notes = entry.notes,
                        clientMutationId = entry.id,
                        clientMarkedAt = entry.clientMarkedAtIso,
                    )
                },
            )
            val ids = items.map { it.id }

            try {
                when (roleName) {
                    PortalRole.MASTER.name -> {
                        if (activeSession.portalRole != PortalRole.MASTER) continue
                        apiService.markMasterAttendance(dojoId, sessionId, request)
                    }
                    PortalRole.SENIOR.name -> {
                        if (activeSession.portalRole != PortalRole.SENIOR) continue
                        apiService.markSeniorAttendance(sessionId, request, dojoId)
                    }
                    else -> continue
                }
                pendingAttendanceDao.deleteByIds(ids)
            } catch (http: HttpException) {
                if (http.code() in 400..499) {
                    pendingAttendanceDao.markAttemptsFailed(
                        ids,
                        PendingAttendanceSyncEntity.STATUS_FAILED,
                        "Rejected (${http.code()}): check permission or session validity",
                    )
                } else {
                    pendingAttendanceDao.markAttemptsFailed(
                        ids,
                        PendingAttendanceSyncEntity.STATUS_PENDING,
                        "Server error (${http.code()}), will retry",
                    )
                    shouldRetryTransient = true
                }
            } catch (err: Exception) {
                pendingAttendanceDao.markAttemptsFailed(
                    ids,
                    PendingAttendanceSyncEntity.STATUS_PENDING,
                    err.message ?: "Offline retry scheduled",
                )
                shouldRetryTransient = true
            }
        }

        return if (shouldRetryTransient) Result.retry() else Result.success()
    }

    companion object {
        const val WORK_NAME = "koms_sync_attendance_worker"
    }
}
