package com.koms.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room foundation entity tracking local sync metadata without dummy business data.
 */
@Entity(tableName = "app_sync_metadata")
data class AppSyncMetadataEntity(
    @PrimaryKey val key: String,
    val lastSyncedEpochMs: Long,
)
