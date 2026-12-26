package com.koms.app.domain.repository

import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterAttendanceReportData
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeePaymentItem
import com.koms.app.domain.model.MasterFeePaymentOutcome
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.SeniorDashboardData
import com.koms.app.domain.model.SeniorFeesOverview
import com.koms.app.domain.model.SeniorGradingsOverview
import com.koms.app.domain.model.SeniorStudentDetail
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.domain.model.TournamentCalculatedResult
import com.koms.app.domain.model.TrainingBatch

interface SeniorPortalRepository {
    suspend fun loadDashboard(dojoId: String? = null): Result<SeniorDashboardData>

    suspend fun loadApplications(
        dojoId: String? = null,
        status: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<MasterApplication>>

    suspend fun approveApplication(
        dojoId: String? = null,
        applicationId: String,
        reviewNotes: String? = null,
    ): Result<ApplicationDecisionResult>

    suspend fun requestCorrection(
        dojoId: String? = null,
        applicationId: String,
        notes: String,
    ): Result<ApplicationDecisionResult>

    suspend fun rejectApplication(
        dojoId: String? = null,
        applicationId: String,
        reason: String,
    ): Result<ApplicationDecisionResult>

    suspend fun loadBatches(dojoId: String? = null): Result<List<TrainingBatch>>

    suspend fun loadStudents(
        dojoId: String? = null,
        query: String? = null,
        status: String? = null,
        beltRankId: String? = null,
        batchId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<MasterStudentSummary>>

    suspend fun loadStudentDetail(
        dojoId: String? = null,
        membershipId: String,
    ): Result<MasterStudentDetail>

    suspend fun updateStudentBiodata(
        dojoId: String? = null,
        membershipId: String,
        input: StudentBiodataInput,
    ): Result<MasterStudentDetail>

    suspend fun loadAttendanceDashboard(
        dojoId: String? = null,
        date: String? = null,
        batchId: String? = null,
    ): Result<AttendanceDashboardData>

    suspend fun loadAttendanceReport(
        dojoId: String? = null,
        period: String = "MONTHLY",
        from: String? = null,
        to: String? = null,
        batchId: String? = null,
    ): Result<MasterAttendanceReportData>

    suspend fun loadAttendanceSessions(
        dojoId: String? = null,
        date: String? = null,
        batchId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<MasterAttendanceSession>>

    suspend fun createAttendanceSession(
        dojoId: String? = null,
        sessionTitle: String,
        sessionDate: String,
        startTime: String? = null,
        endTime: String? = null,
        trainingBatchId: String? = null,
    ): Result<MasterAttendanceSession>

    suspend fun loadAttendanceSessionDetail(
        dojoId: String? = null,
        sessionId: String,
    ): Result<MasterAttendanceSessionDetail>

    suspend fun markAttendance(
        dojoId: String? = null,
        sessionId: String,
        entries: List<Pair<String, String>>,
    ): Result<Unit>

    suspend fun submitQrCheckIn(
        dojoId: String? = null,
        sessionId: String,
        token: String,
    ): Result<QrCheckInOutcome>

    suspend fun loadFeeTypes(dojoId: String? = null): Result<List<MasterFeeType>>

    suspend fun createFeeType(
        dojoId: String? = null,
        name: String,
        code: String,
        defaultAmountInr: String,
        billingCycle: String,
        feeCategory: String = "OTHER",
        description: String? = null,
    ): Result<MasterFeeType>

    suspend fun loadFeeAssessments(
        dojoId: String? = null,
        status: String? = null,
        billingPeriod: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<SeniorFeesOverview>

    suspend fun loadFeePayments(
        dojoId: String? = null,
        membershipId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<MasterFeePaymentItem>>

    suspend fun loadFeeReceipt(
        dojoId: String? = null,
        receiptId: String,
    ): Result<FeeReceiptDetail>

    suspend fun createFeeAssessment(
        dojoId: String? = null,
        membershipId: String,
        feeTypeId: String,
        billingPeriod: String,
        billingPeriodStart: String,
        billingPeriodEnd: String,
        dueDate: String,
        amountDueInr: String,
        notes: String? = null,
    ): Result<String>

    suspend fun recordManualFeePayment(
        dojoId: String? = null,
        assessmentId: String,
        amountReceivedInr: String,
        notes: String? = null,
        waiveRemaining: Boolean = false,
        paymentMethod: String = "CASH",
        paymentDate: String? = null,
        referenceNote: String? = null,
    ): Result<MasterFeePaymentOutcome>

    suspend fun loadGradings(dojoId: String? = null): Result<SeniorGradingsOverview>

    suspend fun recordGrading(
        dojoId: String? = null,
        membershipId: String,
        toBeltRankId: String,
        gradingDate: String,
        passed: Boolean,
        remarks: String? = null,
    ): Result<Boolean>

    suspend fun loadEvents(dojoId: String? = null): Result<List<MasterEvent>>

    suspend fun createEvent(
        dojoId: String? = null,
        title: String,
        description: String?,
        eventType: String,
        location: String?,
        startsAt: String,
        endsAt: String,
        isPublic: Boolean,
        maxParticipants: Int?,
    ): Result<MasterEvent>

    suspend fun toggleEventVisibility(
        dojoId: String? = null,
        eventId: String,
        isPublic: Boolean,
    ): Result<MasterEvent>

    suspend fun loadEventRegistrations(
        dojoId: String? = null,
        eventId: String,
    ): Result<List<MasterEventRegistration>>

    suspend fun loadTournaments(dojoId: String? = null): Result<List<MasterTournamentSummary>>

    suspend fun loadTournamentDetail(
        dojoId: String? = null,
        tournamentId: String,
    ): Result<MasterTournamentDetail>

    suspend fun submitJudgeScore(
        dojoId: String? = null,
        tournamentId: String,
        categoryId: String,
        participantId: String,
        rawScore: Double,
    ): Result<TournamentCalculatedResult?>

    suspend fun loadAnnouncements(dojoId: String? = null): Result<List<MasterAnnouncement>>

    suspend fun createAnnouncement(
        dojoId: String? = null,
        title: String,
        body: String,
        isPublic: Boolean = false,
        targetRole: String? = null,
    ): Result<String>

    suspend fun loadDojoSettings(dojoId: String? = null): Result<MasterDojoSettings>
}
