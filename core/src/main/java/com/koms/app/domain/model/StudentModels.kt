package com.koms.app.domain.model

data class StudentBeltRank(
    val id: String,
    val name: String,
    val rankOrder: Int,
    val colorHex: String?,
    val isDan: Boolean,
    val karateStyleId: String,
    val karateStyleName: String,
    val karateStyleCode: String,
)

data class StudentProfile(
    val userId: String,
    val membershipId: String,
    val membershipNumber: String,
    val membershipStatus: String,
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
    val primaryWhatsapp: String? = null,
    val alternatePhone: String? = null,
    val residentialAddress: String? = null,
    val branchCode: String? = null,
    val assignedMasterName: String? = null,
    val assignedSeniorName: String? = null,
    val danKyuGrade: String? = null,
    val previousGradingDate: String? = null,
    val nextGradingEligibleDate: String? = null,
    val trainingBatchName: String? = null,
    val trainingBatchSchedule: String? = null,
    val guardianName: String?,
    val previousExperience: String?,
    val organisationId: String,
    val organisationName: String,
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val dojoLocation: String,
    val joinedAtIso: String,
    val karateStyleName: String?,
    val currentBeltRank: StudentBeltRank?,
)

data class StudentQrToken(
    val token: String,
    val membershipId: String,
    val membershipNumber: String,
    val membershipStatus: String,
    val fullName: String,
    val organisationName: String,
    val dojoName: String,
    val karateStyleName: String?,
    val currentBeltName: String?,
    val currentBeltColorHex: String?,
    val issuedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
    val ttlSeconds: Int,
)

data class StudentQrVerificationResult(
    val valid: Boolean,
    val reason: String,
    val membershipNumber: String?,
    val membershipStatus: String?,
    val dojoName: String?,
    val expiresAtEpochMs: Long?,
)

enum class AttendanceFilterStatus(val apiValue: String?, val label: String) {
    ALL(null, "All"),
    PRESENT("PRESENT", "Present"),
    ABSENT("ABSENT", "Absent"),
    LATE("LATE", "Late"),
    EXCUSED("EXCUSED", "Excused"),
}

data class StudentMonthlyAttendance(
    val month: String,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val excusedCount: Int,
    val totalCount: Int,
    val attendancePercentage: Double,
)

data class StudentAttendanceSummary(
    val totalSessions: Int,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val excusedCount: Int,
    val attendancePercentage: Double,
    val latestAttendanceDate: String?,
    val monthlyBreakdown: List<StudentMonthlyAttendance>,
)

data class StudentAttendanceRecord(
    val id: String,
    val sessionId: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String?,
    val endTime: String?,
    val dojoName: String,
    val status: String,
    val notes: String?,
    val recordedAtIso: String,
)

data class StudentAttendanceData(
    val summary: StudentAttendanceSummary,
    val records: PaginatedList<StudentAttendanceRecord>,
)

data class StudentGradingRecord(
    val id: String,
    val gradingDate: String,
    val passed: Boolean,
    val remarks: String?,
    val dojoName: String,
    val fromBeltName: String?,
    val fromBeltColorHex: String?,
    val toBeltName: String,
    val toBeltColorHex: String?,
    val toBeltIsDan: Boolean,
    val karateStyleName: String,
)

data class StudentGradingData(
    val karateStyleName: String?,
    val currentBeltRank: StudentBeltRank?,
    val latestGradingDate: String?,
    val beltCatalog: List<StudentBeltRank>,
    val history: List<StudentGradingRecord>,
)

data class StudentAchievement(
    val id: String,
    val achievementId: String,
    val title: String,
    val description: String?,
    val category: String?,
    val dojoName: String,
    val awardedAtIso: String,
    val notes: String?,
)

data class StudentCertificate(
    val id: String,
    val certificateNumber: String,
    val title: String,
    val issuedFor: String?,
    val issuedDate: String,
    val dojoName: String,
    val organisationName: String,
    val hasDownloadableFile: Boolean,
)

