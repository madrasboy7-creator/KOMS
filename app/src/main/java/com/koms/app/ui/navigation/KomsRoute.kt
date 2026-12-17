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

    @Serializable
    data object MasterPortal : KomsRoute

    @Serializable
    data object GrandMasterPortal : KomsRoute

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
    data object PublicTournaments : KomsRoute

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
}

object PortalDestinationResolver {
    fun resolveStartDestination(role: PortalRole): KomsRoute = when (role) {
        PortalRole.GRAND_MASTER -> KomsRoute.GrandMasterPortal
        PortalRole.MASTER -> KomsRoute.MasterPortal
        PortalRole.SENIOR -> KomsRoute.SeniorPortal
        PortalRole.STUDENT -> KomsRoute.StudentPortal
        PortalRole.PUBLIC -> KomsRoute.PublicPortal
    }
}
