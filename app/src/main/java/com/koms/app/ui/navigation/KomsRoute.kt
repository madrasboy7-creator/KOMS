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

    // Master Portal sub-destinations (Authenticated MASTER with verified dojo assignment)
    @Serializable
    data class MasterApplications(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterApplicationDetail(val dojoId: String, val applicationId: String) : KomsRoute

    @Serializable
    data class MasterStudents(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterStudentDetail(val dojoId: String, val membershipId: String) : KomsRoute

    @Serializable
    data class MasterSeniors(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterSeniorPermissions(val dojoId: String, val seniorUserId: String) : KomsRoute

    @Serializable
    data class MasterAttendance(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterAttendanceSessionDetail(val dojoId: String, val sessionId: String) : KomsRoute

    @Serializable
    data class MasterGradings(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterAchievementsCertificates(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterFees(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterEvents(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterTournaments(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterTournamentDetail(val dojoId: String, val tournamentId: String) : KomsRoute

    @Serializable
    data class MasterReports(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterAnnouncements(val dojoId: String) : KomsRoute

    @Serializable
    data class MasterSettingsAndAudit(val dojoId: String) : KomsRoute

    @Serializable
    data class SeniorApplications(val dojoId: String, val canApprove: Boolean) : KomsRoute

    @Serializable
    data class SeniorStudents(val dojoId: String) : KomsRoute

    @Serializable
    data class SeniorAttendance(val dojoId: String, val canMark: Boolean) : KomsRoute

    @Serializable
    data class SeniorAttendanceSessionDetail(val dojoId: String, val sessionId: String, val canMark: Boolean) : KomsRoute

    @Serializable
    data class SeniorFees(val dojoId: String, val canRecord: Boolean) : KomsRoute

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

    // Grand Master Portal sub-destinations (Authenticated GRAND_MASTER only)
    @Serializable
    data object GrandMasterOrganisation : KomsRoute

    @Serializable
    data object GrandMasterDojos : KomsRoute

    @Serializable
    data class GrandMasterDojoDetail(val dojoId: String) : KomsRoute

    @Serializable
    data object GrandMasterMasters : KomsRoute

    @Serializable
    data object GrandMasterMasterRegister : KomsRoute

    @Serializable
    data class GrandMasterDojoRegister(val masterUserId: String? = null) : KomsRoute

    @Serializable
    data object GrandMasterOnboardingHub : KomsRoute

    @Serializable
    data object GrandMasterOnboardingWizard : KomsRoute

    @Serializable
    data class GrandMasterMasterDetail(
        val userId: String,
        val masterCode: String,
        val fullName: String,
        val email: String,
        val phone: String? = null,
        val beltRank: String? = null,
        val experienceYears: Int? = null,
        val age: Int? = null,
        val professionalWork: String? = null,
        val trainedUnder: String? = null,
        val achievements: String? = null,
        val approvalStatus: String = "PENDING",
        val accountActive: Boolean = true,
        val dojoId: String? = null,
        val dojoName: String? = null,
        val candidateCount: Int = 0,
    ) : KomsRoute

    @Serializable
    data object GrandMasterAnalytics : KomsRoute

    @Serializable
    data object GrandMasterAnnouncements : KomsRoute

    @Serializable
    data object GrandMasterAuditLogs : KomsRoute

    @Serializable
    data object GrandMasterSettings : KomsRoute

    @Serializable
    data object GrandMasterProfile : KomsRoute

    @Serializable
    data object GrandMasterCms : KomsRoute

    @Serializable
    data object GrandMasterEvents : KomsRoute

    @Serializable
    data object GrandMasterTournaments : KomsRoute

    @Serializable
    data object GrandMasterGradings : KomsRoute

    @Serializable
    data object GrandMasterAuthorisations : KomsRoute

    @Serializable
    data object GrandMasterDojoApprovals : KomsRoute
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
