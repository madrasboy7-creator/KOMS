package com.koms.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "pending_attendance_sync",
    indices = [
        Index(value = ["userId", "dojoId", "sessionId", "membershipId"], unique = true),
        Index(value = ["dojoId", "syncStatus"]),
    ],
)
data class PendingAttendanceSyncEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val portalRole: String,
    val dojoId: String,
    val sessionId: String,
    val membershipId: String,
    val studentName: String,
    val status: String,
    val notes: String? = null,
    val clientMarkedAtIso: String,
    val syncStatus: String = STATUS_PENDING,
    val attemptCount: Int = 0,
    val lastError: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_FAILED = "FAILED"
    }
}

@Dao
interface PendingAttendanceDao {
    @Query("SELECT * FROM pending_attendance_sync WHERE userId = :userId AND dojoId = :dojoId ORDER BY createdAtEpochMs ASC")
    fun observePendingForDojo(userId: String, dojoId: String): Flow<List<PendingAttendanceSyncEntity>>

    @Query("SELECT * FROM pending_attendance_sync WHERE userId = :userId AND dojoId = :dojoId AND sessionId = :sessionId")
    fun observePendingForSession(
        userId: String,
        dojoId: String,
        sessionId: String,
    ): Flow<List<PendingAttendanceSyncEntity>>

    @Query("SELECT * FROM pending_attendance_sync ORDER BY createdAtEpochMs ASC")
    suspend fun getAllPending(): List<PendingAttendanceSyncEntity>

    @Query(
        """
        SELECT * FROM pending_attendance_sync
        WHERE userId = :userId AND dojoId = :dojoId AND sessionId = :sessionId AND membershipId = :membershipId
        LIMIT 1
        """,
    )
    suspend fun findBySessionMember(
        userId: String,
        dojoId: String,
        sessionId: String,
        membershipId: String,
    ): PendingAttendanceSyncEntity?

    @Upsert
    suspend fun upsertAll(entries: List<PendingAttendanceSyncEntity>)

    @Query("DELETE FROM pending_attendance_sync WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("UPDATE pending_attendance_sync SET syncStatus = :syncStatus, attemptCount = attemptCount + 1, lastError = :error WHERE id IN (:ids)")
    suspend fun markAttemptsFailed(ids: List<String>, syncStatus: String, error: String?)

    @Query("DELETE FROM pending_attendance_sync WHERE userId = :userId")
    suspend fun clearForUser(userId: String)

    @Query("DELETE FROM pending_attendance_sync")
    suspend fun clearAll()
}
