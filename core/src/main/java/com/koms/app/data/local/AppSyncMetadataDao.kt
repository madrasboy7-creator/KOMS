package com.koms.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSyncMetadataDao {
    @Query("SELECT * FROM app_sync_metadata WHERE `key` = :key LIMIT 1")
    fun observeByKey(key: String): Flow<AppSyncMetadataEntity?>

    @Upsert
    suspend fun upsert(entity: AppSyncMetadataEntity)

    @Query("DELETE FROM app_sync_metadata")
    suspend fun clearAll()
}
