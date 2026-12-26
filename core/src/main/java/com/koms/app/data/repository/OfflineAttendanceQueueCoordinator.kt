package com.koms.app.data.repository

import com.koms.app.core.network.MarkAttendanceEntryRequestDto
import com.koms.app.core.worker.AttendanceSyncScheduler
import com.koms.app.data.local.PendingAttendanceDao
import com.koms.app.data.local.PendingAttendanceSyncEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates immediate submission of attendance marks with idempotent Room offline queueing
 * + WorkManager retry whenever the device is offline or transient server connectivity fails.
 */
@Singleton
class OfflineAttendanceQueueCoordinator @Inject constructor(
    private val pendingAttendanceDao: PendingAttendanceDao,
    private val workScheduler: AttendanceSyncScheduler,
) {
    fun buildRequestEntries(
        entries: List<Triple<String, String, String?>>,
        clientMarkedAtIso: String = Instant.now().toString(),
    ): List<MarkAttendanceEntryRequestDto> = entries.map { (membershipId, status, notes) ->
        MarkAttendanceEntryRequestDto(
            membershipId = membershipId,
            status = status,
            notes = notes,
            clientMutationId = UUID.randomUUID().toString(),
            clientMarkedAt = clientMarkedAtIso,
        )
    }

    fun shouldQueueOffline(throwable: Throwable): Boolean {
        if (throwable is HttpException && throwable.code() in 400..499) {
            return false
        }
        return true
    }

    suspend fun queueEntries(
        userId: String,
        portalRole: String,
        dojoId: String,
        sessionId: String,
        studentNamesByMembershipId: Map<String, String>,
        requestEntries: List<MarkAttendanceEntryRequestDto>,
    ) {
        val entities = requestEntries.map { req ->
            PendingAttendanceSyncEntity(
                id = req.clientMutationId ?: UUID.randomUUID().toString(),
                userId = userId,
                portalRole = portalRole,
                dojoId = dojoId,
                sessionId = sessionId,
                membershipId = req.membershipId,
                studentName = studentNamesByMembershipId[req.membershipId] ?: "Student",
                status = req.status,
                notes = req.notes,
                clientMarkedAtIso = req.clientMarkedAt ?: Instant.now().toString(),
                syncStatus = PendingAttendanceSyncEntity.STATUS_PENDING,
            )
        }
        pendingAttendanceDao.upsertAll(entities)
        workScheduler.enqueueAttendanceSync()
    }

    suspend fun pendingMapForSession(
        userId: String,
        dojoId: String,
        sessionId: String,
    ): Map<String, Pair<String, String?>> {
        val list = pendingAttendanceDao.observePendingForSession(userId, dojoId, sessionId).first()
        return list.associate { it.membershipId to (it.status to it.notes) }
    }

    fun observePendingCountForDojo(userId: String, dojoId: String): Flow<Int> =
        pendingAttendanceDao.observePendingForDojo(userId, dojoId).map { it.size }

    fun triggerSyncNow() {
        workScheduler.enqueueAttendanceSync()
    }

    suspend fun clearAllQueued() {
        pendingAttendanceDao.clearAll()
    }
}