data class StudentCertificateFile(
    val certificateId: String,
    val certificateNumber: String,
    val fileName: String,
    val mimeType: String,
    val downloadUrl: String,
    val expiresInSeconds: Int,
)

data class StudentFeeSummary(
    val currencyCode: String,
    val totalAssessedInr: String,
    val totalPaidInr: String,
    val totalOutstandingInr: String,
    val pendingCount: Int,
    val latestPaymentDateIso: String?,
)

data class StudentFeeAssessment(
    val id: String,
    val feeTypeName: String,
    val feeTypeCode: String,
    val billingCycle: String,
    val billingPeriod: String,
    val billingPeriodStart: String,
    val billingPeriodEnd: String,
    val currencyCode: String,
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val status: String,
    val dueDate: String,
    val isOverdue: Boolean,
    val notes: String?,
    val updatedAtIso: String,
)

data class StudentFeesData(
    val summary: StudentFeeSummary,
    val assessments: PaginatedList<StudentFeeAssessment>,
)

data class StudentFeeReceipt(
    val receiptId: String?,
    val receiptNumber: String,
    val historyId: String,
    val assessmentId: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val currencyCode: String,
    val amountPaidInr: String,
    val cumulativePaidInr: String,
    val balanceAfterInr: String?,
    val paymentMethod: String?,
    val paymentDate: String?,
    val status: String,
    val issuedByName: String,
    val notes: String?,
    val issuedAtIso: String,
)

data class StudentAnnouncement(
    val id: String,
    val organisationId: String,
    val dojoId: String?,
    val dojoName: String?,
    val scope: String,
    val isPublic: Boolean,
    val title: String,
    val body: String,
    val publishedAtIso: String,
    val expiresAtIso: String?,
)

data class StudentNotification(
    val id: String,
    val organisationId: String,
    val dojoId: String?,
    val dojoName: String?,
    val title: String,
    val body: String,
    val notificationType: String,
    val referenceType: String?,
    val referenceId: String?,
    val isRead: Boolean,
    val readAtIso: String?,
    val createdAtIso: String,
)

data class StudentNotificationsData(
    val unreadCount: Int,
    val notifications: PaginatedList<StudentNotification>,
)

data class StudentRecentActivity(
    val id: String,
    val activityType: String,
    val title: String,
    val subtitle: String,
    val occurredAtIso: String,
)

data class StudentDashboardData(
    val profile: StudentProfile,
    val qrPreview: StudentQrToken?,
    val attendancePercentage: Double,
    val totalAttendanceSessions: Int,
    val achievementsCount: Int,
    val certificatesCount: Int,
    val pendingFeesCount: Int,
    val totalOutstandingInr: String,
    val unreadNotificationsCount: Int,
    val recentActivities: List<StudentRecentActivity>,
)

data class StudentDataResult<T>(
    val data: T,
    val isFromCache: Boolean,
    val lastSyncedEpochMs: Long? = null,
)

data class StudentTournamentResult(
    val judgeCount: Int,
    val droppedLowestScore: String,
    val droppedHighestScore: String,
    val finalScore: String,
    val placementRank: Int?,
)

data class StudentTournamentParticipation(
    val participantId: String,
    val tournamentId: String,
    val tournamentTitle: String,
    val venue: String?,
    val tournamentDate: String,
    val tournamentStatus: String,
    val categoryId: String,
    val categoryType: String,
    val kobudoEquipment: String?,
    val divisionName: String,
    val seedNumber: Int?,
    val participationStatus: String,
    val scoresSubmittedCount: Int,
    val result: StudentTournamentResult?,
)

data class StudentEventRegistration(
    val registrationId: String,
    val eventId: String,
    val title: String,
    val eventType: String,
    val location: String?,
    val startsAtIso: String,
    val endsAtIso: String,
    val status: String,
    val registeredAtIso: String,
)
