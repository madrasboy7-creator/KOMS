package com.koms.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class CmsSectionDto(
    val id: String? = null,
    val sectionKey: String,
    val sectionType: String,
    val title: String? = null,
    val sortOrder: Int = 0,
    val isVisible: Boolean = true,
    val config: Map<String, JsonElement> = emptyMap(),
)

@Serializable
data class CmsPageSummaryDto(
    val id: String,
    val pageKey: String,
    val title: String,
    val subtitle: String? = null,
    val status: String = "DRAFT",
    val version: Int = 1,
    val sectionCount: Int = 0,
    val publishedAt: String? = null,
    val updatedByName: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class CmsPagesListDto(
    val availablePageKeys: List<String> = emptyList(),
    val items: List<CmsPageSummaryDto> = emptyList(),
)

@Serializable
data class CmsPageDetailDto(
    val id: String? = null,
    val exists: Boolean = false,
    val pageKey: String,
    val title: String,
    val subtitle: String? = null,
    val status: String = "DRAFT",
    val version: Int = 0,
    val draftConfig: Map<String, JsonElement> = emptyMap(),
    val publishedConfig: Map<String, JsonElement>? = null,
    val publishedAt: String? = null,
    val updatedAt: String? = null,
    val sections: List<CmsSectionDto> = emptyList(),
)

@Serializable
data class SaveCmsDraftRequestDto(
    val title: String,
    val subtitle: String? = null,
    val draftConfig: Map<String, String> = emptyMap(),
    val sections: List<CmsSectionInputRequestDto> = emptyList(),
)

@Serializable
data class CmsSectionInputRequestDto(
    val sectionKey: String,
    val sectionType: String,
    val title: String? = null,
    val sortOrder: Int = 0,
    val isVisible: Boolean = true,
    val config: Map<String, String> = emptyMap(),
)

@Serializable
data class PublishCmsPageRequestDto(
    val changeNote: String? = null,
)

@Serializable
data class PublishCmsPageResponseDto(
    val pageKey: String,
    val status: String,
    val version: Int,
    val publishedAt: String,
    val cacheInvalidated: Boolean = true,
)

@Serializable
data class CmsRevisionItemDto(
    val id: String,
    val version: Int,
    val changeNote: String? = null,
    val createdByName: String? = null,
    val createdAt: String,
)

@Serializable
data class CmsRevisionsListDto(
    val items: List<CmsRevisionItemDto> = emptyList(),
)

@Serializable
data class GmMediaItemDto(
    val id: String,
    val bucketName: String,
    val objectPath: String,
    val mimeType: String,
    val byteSize: Long = 0,
    val visibility: String = "PUBLIC",
    val dojoId: String? = null,
    val createdAt: String,
)

@Serializable
data class GmMediaListDto(
    val items: List<GmMediaItemDto> = emptyList(),
)

@Serializable
data class RegisterGmMediaRequestDto(
    val bucketName: String,
    val objectPath: String,
    val mimeType: String,
    val byteSize: Int = 0,
    val visibility: String = "PUBLIC",
)

@Serializable
data class GmEventItemDto(
    val id: String,
    val dojoId: String? = null,
    val dojoName: String = "Organisation-wide",
    val title: String,
    val description: String? = null,
    val eventType: String,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isPublic: Boolean = true,
    val maxParticipants: Int? = null,
)

@Serializable
data class GmEventsListDto(
    val items: List<GmEventItemDto> = emptyList(),
)

@Serializable
data class GmNotificationSummaryDto(
    val recipientCount: Int = 0,
    val outboxQueued: Int = 0,
    val pushDeliveryStatus: String = "OUTBOX_QUEUED_FCM_NOT_CONFIGURED",
)

@Serializable
data class CreateGmEventRequestDto(
    val title: String,
    val description: String? = null,
    val eventType: String,
    val location: String? = null,
    val dojoId: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isPublic: Boolean = true,
    val sendNotification: Boolean = false,
    val targetRoles: List<String> = emptyList(),
)

@Serializable
data class GmEventCreatedDto(
    val id: String,
    val title: String,
    val isPublic: Boolean = true,
    val startsAt: String,
    val endsAt: String,
    val notificationSummary: GmNotificationSummaryDto? = null,
)

@Serializable
data class GmTournamentCategoryItemDto(
    val id: String,
    val categoryType: String,
    val kobudoEquipment: String? = null,
    val divisionName: String,
    val ageGroup: String? = null,
    val beltGroup: String? = null,
    val participantCount: Int = 0,
    val judgeCount: Int = 0,
)

@Serializable
data class GmTournamentItemDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val venue: String? = null,
    val hostDojoId: String? = null,
    val hostDojoName: String = "Organisation",
    val tournamentDate: String,
    val isPublic: Boolean = true,
    val status: String = "SCHEDULED",
    val categories: List<GmTournamentCategoryItemDto> = emptyList(),
)

@Serializable
data class GmTournamentsListDto(
    val items: List<GmTournamentItemDto> = emptyList(),
)

@Serializable
data class CreateGmTournamentRequestDto(
    val title: String,
    val description: String? = null,
    val venue: String? = null,
    val tournamentDate: String,
    val isPublic: Boolean = true,
    val status: String = "SCHEDULED",
    val sendNotification: Boolean = false,
    val targetRoles: List<String> = emptyList(),
)

@Serializable
data class GmTournamentCreatedDto(
    val id: String,
    val title: String,
    val status: String,
    val tournamentDate: String,
    val notificationSummary: GmNotificationSummaryDto? = null,
)

@Serializable
data class AddGmTournamentCategoryRequestDto(
    val categoryType: String,
    val kobudoEquipment: String? = null,
    val divisionName: String,
    val ageGroup: String? = null,
    val beltGroup: String? = null,
)

@Serializable
data class PublicPublishedCmsPageDto(
    val pageKey: String,
    val title: String,
    val subtitle: String? = null,
    val version: Int = 1,
    val config: Map<String, JsonElement> = emptyMap(),
    val publishedAt: String? = null,
    val sections: List<CmsSectionDto> = emptyList(),
)

@Serializable
data class PublicPublishedCmsResponseDto(
    val pages: List<PublicPublishedCmsPageDto> = emptyList(),
)
