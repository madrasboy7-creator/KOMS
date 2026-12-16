package com.koms.app.domain.model

enum class TimeframeFilter(val apiValue: String, val label: String) {
    UPCOMING("upcoming", "Upcoming"),
    PAST("past", "Past"),
    ALL("all", "All"),
}

data class PublicKarateStyle(
    val id: String,
    val name: String,
    val code: String,
    val description: String?,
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
    val city: String?,
    val state: String?,
    val country: String,
    val karateStyles: List<PublicKarateStyle>,
) {
    val formattedLocation: String
        get() = listOfNotNull(city, state, country)
            .filter { it.isNotBlank() }
            .joinToString(", ")
}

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
)

data class PublicDojoDetail(
    val dojo: PublicDojoSummary,
    val upcomingEvents: List<PublicEvent>,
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
