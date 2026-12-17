package com.koms.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room offline cache for Master Portal dojo-scoped read projections.
 * Partitioned strictly by (userId, dojoId) to prevent cross-dojo data leakage.
 */
@Entity(tableName = "cached_master_snapshots")
data class CachedMasterSnapshotEntity(
    @PrimaryKey val cacheKey: String,
    val userId: String,
    val dojoId: String,
    val payloadJson: String,
    val cachedAtEpochMs: Long,
)
