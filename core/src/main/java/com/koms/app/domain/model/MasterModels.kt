package com.koms.app.domain.model

data class MasterDataResult<T>(
    val data: T,
    val isFromCache: Boolean,
    val lastSyncedEpochMs: Long? = null,
)

data class MasterDojoSummary(
    val id: String,
    val organisationId: String,
    val organisationName: String,
    val name: String,
    val code: String,
    val city: String?,
    val state: String?,
    val country: String,
)

data class MasterDashboardStats(
    val totalStudents: Int,
    val activeStudents: Int,
    val pendingApplications: Int,
    val rejectedApplications: Int,
    val totalSeniors: Int,
    val todayAttendanceSessions: Int,
    val attendancePercentage: Double,
    val totalGradingRecords: Int,
    val upcomingEvents: Int,
    val pendingFeeAssessments: Int,
    val outstandingFeeBalanceInr: String,
    val upcomingTournaments: Int,
)

data class MasterRecentActivity(
    val id: String,
    val action: String,
    val entityType: String,
    val entityId: String?,
    val createdAtIso: String,
)

data class MasterDashboardData(
    val dojo: MasterDojoSummary,
    val statistics: MasterDashboardStats,
    val recentActivities: List<MasterRecentActivity>,
)

data class MasterApplicationMembershipRef(
    val id: String,
    val membershipNumber: String,
    val status: String,
)

data class MasterApplication(
    val id: String,
    val referenceCode: String,
    val dojoId: String,
    val applicantUserId: String?,
    val applicantName: String,
    val applicantEmail: String,
    val applicantPhone: String,
    val dateOfBirth: String?,
    val guardianName: String?,
    val previousExperience: String?,
    val status: String,
    val reviewNotes: String?,
    val reviewedAtIso: String?,
    val submittedAtIso: String,
    val membership: MasterApplicationMembershipRef? = null,
)

data class ApplicationDecisionResult(
    val applicationId: String,
    val status: String,
    val membershipId: String? = null,
    val membershipNumber: String? = null,
    val message: String,
)

data class MasterStudentSummary(
    val membershipId: String,
    val userId: String,
    val membershipNumber: String,
    val status: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val karateStyleName: String?,
    val currentBeltName: String?,
    val currentBeltColorHex: String?,
    val joinedAtIso: String,
)

data class MasterStudentDetail(
    val membershipId: String,
    val userId: String,
    val membershipNumber: String,
    val status: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val dateOfBirth: String?,
    val guardianName: String?,
    val previousExperience: String?,
    val karateStyleName: String?,
    val currentBeltName: String?,
    val joinedAtIso: String,
    val totalAttendanceSessions: Int,
    val presentAttendanceCount: Int,
    val attendancePercentage: Double,
    val gradings: List<MasterStudentGradingEntry>,
    val achievements: List<MasterStudentAchievementEntry>,
    val certificates: List<MasterStudentCertificateEntry>,
    val fees: List<MasterStudentFeeEntry>,
)

data class MasterStudentGradingEntry(
    val id: String,
    val gradingDate: String,
    val fromBeltName: String?,
    val toBeltName: String,
    val passed: Boolean,
    val remarks: String?,
)

data class MasterStudentAchievementEntry(
    val id: String,
    val title: String,
    val category: String?,
    val awardedAtIso: String,
)

data class MasterStudentCertificateEntry(
    val id: String,
    val certificateNumber: String,
    val title: String,
    val issuedDate: String,
)

data class MasterStudentFeeEntry(
    val id: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val status: String,
    val dueDate: String,
)

data class MasterSenior(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val assignedAtIso: String,
    val grantedPermissions: List<String>,
)

data class PermissionCatalogItem(
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val scopeLevel: String,
)

data class MasterAttendanceSession(
    val id: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String?,
    val endTime: String?,
    val totalMarked: Int,
    val presentCount: Int,
)

data class AttendanceRosterEntry(
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val status: String?,
    val notes: String?,
    val recordedAtIso: String?,
)

data class MasterAttendanceSessionDetail(
    val id: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String?,
    val endTime: String?,
    val roster: List<AttendanceRosterEntry>,
)

data class QrCheckInOutcome(
    val recordId: String,
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val status: String,
    val recordedAtIso: String,
)

data class BeltDistributionItem(
    val beltName: String,
    val studentCount: Int,
)

data class MasterBeltCatalogItem(
    val id: String,
    val name: String,
    val rankOrder: Int,
    val colorHex: String?,
    val isDan: Boolean,
    val karateStyleId: String,
    val karateStyleName: String,
)

