package com.koms.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

@Dao
interface PublicCatalogDao {

    @Query("SELECT * FROM cached_organisations ORDER BY name ASC")
    suspend fun getOrganisations(): List<CachedOrganisationEntity>

    @Upsert
    suspend fun upsertOrganisations(items: List<CachedOrganisationEntity>)

    @Query("DELETE FROM cached_organisations")
    suspend fun clearOrganisations()

    @Transaction
    suspend fun replaceOrganisations(items: List<CachedOrganisationEntity>) {
        clearOrganisations()
        if (items.isNotEmpty()) {
            upsertOrganisations(items)
        }
    }

    @Query("SELECT * FROM cached_dojos ORDER BY name ASC")
    suspend fun getAllDojos(): List<CachedDojoEntity>

    @Query("SELECT * FROM cached_dojos WHERE id = :dojoId LIMIT 1")
    suspend fun getDojoById(dojoId: String): CachedDojoEntity?

    @Upsert
    suspend fun upsertDojos(items: List<CachedDojoEntity>)

    @Query("DELETE FROM cached_dojos")
    suspend fun clearDojos()

    @Transaction
    suspend fun replaceDojos(items: List<CachedDojoEntity>) {
        clearDojos()
        if (items.isNotEmpty()) {
            upsertDojos(items)
        }
    }

    @Query("SELECT * FROM cached_public_events ORDER BY startsAtIso ASC")
    suspend fun getAllEvents(): List<CachedPublicEventEntity>

    @Query("SELECT * FROM cached_public_events WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: String): CachedPublicEventEntity?

    @Query("SELECT * FROM cached_public_events WHERE dojoId = :dojoId ORDER BY startsAtIso ASC")
    suspend fun getEventsByDojoId(dojoId: String): List<CachedPublicEventEntity>

    @Upsert
    suspend fun upsertEvents(items: List<CachedPublicEventEntity>)

    @Query("DELETE FROM cached_public_events")
    suspend fun clearEvents()

    @Transaction
    suspend fun replaceEvents(items: List<CachedPublicEventEntity>) {
        clearEvents()
        if (items.isNotEmpty()) {
            upsertEvents(items)
        }
    }

    @Query("SELECT * FROM cached_public_tournaments ORDER BY tournamentDateIso ASC")
    suspend fun getAllTournaments(): List<CachedPublicTournamentEntity>

    @Query("SELECT * FROM cached_public_tournaments WHERE id = :tournamentId LIMIT 1")
    suspend fun getTournamentById(tournamentId: String): CachedPublicTournamentEntity?

    @Upsert
    suspend fun upsertTournaments(items: List<CachedPublicTournamentEntity>)

    @Query("DELETE FROM cached_public_tournaments")
    suspend fun clearTournaments()

    @Transaction
    suspend fun replaceTournaments(items: List<CachedPublicTournamentEntity>) {
        clearTournaments()
        if (items.isNotEmpty()) {
            upsertTournaments(items)
        }
    }

    @Query("SELECT * FROM cached_public_announcements ORDER BY publishedAtIso DESC")
    suspend fun getAllAnnouncements(): List<CachedPublicAnnouncementEntity>

    @Upsert
    suspend fun upsertAnnouncements(items: List<CachedPublicAnnouncementEntity>)

    @Query("DELETE FROM cached_public_announcements")
    suspend fun clearAnnouncements()

    @Transaction
    suspend fun replaceAnnouncements(items: List<CachedPublicAnnouncementEntity>) {
        clearAnnouncements()
        if (items.isNotEmpty()) {
            upsertAnnouncements(items)
        }
    }

    @Query("SELECT * FROM cached_public_cms_pages ORDER BY pageKey ASC")
    suspend fun getAllCmsPages(): List<CachedPublicCmsPageEntity>

    @Upsert
    suspend fun upsertCmsPages(items: List<CachedPublicCmsPageEntity>)

    @Query("DELETE FROM cached_public_cms_pages")
    suspend fun clearCmsPages()

    @Transaction
    suspend fun replaceCmsPages(items: List<CachedPublicCmsPageEntity>) {
        clearCmsPages()
        if (items.isNotEmpty()) {
            upsertCmsPages(items)
        }
    }
}
