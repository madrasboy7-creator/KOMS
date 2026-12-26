package com.koms.management.navigation

import com.koms.app.domain.model.PortalRole
import kotlinx.serialization.Serializable

/**
 * Role-based navigation contract for the KOMS Management App
 * (Grand Master and Dojo Master only).
 */
sealed interface ManagementRoute {
    @Serializable
    data object Login : ManagementRoute

    @Serializable
    data object MasterPortal : ManagementRoute

    @Serializable
    data object GrandMasterPortal : ManagementRoute

    // Master Portal sub-destinations (Authenticated MASTER with verified dojo assignment)
    @Serializable
    data class MasterApplications(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterApplicationDetail(val dojoId: String, val applicationId: String) : ManagementRoute

    @Serializable
    data class MasterStudents(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterStudentDetail(val dojoId: String, val membershipId: String) : ManagementRoute

    @Serializable
    data class MasterSeniors(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterSeniorPermissions(val dojoId: String, val seniorUserId: String) : ManagementRoute

    @Serializable
    data class MasterAttendance(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterAttendanceSessionDetail(val dojoId: String, val sessionId: String) : ManagementRoute

    @Serializable
    data class MasterGradings(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterAchievementsCertificates(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterFees(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterEvents(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterTournaments(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterTournamentDetail(val dojoId: String, val tournamentId: String) : ManagementRoute

    @Serializable
    data class MasterReports(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterAnnouncements(val dojoId: String) : ManagementRoute

    @Serializable
    data class MasterSettingsAndAudit(val dojoId: String) : ManagementRoute

    // Grand Master Portal sub-destinations (Authenticated GRAND_MASTER only)
    @Serializable
    data object GrandMasterOrganisation : ManagementRoute

    @Serializable
    data object GrandMasterAnalytics : ManagementRoute

    @Serializable
    data object GrandMasterDojos : ManagementRoute

    @Serializable
    data class GrandMasterDojoDetail(val dojoId: String) : ManagementRoute

    @Serializable
    data object GrandMasterMasters : ManagementRoute

    @Serializable
    data object GrandMasterMasterRegister : ManagementRoute

    @Serializable
    data class GrandMasterDojoRegister(val masterUserId: String? = null) : ManagementRoute

    @Serializable
    data object GrandMasterOnboardingHub : ManagementRoute

    @Serializable
    data object GrandMasterOnboardingWizard : ManagementRoute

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
    ) : ManagementRoute

    @Serializable
    data object GrandMasterAnnouncements : ManagementRoute

    @Serializable
    data object GrandMasterAuditLogs : ManagementRoute

    @Serializable
    data object GrandMasterSettings : ManagementRoute

    @Serializable
    data object GrandMasterProfile : ManagementRoute

    @Serializable
    data object GrandMasterCms : ManagementRoute

    @Serializable
    data object GrandMasterEvents : ManagementRoute

    @Serializable
    data object GrandMasterTournaments : ManagementRoute

    @Serializable
    data object GrandMasterGradings : ManagementRoute

    @Serializable
    data object GrandMasterAuthorisations : ManagementRoute

    @Serializable
    data object GrandMasterDojoApprovals : ManagementRoute

    @Serializable
    data object GrandMasterCategoriesStyles : ManagementRoute

    @Serializable
    data object GrandMasterPublicDojos : ManagementRoute

    @Serializable
    data object GrandMasterMasterApprovals : ManagementRoute

    @Serializable
    data class GrandMasterMasterApplicationReview(val authId: String) : ManagementRoute

    @Serializable
    data object GrandMasterApprovedMasters : ManagementRoute
}

object ManagementDestinationResolver {
    fun resolveStartDestination(role: PortalRole): ManagementRoute = when (role) {
        PortalRole.GRAND_MASTER -> ManagementRoute.GrandMasterPortal
        PortalRole.MASTER -> ManagementRoute.MasterPortal
        else -> ManagementRoute.Login
    }
}
