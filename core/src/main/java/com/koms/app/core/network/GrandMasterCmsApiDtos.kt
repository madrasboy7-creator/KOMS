package com.koms.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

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
    val draftConfig: Map<String, JsonElement> = emptyMap(),
    val sections: List<CmsSectionInputRequestDto> = emptyList(),
)

@Serializable
data class CmsSectionInputRequestDto(
    val sectionKey: String,
    val sectionType: String,
    val title: String? = null,
    val sortOrder: Int = 0,
    val isVisible: Boolean = true,
    val config: Map<String, JsonElement> = emptyMap(),
)

@Serializable
data class GmCmsSummaryDto(
    val publishedPages: Int = 0,
    val draftPages: Int = 0,
    val publishedSections: Int = 0,
    val draftSections: Int = 0,
    val activeAnnouncements: Int = 0,
    val upcomingEvents: Int = 0,
    val lastUpdated: String? = null,
    val lastPublishedAt: String? = null,
    val lastPublishedBy: String? = null,
)

@Serializable
data class GmUnpublishCmsResponseDto(
    val pageKey: String,
    val status: String,
    val cacheInvalidated: Boolean = true,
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
    val publicUrl: String? = null,
    val createdAt: String,
)

@Serializable
data class MediaPreviewUrlDto(
    val mediaId: String,
    val previewUrl: String? = null,
    val visibility: String = "PUBLIC",
)

@Serializable
data class ReplaceMediaRequestDto(
    val objectPath: String,
    val mimeType: String,
    val byteSize: Int,
)

@Serializable
data class MediaSignedUploadRequestDto(
    val bucketName: String,
    val objectPath: String,
    val mimeType: String,
    val byteSize: Int,
    val visibility: String = "PUBLIC",
    val dojoId: String? = null,
)

@Serializable
data class MediaSignedUploadResponseDto(
    val mediaId: String,
    val bucketName: String,
    val objectPath: String,
    val visibility: String,
    val signedUploadUrl: String? = null,
    val publicUrl: String? = null,
    val storageConfigured: Boolean = false,
)

@Serializable
data class DeleteResultDto(
    val deleted: Boolean = false,
    val archived: Boolean = false,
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
    val bannerUrl: String? = null,
    val registrationInfo: String? = null,
    val contactInfo: String? = null,
    val status: String = "PUBLISHED",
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
    val bannerUrl: String? = null,
    val registrationInfo: String? = null,
    val contactInfo: String? = null,
    val status: String = "PUBLISHED",
    val sendNotification: Boolean = false,
    val targetRoles: List<String> = emptyList(),
)

@Serializable
data class UpdateGmEventRequestDto(
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val isPublic: Boolean? = null,
    val bannerUrl: String? = null,
    val registrationInfo: String? = null,
    val contactInfo: String? = null,
    val status: String? = null,
    val sendNotification: Boolean = false,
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

@Serializable
data class GmTournamentCandidateItemDto(
    val id: String,
    val tournamentId: String,
    val categoryId: String,
    val divisionName: String,
    val categoryType: String,
    val dojoId: String,
    val dojoName: String,
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val beltName: String = "White Belt",
    val status: String = "REGISTERED",
    val seedNumber: Int? = null,
    val createdAt: String = "",
)

@Serializable
data class GmTournamentCandidatesListDto(
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val items: List<GmTournamentCandidateItemDto> = emptyList(),
)

@Serializable
data class TournamentCandidateDecisionRequestDto(
    val decision: String,
    val remarks: String? = null,
)

@Serializable
data class TournamentCandidateDecisionResponseDto(
    val id: String,
    val status: String,
    val decision: String,
)

@Serializable
data class GmGradingEventItemDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val dojoName: String = "All Dojos",
    val startsAt: String,
    val endsAt: String,
    val isPublic: Boolean = false,
    val registrationsCount: Int = 0,
)

