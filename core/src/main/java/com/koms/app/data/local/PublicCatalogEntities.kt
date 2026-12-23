package com.koms.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_organisations")
data class CachedOrganisationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slug: String,
    val karateStylesJson: String,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "cached_dojos")
data class CachedDojoEntity(
    @PrimaryKey val id: String,
    val organisationId: String,
    val organisationName: String,
    val name: String,
    val code: String,
    val address: String?,
    val city: String?,
    val state: String?,
    val country: String,
    val karateStylesJson: String,
    val logoUrl: String? = null,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "cached_public_events")
data class CachedPublicEventEntity(
    @PrimaryKey val id: String,
    val organisationId: String,
    val dojoId: String?,
    val dojoName: String?,
    val title: String,
    val description: String?,
    val eventType: String,
    val location: String?,
    val startsAtIso: String,
    val endsAtIso: String,
    val maxParticipants: Int?,
    val bannerUrl: String? = null,
    val registrationInfo: String? = null,
    val contactInfo: String? = null,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "cached_public_tournaments")
data class CachedPublicTournamentEntity(
    @PrimaryKey val id: String,
    val organisationId: String,
    val hostDojoId: String?,
    val hostDojoName: String?,
    val title: String,
    val description: String?,
    val venue: String?,
    val tournamentDateIso: String,
    val status: String,
    val categoriesJson: String,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "cached_public_announcements")
data class CachedPublicAnnouncementEntity(
    @PrimaryKey val id: String,
    val organisationId: String,
    val dojoId: String?,
    val dojoName: String?,
    val title: String,
    val shortDescription: String? = null,
    val body: String,
    val coverImageUrl: String? = null,
    val publishedAtIso: String,
    val expiresAtIso: String?,
    val cachedAtEpochMs: Long,
)

@Entity(tableName = "cached_public_cms_pages")
data class CachedPublicCmsPageEntity(
    @PrimaryKey val pageKey: String,
    val title: String,
    val subtitle: String?,
    val version: Int,
    val configJson: String,
    val publishedAtIso: String?,
    val sectionsJson: String,
    val cachedAtEpochMs: Long,
)