data class MasterGradingRecord(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val fromBeltName: String?,
    val toBeltName: String,
    val karateStyleName: String,
    val gradingDate: String,
    val passed: Boolean,
    val remarks: String?,
)

data class MasterGradingOverview(
    val beltDistribution: List<BeltDistributionItem>,
    val beltCatalog: List<MasterBeltCatalogItem>,
    val history: List<MasterGradingRecord>,
)

data class MasterAchievement(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val title: String,
    val category: String?,
    val description: String?,
    val awardedAtIso: String,
    val notes: String?,
)

data class MasterCertificate(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val certificateNumber: String,
    val title: String,
    val issuedFor: String?,
    val issuedDate: String,
)

data class MasterFeeType(
    val id: String,
    val name: String,
    val code: String,
    val defaultAmountInr: String,
    val billingCycle: String,
)

data class MasterFeeSummary(
    val currencyCode: String,
    val totalAssessedInr: String,
    val totalCollectedInr: String,
    val totalOutstandingInr: String,
    val pendingCount: Int,
)

data class MasterFeeAssessment(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val status: String,
    val dueDate: String,
    val notes: String?,
)

data class MasterFeesOverview(
    val summary: MasterFeeSummary,
    val assessments: PaginatedList<MasterFeeAssessment>,
)

data class FeeHistoryEntry(
    val id: String,
    val previousStatus: String?,
    val newStatus: String,
    val newAmountReceivedInr: String,
    val deltaReceivedInr: String,
    val reason: String?,
    val recordedAtIso: String,
)

data class MasterEvent(
    val id: String,
    val title: String,
    val description: String?,
    val eventType: String,
    val location: String?,
    val startsAtIso: String,
    val endsAtIso: String,
    val isPublic: Boolean,
    val maxParticipants: Int?,
    val registrationCount: Int,
)

data class MasterEventRegistration(
    val registrationId: String,
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val status: String,
    val registeredAtIso: String,
)

data class MasterTournamentSummary(
    val id: String,
    val title: String,
    val description: String?,
    val venue: String?,
    val tournamentDate: String,
    val isPublic: Boolean,
    val status: String,
    val categoryCount: Int,
    val participantCount: Int,
)

data class TournamentJudgeSlot(
    val assignmentId: String,
    val judgeUserId: String,
    val judgeName: String,
    val judgeSlot: Int,
    val isCurrentUser: Boolean,
)

data class TournamentCalculatedResult(
    val judgeCount: Int,
    val droppedLowestScore: String,
    val droppedHighestScore: String,
    val finalScore: String,
)

data class TournamentParticipantDetail(
    val participantId: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val scoresCount: Int,
    val scores: List<Pair<String, String>>,
    val result: TournamentCalculatedResult?,
)

data class TournamentCategoryDetail(
    val id: String,
    val categoryType: String,
    val kobudoEquipment: String?,
    val divisionName: String,
    val ageGroup: String?,
    val beltGroup: String?,
    val judges: List<TournamentJudgeSlot>,
    val participants: List<TournamentParticipantDetail>,
)

data class MasterTournamentDetail(
    val id: String,
    val title: String,
    val description: String?,
    val venue: String?,
    val tournamentDate: String,
    val isPublic: Boolean,
    val status: String,
    val categories: List<TournamentCategoryDetail>,
)

data class MasterReportsData(
    val totalRegisteredStudents: Int,
    val activeStudents: Int,
    val suspendedStudents: Int,
    val inactiveStudents: Int,
    val totalAttendanceRecords: Int,
    val presentOrLateRecords: Int,
    val attendancePercentage: Double,
    val totalGradings: Int,
    val passedGradings: Int,
    val failedOrPendingGradings: Int,
    val totalAssessedInr: String,
    val totalCollectedInr: String,
    val totalOutstandingInr: String,
    val totalDojoEvents: Int,
    val totalHostedTournaments: Int,
)

data class MasterAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val isPublic: Boolean,
    val publishedAtIso: String,
    val expiresAtIso: String?,
    val targetRole: String? = null,
)

data class MasterDojoSettings(
    val dojoId: String,
    val name: String,
    val code: String,
    val address: String?,
    val city: String?,
    val state: String?,
    val country: String,
    val timezone: String,
    val currencyCode: String,
    val attendanceGraceMinutes: Int,
    val allowPublicRegistration: Boolean,
)

data class MasterAuditLogItem(
    val id: String,
    val actorUserId: String?,
    val actorRole: String?,
    val action: String,
    val entityType: String,
    val entityId: String?,
    val metadataText: String?,
    val createdAtIso: String,
)
