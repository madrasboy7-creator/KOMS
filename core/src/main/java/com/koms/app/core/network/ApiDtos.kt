package com.koms.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class BackendErrorEnvelope(
    val success: Boolean? = null,
    val statusCode: Int? = null,
    val error: String? = null,
    val message: String? = null,
    val path: String? = null,
    val timestamp: String? = null,
    val requestId: String? = null,
)

@Serializable
data class LoginRequestDto(
    val identifier: String,
    val password: String,
    val rememberMe: Boolean = true,
)

@Serializable
data class RefreshTokenRequestDto(
    val refreshToken: String,
)

@Serializable
data class ForgotPasswordRequestDto(
    val email: String,
)

@Serializable
data class RoleAssignmentSummaryDto(
    val assignmentId: String,
    val portalRole: String,
    val organisationId: String,
    val organisationName: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val hierarchyRank: Int,
)

@Serializable
data class AuthUserSessionDto(
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val accountCode: String? = null,
    val avatarUrl: String? = null,
    val mustChangePassword: Boolean = false,
    val portalRole: String,
    val organisationId: String,
    val organisationName: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val permissions: List<String> = emptyList(),
    val assignments: List<RoleAssignmentSummaryDto> = emptyList(),
)

@Serializable
data class AuthTokensResponseDto(
    val accessToken: String,
    val refreshToken: String? = null,
    val tokenType: String = "bearer",
    val expiresInSeconds: Long = 3600,
    val expiresAtEpochMs: Long,
    val session: AuthUserSessionDto,
)

@Serializable
data class LogoutResponseDto(
    val success: Boolean,
    val message: String,
)

@Serializable
data class ForgotPasswordResponseDto(
    val success: Boolean,
    val message: String,
)

@Serializable
data class ChangePasswordRequestDto(
    val currentPassword: String,
    val newPassword: String,
)

@Serializable
data class ChangePasswordResponseDto(
    val success: Boolean,
    val message: String,
)

@Serializable
data class PublicCategoryDto(
    val id: String,
    val name: String,
    val code: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val displayOrder: Int = 0,
)

@Serializable
data class PublicKarateStyleDto(
    val id: String,
    val categoryId: String? = null,
    val name: String,
    val code: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val features: List<String> = emptyList(),
    val displayOrder: Int = 0,
)

@Serializable
data class PublicOrganisationDto(
    val id: String,
    val name: String,
    val slug: String,
    val karateStyles: List<PublicKarateStyleDto> = emptyList(),
)

@Serializable
data class PublicDojoSummaryDto(
    val id: String,
    val organisationId: String,
    val organisationName: String,
    val name: String,
    val code: String,
    val address: String? = null,
    val area: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val country: String = "India",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val coverImageUrl: String? = null,
    val logoUrl: String? = null,
    val description: String? = null,
    val categoryId: String? = null,
    val styleNames: List<String> = emptyList(),
    val socialLinks: Map<String, String> = emptyMap(),
    val trainingInfo: String? = null,
    val entryFeeInr: Double? = null,
    val monthlyFeeInr: Double? = null,
    val masterName: String? = null,
    val masterBeltRank: String? = null,
    val masterExperienceYears: Int? = null,
    val approvalStatus: String = "APPROVED",
    val googleMapsUrl: String? = null,
    val classDays: List<String> = emptyList(),
    val contactNumber: String? = null,
    val karateStyles: List<PublicKarateStyleDto> = emptyList(),
)

@Serializable
data class PublicDojoMasterDto(
    val fullName: String,
    val rank: String? = null,
    val experienceYears: Int? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val age: Int? = null,
    val professionalWork: String? = null,
    val avatarUrl: String? = null,
)

@Serializable
data class PublicDojoInstructorDto(
    val id: String,
    val fullName: String,
    val beltRank: String? = null,
    val experienceYears: Int? = null,
    val profileImageUrl: String? = null,
    val isPrimary: Boolean = false,
    val status: String = "ACTIVE",
)

