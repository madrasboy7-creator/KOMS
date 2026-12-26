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
    val photoUrl: String? = null,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val karateStyleName: String?,
    val currentBeltName: String?,
    val currentBeltColorHex: String?,
    val joinedAtIso: String,
)

data class TrainingBatch(
    val id: String,
    val name: String,
    val code: String,
    val scheduleSummary: String?,
    val startTime: String?,
    val endTime: String?,
    val instructorName: String?,
    val maxCapacity: Int?,
    val isActive: Boolean,
    val studentCount: Int = 0,
    val sessionCount: Int = 0,
)

data class StudentFormDojoRef(
    val id: String,
    val name: String,
    val code: String,
    val branchIdentifier: String?,
)

data class StudentFormStyleRef(
    val id: String,
    val name: String,
    val code: String,
)

data class StudentFormStaffRef(
    val userId: String,
    val fullName: String,
)

data class MasterStudentFormMetadata(
    val dojo: StudentFormDojoRef?,
    val batches: List<TrainingBatch>,
    val karateStyles: List<StudentFormStyleRef>,
    val beltRanks: List<MasterBeltCatalogItem>,
    val masters: List<StudentFormStaffRef>,
    val seniors: List<StudentFormStaffRef>,
)

data class StudentBiodataInput(
    val fullName: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val membershipStatus: String? = null,
    val reason: String? = null,
    val dateOfBirth: String? = null,
    val dateOfJoining: String? = null,
    val gender: String? = null,
    val bloodGroup: String? = null,
    val photoUrl: String? = null,
    val photoMediaId: String? = null,
    val fatherName: String? = null,
    val motherName: String? = null,
    val primaryWhatsapp: String? = null,
    val alternatePhone: String? = null,
    val residentialAddress: String? = null,
    val branchCode: String? = null,
    val assignedMasterUserId: String? = null,
    val assignedSeniorUserId: String? = null,
    val karateStyleId: String? = null,
    val currentBeltRankId: String? = null,
    val danKyuGrade: String? = null,
    val previousGradingDate: String? = null,
    val nextGradingEligibleDate: String? = null,
    val trainingBatchId: String? = null,
    val registrationDate: String? = null,
    val emergencyContact: String? = null,
    val medicalNotes: String? = null,
)

data class MasterStudentCreatedResult(
    val membershipId: String,
    val membershipNumber: String,
    val temporaryPassword: String?,
    val provisioningMode: String,
)

data class MasterStudentDocument(
    val id: String,
    val documentType: String,
    val title: String,
    val fileUrl: String,
    val createdAtIso: String,
)

data class MasterStudentStatusHistoryItem(
    val id: String,
    val previousStatus: String?,
    val newStatus: String,
    val reason: String?,
    val changedAtIso: String,
)

data class MasterStudentPaymentHistoryItem(
    val id: String,
    val receiptId: String?,
    val receiptNumber: String?,
    val amountPaidInr: String,
    val paymentMethod: String,
    val paymentDate: String,
    val referenceNote: String?,
    val remarks: String?,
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
    val ageYears: Int? = null,
    val dateOfJoining: String? = null,
    val registrationDate: String? = null,
    val gender: String? = null,
    val bloodGroup: String? = null,
    val photoUrl: String? = null,
    val fatherName: String? = null,
    val motherName: String? = null,
    val guardianName: String?,
    val primaryWhatsapp: String? = null,
    val alternatePhone: String? = null,
    val residentialAddress: String? = null,
    val previousExperience: String?,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoCode: String? = null,
    val branchCode: String? = null,
    val assignedMasterUserId: String? = null,
    val assignedMasterName: String? = null,
    val assignedSeniorUserId: String? = null,
    val assignedSeniorName: String? = null,
    val karateStyleId: String? = null,
    val karateStyleName: String?,
    val currentBeltRankId: String? = null,
    val currentBeltName: String?,
    val currentBeltColorHex: String? = null,
    val danKyuGrade: String? = null,
    val previousGradingDate: String? = null,
    val nextGradingEligibleDate: String? = null,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val trainingBatchSchedule: String? = null,
    val emergencyContact: String? = null,
    val medicalNotes: String? = null,
    val joinedAtIso: String,
    val totalAttendanceSessions: Int,
    val presentAttendanceCount: Int,
    val exactPresentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val eligibleAttendanceSessions: Int = 0,
    val attendancePercentage: Double,
    val documents: List<MasterStudentDocument> = emptyList(),
    val statusHistory: List<MasterStudentStatusHistoryItem> = emptyList(),
    val gradings: List<MasterStudentGradingEntry>,
    val achievements: List<MasterStudentAchievementEntry>,
    val certificates: List<MasterStudentCertificateEntry>,
    val fees: List<MasterStudentFeeEntry>,
    val paymentHistory: List<MasterStudentPaymentHistoryItem> = emptyList(),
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
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val totalMarked: Int,
    val presentCount: Int,
    val absentCount: Int = 0,
    val leaveCount: Int = 0,
    val lateCount: Int = 0,
)