@Serializable
data class GmGradingRecordItemDto(
    val id: String,
    val dojoId: String,
    val dojoName: String,
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val fromBeltName: String = "Unranked",
    val toBeltId: String,
    val toBeltName: String,
    val isPromoted: Boolean = false,
    val passed: Boolean = false,
    val assessedByName: String = "",
    val gradingDate: String = "",
    val remarks: String? = null,
)

@Serializable
data class GmGradingsOverviewDto(
    val gradingEvents: List<GmGradingEventItemDto> = emptyList(),
    val gradingRecords: List<GmGradingRecordItemDto> = emptyList(),
)

@Serializable
data class CreateGmGradingEventRequestDto(
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isPublic: Boolean = false,
    val sendNotification: Boolean = true,
)

@Serializable
data class GmGradingEventCreatedDto(
    val id: String,
    val title: String,
    val startsAt: String,
    val notificationSummary: GmNotificationSummaryDto? = null,
)

@Serializable
data class ApproveGradingProgressionRequestDto(
    val approve: Boolean,
    val remarks: String? = null,
)

@Serializable
data class ApproveGradingProgressionResponseDto(
    val id: String,
    val passed: Boolean,
    val toBeltName: String,
    val studentName: String,
)

@Serializable
data class GmCategoryDto(
    val id: String,
    val name: String,
    val code: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val status: String = "PUBLISHED",
    val displayOrder: Int = 0,
    val stylesCount: Int = 0,
    val dojosCount: Int = 0,
    val updatedAt: String = "",
)

@Serializable
data class GmCategoriesListDto(
    val items: List<GmCategoryDto> = emptyList(),
)

@Serializable
data class CreateGmCategoryRequestDto(
    val name: String,
    val code: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val status: String = "PUBLISHED",
    val displayOrder: Int = 0,
)

@Serializable
data class UpdateGmCategoryRequestDto(
    val name: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val status: String? = null,
    val displayOrder: Int? = null,
)

@Serializable
data class GmStyleDto(
    val id: String,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val name: String,
    val code: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val features: List<String> = emptyList(),
    val status: String = "PUBLISHED",
    val displayOrder: Int = 0,
    val isActive: Boolean = true,
    val beltRanksCount: Int = 0,
    val updatedAt: String = "",
)

@Serializable
data class GmStylesListDto(
    val items: List<GmStyleDto> = emptyList(),
)

@Serializable
data class CreateGmStyleRequestDto(
    val name: String,
    val code: String? = null,
    val categoryId: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val features: List<String> = emptyList(),
    val status: String = "PUBLISHED",
    val displayOrder: Int = 0,
)

@Serializable
data class UpdateGmStyleRequestDto(
    val name: String? = null,
    val categoryId: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val features: List<String>? = null,
    val status: String? = null,
    val displayOrder: Int? = null,
)

@Serializable
data class UpdatePublishStatusRequestDto(
    val status: String,
)

@Serializable
data class GmPublicDojoInfoDto(
    val id: String,
    val name: String,
    val code: String,
    val logoUrl: String? = null,
    val coverImageUrl: String? = null,
    val description: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val styleNames: List<String> = emptyList(),
    val area: String? = null,
    val city: String? = null,
    val state: String? = null,
    val contactNumber: String? = null,
    val email: String? = null,
    val socialLinks: Map<String, String> = emptyMap(),
    val isPublic: Boolean = true,
    val isActive: Boolean = true,
    val updatedAt: String = "",
)

@Serializable
data class GmPublicDojosListDto(
    val items: List<GmPublicDojoInfoDto> = emptyList(),
)

@Serializable
data class UpdateGmPublicDojoRequestDto(
    val name: String? = null,
    val logoUrl: String? = null,
    val coverImageUrl: String? = null,
    val description: String? = null,
    val categoryId: String? = null,
    val styleNames: List<String>? = null,
    val area: String? = null,
    val city: String? = null,
    val state: String? = null,
    val contactNumber: String? = null,
    val email: String? = null,
    val socialLinks: Map<String, String>? = null,
    val isPublic: Boolean? = null,
)
