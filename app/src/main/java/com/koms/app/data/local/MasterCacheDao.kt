package com.koms.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface MasterCacheDao {
    @Query("SELECT * FROM cached_master_snapshots WHERE cacheKey = :cacheKey AND userId = :userId AND dojoId = :dojoId LIMIT 1")
    suspend fun getSnapshot(cacheKey: String, userId: String, dojoId: String): CachedMasterSnapshotEntity?

    @Upsert
    suspend fun upsertSnapshot(entity: CachedMasterSnapshotEntity)

    @Query("DELETE FROM cached_master_snapshots WHERE userId != :activeUserId")
    suspend fun clearOtherUsers(activeUserId: String)

    @Query("DELETE FROM cached_master_snapshots")
    suspend fun clearAllMasterSnapshots()
}