data class AttendanceRosterEntry(
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val status: String?,
    val notes: String?,
    val recordedAtIso: String?,
    val updatedAtIso: String? = null,
    val isPendingOfflineSync: Boolean = false,
)

data class MasterAttendanceSessionDetail(
    val id: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String?,
    val endTime: String?,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val roster: List<AttendanceRosterEntry>,
    val queuedOfflineCount: Int = 0,
)

data class AttendanceSessionHistoryEntry(
    val id: String,
    val studentName: String,
    val membershipNumber: String,
    val previousStatus: String?,
    val newStatus: String,
    val changedByName: String,
    val notes: String?,
    val changedAtIso: String,
)

data class AttendanceBatchSummary(
    val sessionId: String,
    val sessionTitle: String,
    val batchId: String?,
    val batchName: String,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val leaveCount: Int,
    val attendancePercentage: Double,
)

data class AttendanceDashboardData(
    val date: String,
    val totalStudents: Int,
    val presentToday: Int,
    val absentToday: Int,
    val leaveToday: Int,
    val lateToday: Int,
    val eligibleRecordsToday: Int,
    val attendancePercentage: Double,
    val sessionsCount: Int,
    val batchesSummary: List<AttendanceBatchSummary>,
)

data class AttendanceBucketMetrics(
    val label: String,
    val sublabel: String? = null,
    val totalSessions: Int,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val excusedCount: Int,
    val eligibleSessions: Int,
    val attendancePercentage: Double,
)

data class MasterAttendanceReportData(
    val period: String,
    val overall: AttendanceBucketMetrics,
    val periodBreakdown: List<AttendanceBucketMetrics>,
    val batchBreakdown: List<AttendanceBucketMetrics>,
    val studentBreakdown: List<AttendanceBucketMetrics>,
    val csvContent: String,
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
    val feeCategory: String = "OTHER",
    val description: String? = null,
    val defaultAmountInr: String,
    val billingCycle: String,
    val isActive: Boolean = true,
)

data class MasterFeeSummary(
    val currencyCode: String,
    val totalAssessedInr: String,
    val totalExpectedInr: String = totalAssessedInr,
    val totalCollectedInr: String,
    val totalOutstandingInr: String,
    val pendingCount: Int,
    val partialCount: Int = 0,
    val partialCollectedInr: String = "0.00",
    val waivedCount: Int = 0,
    val waivedAmountInr: String = "0.00",
    val monthlyCollectionInr: String = "0.00",
)

data class MasterFeeAssessment(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val feeTypeName: String,
    val feeCategory: String = "OTHER",
    val billingPeriod: String,
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val status: String,
    val dueDate: String,
    val notes: String?,
)

data class MasterFeePaymentOutcome(
    val assessmentId: String,
    val status: String,
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val paymentId: String?,
    val receiptId: String?,
    val receiptNumber: String?,
    val paymentMethod: String,
    val paymentDate: String?,
    val deltaPaidInr: String,
)

data class MasterFeePaymentItem(
    val id: String,
    val assessmentId: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val amountPaidInr: String,
    val paymentMethod: String,
    val paymentDate: String,
    val referenceNote: String?,
    val remarks: String?,
    val isWaiver: Boolean,
    val recordedByName: String,
    val receiptId: String?,
    val receiptNumber: String?,
    val recordedAtIso: String,
)

data class FeeReceiptDetail(
    val id: String,
    val receiptNumber: String,
    val currencyCode: String,
    val amountPaidInr: String,
    val balanceAfterInr: String,
    val totalAmountInr: String,
    val assessmentStatus: String,
    val paymentMethod: String,
    val paymentDate: String,
    val billingPeriod: String,
    val feeTypeName: String,
    val studentName: String,
    val membershipNumber: String,
    val studentPhone: String?,
    val dojoName: String,
    val dojoCode: String,
    val dojoAddress: String?,
    val issuedByName: String,
    val referenceNote: String?,
    val remarks: String?,
    val isWaiver: Boolean,
    val issuedAtIso: String,
)

data class MonthlyFeeReportData(
    val currencyCode: String,
    val totalExpectedInr: String,
    val totalCollectedInr: String,
    val totalOutstandingInr: String,
    val paymentCount: Int,
    val paidCount: Int,
    val pendingCount: Int,
    val partialCount: Int,
    val waivedCount: Int,
    val monthlyCollections: List<Pair<String, String>>,
    val methodBreakdown: List<Pair<String, String>>,
    val csvContent: String,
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
