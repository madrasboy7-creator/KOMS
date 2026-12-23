package com.koms.app.domain.model

enum class TimeframeFilter(val apiValue: String, val label: String) {
    UPCOMING("upcoming", "Upcoming"),
    PAST("past", "Past"),
    ALL("all", "All"),
}

data class PublicCategory(
    val id: String,
    val name: String,
    val code: String,
    val description: String?,
    val imageUrl: String? = null,
    val displayOrder: Int = 0,
)

data class PublicKarateStyle(
    val id: String,
    val name: String,
    val code: String,
    val description: String?,
    val categoryId: String? = null,
    val imageUrl: String? = null,
    val features: List<String> = emptyList(),
    val displayOrder: Int = 0,
)

data class PublicOrganisation(
    val id: String,
    val name: String,
    val slug: String,
    val karateStyles: List<PublicKarateStyle>,
)

data class PublicDojoSummary(
    val id: String,
    val organisationId: String,
    val organisationName: String,
    val name: String,
    val code: String,
    val address: String?,
    val area: String? = null,
    val city: String?,
    val district: String? = null,
    val state: String?,
    val pinCode: String? = null,
    val country: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val coverImageUrl: String? = null,
    val logoUrl: String? = null,
    val description: String? = null,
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
    val karateStyles: List<PublicKarateStyle>,
) {
    val formattedLocation: String
        get() = listOfNotNull(area, city, state, pinCode)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { listOfNotNull(city, state, country).filter { it.isNotBlank() }.joinToString(", ") }
}

data class PublicDojoMaster(
    val fullName: String,
    val rank: String? = null,
    val experienceYears: Int? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val age: Int? = null,
    val professionalWork: String? = null,
    val avatarUrl: String? = null,
)

data class PublicDojoInstructor(
    val id: String,
    val fullName: String,
    val beltRank: String? = null,
    val experienceYears: Int? = null,
    val profileImageUrl: String? = null,
    val isPrimary: Boolean = false,
    val status: String = "ACTIVE",
)

data class PublicEvent(
    val id: String,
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
)

data class PublicDojoDetail(
    val dojo: PublicDojoSummary,
    val contactNumber: String? = null,
    val email: String? = null,
    val master: PublicDojoMaster? = null,
    val instructors: List<PublicDojoInstructor> = emptyList(),
    val upcomingEvents: List<PublicEvent>,
)

data class PublicGalleryItem(
    val id: String,
    val organisationId: String,
    val dojoId: String?,
    val dojoName: String?,
    val title: String,
    val imageUrl: String,
    val mimeType: String,
    val createdAtIso: String,
)

data class PublicTournamentCategory(
    val id: String,
    val categoryType: String,
    val kobudoEquipment: String?,
    val divisionName: String,
    val ageGroup: String?,
    val beltGroup: String?,
)

data class PublicTournament(
    val id: String,
    val organisationId: String,
    val hostDojoId: String?,
    val hostDojoName: String?,
    val title: String,
    val description: String?,
    val venue: String?,
    val tournamentDateIso: String,
    val status: String,
    val categories: List<PublicTournamentCategory>,
)

data class PublicAnnouncement(
    val id: String,
    val organisationId: String,
    val dojoId: String?,
    val dojoName: String?,
    val title: String,
    val body: String,
    val publishedAtIso: String,
    val expiresAtIso: String?,
    val shortDescription: String? = null,
    val coverImageUrl: String? = null,
)

data class PublicCmsSection(
    val sectionKey: String,
    val sectionType: String,
    val title: String?,
    val sortOrder: Int = 0,
    val config: Map<String, String> = emptyMap(),
)

data class PublicCmsPage(
    val pageKey: String,
    val title: String,
    val subtitle: String? = null,
    val version: Int = 1,
    val config: Map<String, String> = emptyMap(),
    val publishedAtIso: String? = null,
    val sections: List<PublicCmsSection> = emptyList(),
)

data class PublicHomeData(
    val organisations: List<PublicOrganisation>,
    val featuredDojos: List<PublicDojoSummary>,
    val upcomingEvents: List<PublicEvent>,
    val upcomingTournaments: List<PublicTournament>,
    val announcements: List<PublicAnnouncement>,
)

data class PaginatedList<T>(
    val items: List<T>,
    val page: Int,
    val limit: Int,
    val total: Int,
    val hasMore: Boolean,
)

data class PublicDataResult<T>(
    val data: T,
    val isFromCache: Boolean,
    val lastSyncedEpochMs: Long? = null,
)

data class StudentApplicationSubmission(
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

data class StudentApplicationConfirmation(
    val applicationId: String,
    val referenceCode: String,
    val organisationId: String,
    val dojoId: String,
    val dojoName: String,
    val applicantName: String,
    val applicantEmail: String,
    val status: String,
    val submittedAtIso: String,
    val message: String,
)
