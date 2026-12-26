package com.koms.app.domain.repository

import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.AttendanceSessionHistoryEntry
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterAchievement
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterAttendanceReportData
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterAuditLogItem
import com.koms.app.domain.model.MasterCertificate
import com.koms.app.domain.model.MasterDashboardData
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeePaymentItem
import com.koms.app.domain.model.MasterFeePaymentOutcome
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterFeesOverview
import com.koms.app.domain.model.MasterGradingOverview
import com.koms.app.domain.model.MasterReportsData
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.MasterStudentCreatedResult
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentDocument
import com.koms.app.domain.model.MasterStudentFormMetadata
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.MonthlyFeeReportData
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PermissionCatalogItem
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.domain.model.TournamentCalculatedResult
import com.koms.app.domain.model.TrainingBatch
import kotlinx.coroutines.flow.Flow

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

    // Batches & Students
    suspend fun loadTrainingBatches(dojoId: String): Result<List<TrainingBatch>>
    suspend fun createTrainingBatch(
        dojoId: String,
        name: String,
        code: String,
        scheduleSummary: String?,
        startTime: String?,
        endTime: String?,
        instructorName: String?,
        maxCapacity: Int?,
    ): Result<TrainingBatch>

    suspend fun updateTrainingBatch(
        dojoId: String,
        batchId: String,
        name: String?,
        scheduleSummary: String?,
        startTime: String?,
        endTime: String?,
        instructorName: String?,
        maxCapacity: Int?,
        isActive: Boolean?,
    ): Result<TrainingBatch>

    suspend fun loadStudentFormMetadata(dojoId: String): Result<MasterStudentFormMetadata>

    suspend fun loadStudents(
        dojoId: String,
        query: String? = null,
        status: String? = null,
        beltRankId: String? = null,
        batchId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<MasterDataResult<PaginatedList<MasterStudentSummary>>>

    suspend fun createStudent(dojoId: String, input: StudentBiodataInput): Result<MasterStudentCreatedResult>

    suspend fun loadStudentDetail(dojoId: String, membershipId: String): Result<MasterStudentDetail>
    suspend fun updateStudentMembership(
        dojoId: String,
        membershipId: String,
        membershipStatus: String?,
        reason: String?,
        phone: String? = null,
        email: String? = null,
    ): Result<MasterStudentDetail>

    suspend fun updateStudentFullProfile(
        dojoId: String,
        membershipId: String,
        input: StudentBiodataInput,
    ): Result<MasterStudentDetail>

    suspend fun updateStudentStatus(
        dojoId: String,
        membershipId: String,
        status: String,
        reason: String?,
    ): Result<MasterStudentDetail>

    suspend fun addStudentDocument(
        dojoId: String,
        membershipId: String,
        documentType: String,
        title: String,
        mediaObjectId: String?,
        fileUrl: String,
    ): Result<MasterStudentDocument>

    suspend fun deleteStudentDocument(dojoId: String, membershipId: String, documentId: String): Result<Unit>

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
    suspend fun loadAttendanceDashboard(
        dojoId: String,
        date: String? = null,
        batchId: String? = null,
    ): Result<AttendanceDashboardData>

    suspend fun loadAttendanceReport(
        dojoId: String,
        period: String = "MONTHLY",
        from: String? = null,
        to: String? = null,
        batchId: String? = null,
        membershipId: String? = null,
    ): Result<MasterAttendanceReportData>

    suspend fun loadAttendanceSessions(
        dojoId: String,
        date: String? = null,
        from: String? = null,
        to: String? = null,
        batchId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<MasterDataResult<PaginatedList<MasterAttendanceSession>>>

    suspend fun createAttendanceSession(
        dojoId: String,
        sessionTitle: String,
        sessionDate: String,
        startTime: String?,
        endTime: String?,
        trainingBatchId: String? = null,
    ): Result<MasterAttendanceSession>

    suspend fun loadAttendanceSessionDetail(
        dojoId: String,
        sessionId: String,
    ): Result<MasterAttendanceSessionDetail>

    suspend fun loadAttendanceSessionHistory(
        dojoId: String,
        sessionId: String,
    ): Result<List<AttendanceSessionHistoryEntry>>

    suspend fun markAttendance(
        dojoId: String,
        sessionId: String,
        entries: List<Triple<String, String, String?>>,
    ): Result<MasterAttendanceSessionDetail>

    fun observePendingAttendanceForDojo(dojoId: String): Flow<Int>
    suspend fun retryPendingAttendanceSync()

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
        feeCategory: String = "OTHER",
        description: String? = null,
    ): Result<MasterFeeType>

    suspend fun updateFeeType(
        dojoId: String,
        feeTypeId: String,
        name: String?,
        defaultAmountInr: String?,
        billingCycle: String?,
        feeCategory: String?,
        description: String?,
        isActive: Boolean?,
    ): Result<MasterFeeType>

    suspend fun loadFeeAssessments(
        dojoId: String,
        status: String? = null,
        billingPeriod: String? = null,
        membershipId: String? = null,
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
        paymentMethod: String = "CASH",
        paymentDate: String? = null,
        referenceNote: String? = null,
    ): Result<MasterFeePaymentOutcome>

    suspend fun loadFeeHistory(dojoId: String, assessmentId: String): Result<List<FeeHistoryEntry>>
    suspend fun loadFeePayments(
        dojoId: String,
        membershipId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<MasterFeePaymentItem>>

    suspend fun loadFeeReceipt(dojoId: String, receiptId: String): Result<FeeReceiptDetail>
    suspend fun loadMonthlyFeeReport(
        dojoId: String,
        month: String? = null,
        from: String? = null,
        to: String? = null,
    ): Result<MonthlyFeeReportData>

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
