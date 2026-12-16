package com.koms.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AppSyncMetadataEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class KomsDatabase : RoomDatabase() {
    abstract fun appSyncMetadataDao(): AppSyncMetadataDao
}
