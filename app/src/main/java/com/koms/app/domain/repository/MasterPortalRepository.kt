package com.koms.app.domain.repository

import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.MasterAchievement
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterAuditLogItem
import com.koms.app.domain.model.MasterCertificate
import com.koms.app.domain.model.MasterDashboardData
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterFeesOverview
import com.koms.app.domain.model.MasterGradingOverview
import com.koms.app.domain.model.MasterReportsData
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PermissionCatalogItem
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.TournamentCalculatedResult

interface MasterPortalRepository {
    suspend fun loadDashboard(dojoId: String): Result<MasterDataResult<MasterDashboardData>>

    // Applications
    suspend fun loadApplications(
        dojoId: String,
        status: String? = null,
        from: String? = null,
        to: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<MasterDataResult<PaginatedList<MasterApplication>>>

    suspend fun loadApplicationDetail(dojoId: String, applicationId: String): Result<MasterApplication>
    suspend fun approveApplication(dojoId: String, applicationId: String, reviewNotes: String?): Result<ApplicationDecisionResult>
    suspend fun rejectApplication(dojoId: String, applicationId: String, reason: String): Result<ApplicationDecisionResult>
    suspend fun requestCorrection(dojoId: String, applicationId: String, notes: String): Result<ApplicationDecisionResult>

    // Students
    suspend fun loadStudents(
        dojoId: String,
        query: String? = null,
        status: String? = null,
        beltRankId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<MasterDataResult<PaginatedList<MasterStudentSummary>>>

    suspend fun loadStudentDetail(dojoId: String, membershipId: String): Result<MasterStudentDetail>
    suspend fun updateStudentMembership(
        dojoId: String,
        membershipId: String,
        membershipStatus: String?,
        reason: String?,
        phone: String? = null,
        email: String? = null,
    ): Result<MasterStudentDetail>

    // Seniors & Permissions
    suspend fun loadSeniors(dojoId: String): Result<List<MasterSenior>>
    suspend fun assignSenior(dojoId: String, email: String): Result<MasterSenior>
    suspend fun revokeSenior(dojoId: String, seniorUserId: String): Result<Unit>
    suspend fun loadPermissionCatalog(dojoId: String): Result<List<PermissionCatalogItem>>
    suspend fun updateSeniorPermissions(
        dojoId: String,
        seniorUserId: String,
        permissionCodes: List<String>,
    ): Result<List<String>>

    // Attendance
    suspend fun loadAttendanceSessions(
        dojoId: String,
        page: Int = 1,
        limit: Int = 20,
    ): Result<MasterDataResult<PaginatedList<MasterAttendanceSession>>>

    suspend fun createAttendanceSession(
        dojoId: String,
        sessionTitle: String,
        sessionDate: String,
        startTime: String?,
        endTime: String?,
    ): Result<MasterAttendanceSession>

    suspend fun loadAttendanceSessionDetail(
        dojoId: String,
        sessionId: String,
    ): Result<MasterAttendanceSessionDetail>

    suspend fun markAttendance(
        dojoId: String,
        sessionId: String,
        entries: List<Triple<String, String, String?>>,
    ): Result<MasterAttendanceSessionDetail>

    suspend fun qrCheckIn(
        dojoId: String,
        sessionId: String,
        token: String,
    ): Result<QrCheckInOutcome>

    // Gradings
    suspend fun loadGradings(dojoId: String): Result<MasterDataResult<MasterGradingOverview>>
    suspend fun recordGrading(
        dojoId: String,
        membershipId: String,
        toBeltRankId: String,
        gradingDate: String,
        passed: Boolean,
        remarks: String?,
    ): Result<Unit>

    // Achievements & Certificates
    suspend fun loadAchievements(dojoId: String): Result<List<MasterAchievement>>
    suspend fun awardAchievement(
        dojoId: String,
        membershipId: String,
        title: String,
        category: String?,
        description: String?,
        notes: String?,
    ): Result<Unit>

    suspend fun loadCertificates(dojoId: String): Result<List<MasterCertificate>>
    suspend fun issueCertificate(
        dojoId: String,
        membershipId: String,
        title: String,
        issuedFor: String?,
        issuedDate: String,
    ): Result<String>

    // Manual INR Fees
    suspend fun loadFeeTypes(dojoId: String): Result<List<MasterFeeType>>
    suspend fun createFeeType(
        dojoId: String,
        name: String,
        code: String,
        defaultAmountInr: String,
        billingCycle: String,
    ): Result<MasterFeeType>

    suspend fun loadFeeAssessments(
        dojoId: String,
        page: Int = 1,
        limit: Int = 20,
    ): Result<MasterFeesOverview>

    suspend fun createFeeAssessment(
        dojoId: String,
        membershipId: String,
        feeTypeId: String,
        billingPeriod: String,
        billingPeriodStart: String,
        billingPeriodEnd: String,
        dueDate: String,
        amountDueInr: String,
        notes: String?,
    ): Result<Unit>

    suspend fun recordManualFeePayment(
        dojoId: String,
        assessmentId: String,
        amountReceivedInr: String,
        notes: String?,
        waiveRemaining: Boolean,
    ): Result<Unit>

    suspend fun loadFeeHistory(dojoId: String, assessmentId: String): Result<List<FeeHistoryEntry>>

    // Events & Tournaments
    suspend fun loadEvents(dojoId: String): Result<List<MasterEvent>>
    suspend fun createEvent(
        dojoId: String,
        title: String,
        description: String?,
        eventType: String,
        location: String?,
        startsAt: String,
        endsAt: String,
        isPublic: Boolean,
        maxParticipants: Int?,
    ): Result<Unit>

    suspend fun toggleEventVisibility(dojoId: String, eventId: String, isPublic: Boolean): Result<Unit>
    suspend fun loadEventRegistrations(dojoId: String, eventId: String): Result<List<MasterEventRegistration>>

    suspend fun loadTournaments(dojoId: String): Result<List<MasterTournamentSummary>>
    suspend fun createTournament(
        dojoId: String,
        title: String,
        description: String?,
        venue: String?,
        tournamentDate: String,
        isPublic: Boolean,
    ): Result<Unit>

    suspend fun loadTournamentDetail(dojoId: String, tournamentId: String): Result<MasterTournamentDetail>
    suspend fun addTournamentCategory(
        dojoId: String,
        tournamentId: String,
        categoryType: String,
        kobudoEquipment: String?,
        divisionName: String,
        ageGroup: String?,
        beltGroup: String?,
    ): Result<Unit>

    suspend fun registerTournamentParticipant(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        membershipId: String,
    ): Result<Unit>

    suspend fun assignJudgeSlot(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        judgeUserId: String,
        judgeSlot: Int,
    ): Result<Unit>

    suspend fun submitJudgeScore(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        participantId: String,
        rawScore: Double,
    ): Result<TournamentCalculatedResult?>

    // Reports, Announcements, Settings, Audit
    suspend fun loadReports(dojoId: String, from: String?, to: String?): Result<MasterReportsData>
    suspend fun loadAnnouncements(dojoId: String): Result<List<MasterAnnouncement>>
    suspend fun createAnnouncement(
        dojoId: String,
        title: String,
        body: String,
        isPublic: Boolean,
        targetRole: String? = null,
    ): Result<Unit>

    suspend fun loadDojoSettings(dojoId: String): Result<MasterDojoSettings>
    suspend fun updateDojoSettings(
        dojoId: String,
        address: String?,
        city: String?,
        state: String?,
        timezone: String?,
        attendanceGraceMinutes: Int?,
        allowPublicRegistration: Boolean?,
    ): Result<MasterDojoSettings>

    suspend fun loadAuditLogs(dojoId: String, page: Int = 1, limit: Int = 20): Result<PaginatedList<MasterAuditLogItem>>

    suspend fun clearMasterCache()
}