@Serializable
data class PublicEventItemDto(
    val id: String,
    val organisationId: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val title: String,
    val description: String? = null,
    val eventType: String,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val maxParticipants: Int? = null,
    val bannerUrl: String? = null,
    val registrationInfo: String? = null,
    val contactInfo: String? = null,
)

@Serializable
data class PublicDojoDetailDto(
    val id: String,
    val organisationId: String,
    val organisationName: String,
    val name: String,
    val code: String,
    val address: String? = null,
    val area: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val country: String = "India",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val coverImageUrl: String? = null,
    val logoUrl: String? = null,
    val description: String? = null,
    val categoryId: String? = null,
    val styleNames: List<String> = emptyList(),
    val socialLinks: Map<String, String> = emptyMap(),
    val trainingInfo: String? = null,
    val entryFeeInr: Double? = null,
    val monthlyFeeInr: Double? = null,
    val masterName: String? = null,
    val masterBeltRank: String? = null,
    val masterExperienceYears: Int? = null,
    val approvalStatus: String = "APPROVED",
    val googleMapsUrl: String? = null,
    val classDays: List<String> = emptyList(),
    val contactNumber: String? = null,
    val email: String? = null,
    val master: PublicDojoMasterDto? = null,
    val instructors: List<PublicDojoInstructorDto> = emptyList(),
    val karateStyles: List<PublicKarateStyleDto> = emptyList(),
    val upcomingEvents: List<PublicEventItemDto> = emptyList(),
)

@Serializable
data class PublicGalleryItemDto(
    val id: String,
    val organisationId: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val title: String,
    val imageUrl: String,
    val mimeType: String,
    val createdAt: String,
)

@Serializable
data class PublicTournamentCategoryDto(
    val id: String,
    val categoryType: String,
    val kobudoEquipment: String? = null,
    val divisionName: String,
    val ageGroup: String? = null,
    val beltGroup: String? = null,
)

@Serializable
data class PublicTournamentItemDto(
    val id: String,
    val organisationId: String,
    val hostDojoId: String? = null,
    val hostDojoName: String? = null,
    val title: String,
    val description: String? = null,
    val venue: String? = null,
    val tournamentDate: String,
    val status: String,
    val categories: List<PublicTournamentCategoryDto> = emptyList(),
)

@Serializable
data class PublicAnnouncementItemDto(
    val id: String,
    val organisationId: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val title: String,
    val shortDescription: String? = null,
    val body: String,
    val coverImageUrl: String? = null,
    val publishedAt: String,
    val expiresAt: String? = null,
)

@Serializable
data class PublicHomeResponseDto(
    val organisations: List<PublicOrganisationDto> = emptyList(),
    val featuredDojos: List<PublicDojoSummaryDto> = emptyList(),
    val upcomingEvents: List<PublicEventItemDto> = emptyList(),
    val upcomingTournaments: List<PublicTournamentItemDto> = emptyList(),
    val announcements: List<PublicAnnouncementItemDto> = emptyList(),
)

@Serializable
data class PaginatedResponseDto<T>(
    val items: List<T> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false,
)

@Serializable
data class CreateStudentApplicationRequestDto(
    val dojoId: String,
    val applicantName: String,
    val applicantEmail: String,
    val applicantPhone: String,
    val dateOfBirth: String? = null,
    val guardianName: String? = null,
    val previousExperience: String? = null,
    val gender: String? = null,
    val bloodGroup: String? = null,
    val fatherName: String? = null,
    val motherName: String? = null,
    val whatsappNumber: String? = null,
    val alternateNumber: String? = null,
    val address: String? = null,
    val profilePhotoUrl: String? = null,
)

@Serializable
data class CreateTransferRequestDto(
    val targetDojoId: String,
    val reason: String? = null,
)

@Serializable
data class StudentApplicationAcknowledgementDto(
    val applicationId: String,
    val referenceCode: String,
    val organisationId: String,
    val dojoId: String,
    val dojoName: String,
    val applicantName: String,
    val applicantEmail: String,
    val status: String,
    val submittedAt: String,
    val message: String,
)
