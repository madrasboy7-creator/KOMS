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
    ],
    version = 5,
    exportSchema = true,
)
abstract class KomsDatabase : RoomDatabase() {
    abstract fun appSyncMetadataDao(): AppSyncMetadataDao
    abstract fun publicCatalogDao(): PublicCatalogDao
    abstract fun studentCacheDao(): StudentCacheDao
    abstract fun masterCacheDao(): MasterCacheDao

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
    }
}
