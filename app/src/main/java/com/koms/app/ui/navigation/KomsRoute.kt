package com.koms.app.ui.navigation

import com.koms.app.domain.model.PortalRole
import kotlinx.serialization.Serializable

/**
 * Single role-based navigation contract covering all five official KOMS portals
 * plus Login and Public Portal nested screens.
 */
sealed interface KomsRoute {
    // Five official portal roots
    @Serializable
    data object PublicPortal : KomsRoute

    @Serializable
    data object StudentPortal : KomsRoute

    @Serializable
    data object SeniorPortal : KomsRoute

    // Authentication
    @Serializable
    data object Login : KomsRoute

    // Public Portal sub-destinations
    @Serializable
    data object DojoDirectory : KomsRoute

    @Serializable
    data class DojoDetails(val dojoId: String) : KomsRoute

    @Serializable
    data object PublicEvents : KomsRoute

    @Serializable
    data class EventDetails(val eventId: String) : KomsRoute

    @Serializable
    data class PublicAnnouncements(val selectedId: String? = null) : KomsRoute

    @Serializable
    data object PublicTournaments : KomsRoute

    @Serializable
    data object PublicGallery : KomsRoute

    @Serializable
    data object PublicMore : KomsRoute

    @Serializable
    data class TournamentDetails(val tournamentId: String) : KomsRoute

    @Serializable
    data class StudentRegistration(val dojoId: String? = null) : KomsRoute

    @Serializable
    data class RegistrationConfirmation(
        val referenceCode: String,
        val dojoName: String,
        val applicantName: String,
        val applicantEmail: String,
        val status: String,
        val submittedAtIso: String,
        val message: String,
    ) : KomsRoute

    // Student Portal sub-destinations (Authenticated STUDENT only)
    @Serializable
    data object StudentProfile : KomsRoute

    @Serializable
    data object StudentQrId : KomsRoute

    @Serializable
    data object StudentAttendance : KomsRoute

    @Serializable
    data object StudentGradings : KomsRoute

    @Serializable
    data object StudentAchievements : KomsRoute

    @Serializable
    data object StudentCertificates : KomsRoute

    @Serializable
    data class StudentCertificatePreview(val certificateId: String) : KomsRoute

    @Serializable
    data object StudentFees : KomsRoute

    @Serializable
    data object StudentAnnouncements : KomsRoute

    @Serializable
    data object StudentNotifications : KomsRoute

    @Serializable
    data object StudentEventsTournaments : KomsRoute

    @Serializable
    data object StudentSettings : KomsRoute

    @Serializable
    data class SeniorApplications(val dojoId: String, val canApprove: Boolean) : KomsRoute

    @Serializable
    data class SeniorStudents(val dojoId: String, val canEdit: Boolean = false) : KomsRoute

    @Serializable
    data class SeniorAttendance(
        val dojoId: String,
        val canMark: Boolean,
        val canEdit: Boolean = false,
        val canViewReports: Boolean = false,
    ) : KomsRoute

    @Serializable
    data class SeniorAttendanceSessionDetail(
        val dojoId: String,
        val sessionId: String,
        val canMark: Boolean,
        val canEdit: Boolean = false,
    ) : KomsRoute

    @Serializable
    data class SeniorFees(
        val dojoId: String,
        val canRecord: Boolean,
        val canConfigure: Boolean = false,
    ) : KomsRoute

    @Serializable
    data class SeniorReports(val dojoId: String) : KomsRoute

    @Serializable
    data class SeniorGradings(val dojoId: String, val canRecord: Boolean) : KomsRoute

    @Serializable
    data class SeniorEvents(val dojoId: String) : KomsRoute

    @Serializable
    data class SeniorTournaments(val dojoId: String) : KomsRoute

    @Serializable
    data class SeniorTournamentDetail(val dojoId: String, val tournamentId: String) : KomsRoute

    @Serializable
    data class SeniorAnnouncements(val dojoId: String) : KomsRoute

    @Serializable
    data class SeniorSettings(val dojoId: String) : KomsRoute
}

object PortalDestinationResolver {
    fun resolveStartDestination(role: PortalRole): KomsRoute = when (role) {
        PortalRole.SENIOR -> KomsRoute.SeniorPortal
        PortalRole.STUDENT -> KomsRoute.StudentPortal
        PortalRole.PUBLIC -> KomsRoute.PublicPortal
        PortalRole.GRAND_MASTER, PortalRole.MASTER -> KomsRoute.PublicPortal
    }
}
