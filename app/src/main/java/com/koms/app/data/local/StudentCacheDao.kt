package com.koms.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface StudentCacheDao {
    @Query("SELECT * FROM cached_student_snapshots WHERE cacheKey = :cacheKey AND userId = :userId LIMIT 1")
    suspend fun getSnapshot(cacheKey: String, userId: String): CachedStudentSnapshotEntity?

    @Upsert
    suspend fun upsertSnapshot(entity: CachedStudentSnapshotEntity)

    @Query("DELETE FROM cached_student_snapshots WHERE userId != :activeUserId")
    suspend fun clearOtherUsers(activeUserId: String)

    @Query("DELETE FROM cached_student_snapshots")
    suspend fun clearAllStudentSnapshots()
}
