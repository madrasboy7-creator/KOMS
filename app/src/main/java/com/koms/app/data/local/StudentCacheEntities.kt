package com.koms.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room offline cache for Student Portal read projections.
 * Never stores authentication tokens, passwords, or signed QR tokens.
 */
@Entity(tableName = "cached_student_snapshots")
data class CachedStudentSnapshotEntity(
    @PrimaryKey val cacheKey: String,
    val userId: String,
    val payloadJson: String,
    val cachedAtEpochMs: Long,
)
