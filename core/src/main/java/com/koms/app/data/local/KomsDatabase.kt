package com.koms.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppSyncMetadataEntity::class,
        CachedOrganisationEntity::class,
        CachedDojoEntity::class,
        CachedPublicEventEntity::class,
        CachedPublicTournamentEntity::class,
        CachedPublicAnnouncementEntity::class,
        CachedPublicCmsPageEntity::class,
        CachedStudentSnapshotEntity::class,
        CachedMasterSnapshotEntity::class,
        PendingAttendanceSyncEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class KomsDatabase : RoomDatabase() {
    abstract fun appSyncMetadataDao(): AppSyncMetadataDao
    abstract fun publicCatalogDao(): PublicCatalogDao
    abstract fun studentCacheDao(): StudentCacheDao
    abstract fun masterCacheDao(): MasterCacheDao
    abstract fun pendingAttendanceDao(): PendingAttendanceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_organisations` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `slug` TEXT NOT NULL,
                        `karateStylesJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_dojos` (
                        `id` TEXT NOT NULL,
                        `organisationId` TEXT NOT NULL,
                        `organisationName` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `address` TEXT,
                        `city` TEXT,
                        `state` TEXT,
                        `country` TEXT NOT NULL,
                        `karateStylesJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_public_events` (
                        `id` TEXT NOT NULL,
                        `organisationId` TEXT NOT NULL,
                        `dojoId` TEXT,
                        `dojoName` TEXT,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `eventType` TEXT NOT NULL,
                        `location` TEXT,
                        `startsAtIso` TEXT NOT NULL,
                        `endsAtIso` TEXT NOT NULL,
                        `maxParticipants` INTEGER,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_public_tournaments` (
                        `id` TEXT NOT NULL,
                        `organisationId` TEXT NOT NULL,
                        `hostDojoId` TEXT,
                        `hostDojoName` TEXT,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `venue` TEXT,
                        `tournamentDateIso` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `categoriesJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_public_announcements` (
                        `id` TEXT NOT NULL,
                        `organisationId` TEXT NOT NULL,
                        `dojoId` TEXT,
                        `dojoName` TEXT,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `publishedAtIso` TEXT NOT NULL,
                        `expiresAtIso` TEXT,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_student_snapshots` (
                        `cacheKey` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_master_snapshots` (
                        `cacheKey` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `dojoId` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cached_dojos` ADD COLUMN `logoUrl` TEXT")
                db.execSQL("ALTER TABLE `cached_public_events` ADD COLUMN `bannerUrl` TEXT")
                db.execSQL("ALTER TABLE `cached_public_events` ADD COLUMN `registrationInfo` TEXT")
                db.execSQL("ALTER TABLE `cached_public_events` ADD COLUMN `contactInfo` TEXT")
                db.execSQL("ALTER TABLE `cached_public_announcements` ADD COLUMN `shortDescription` TEXT")
                db.execSQL("ALTER TABLE `cached_public_announcements` ADD COLUMN `coverImageUrl` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_public_cms_pages` (
                        `pageKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT,
                        `version` INTEGER NOT NULL,
                        `configJson` TEXT NOT NULL,
                        `publishedAtIso` TEXT,
                        `sectionsJson` TEXT NOT NULL,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`pageKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_attendance_sync` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `portalRole` TEXT NOT NULL,
                        `dojoId` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `membershipId` TEXT NOT NULL,
                        `studentName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT,
                        `clientMarkedAtIso` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `attemptCount` INTEGER NOT NULL,
                        `lastError` TEXT,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_attendance_sync_userId_dojoId_sessionId_membershipId` ON `pending_attendance_sync` (`userId`, `dojoId`, `sessionId`, `membershipId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pending_attendance_sync_dojoId_syncStatus` ON `pending_attendance_sync` (`dojoId`, `syncStatus`)",
                )
            }
        }
    }
}
