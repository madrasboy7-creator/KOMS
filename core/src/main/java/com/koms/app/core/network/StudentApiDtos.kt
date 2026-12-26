package com.koms.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class UpdateStudentProfileRequestDto(
    val phone: String? = null,
    val email: String? = null,
    val primaryWhatsapp: String? = null,
    val alternatePhone: String? = null,
    val residentialAddress: String? = null,
)

@Serializable
data class VerifyStudentQrRequestDto(
    val token: String,
)

@Serializable
data class StudentBeltRankDto(
    val id: String,
    val name: String,
    val rankOrder: Int,
    val colorHex: String? = null,
    val isDan: Boolean = false,
    val karateStyleId: String,
    val karateStyleName: String,
    val karateStyleCode: String,
)

@Serializable
data class StudentProfileDto(
    val userId: String,
    val membershipId: String,
    val membershipNumber: String,
    val membershipStatus: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val dateOfBirth: String? = null,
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
    val guardianName: String? = null,
    val previousExperience: String? = null,
    val organisationId: String,
    val organisationName: String,
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val dojoLocation: String = "",
    val joinedAt: String,
    val karateStyleName: String? = null,
    val currentBeltRank: StudentBeltRankDto? = null,
)

@Serializable
data class StudentQrTokenDto(
    val token: String,
    val membershipId: String,
    val membershipNumber: String,
    val membershipStatus: String,
    val fullName: String,
    val organisationName: String,
    val dojoName: String,
    val karateStyleName: String? = null,
    val currentBeltName: String? = null,
    val currentBeltColorHex: String? = null,
    val issuedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
    val ttlSeconds: Int,
)

@Serializable
data class StudentQrVerificationDto(
    val valid: Boolean,
    val reason: String,
    val membershipNumber: String? = null,
    val membershipStatus: String? = null,
    val dojoName: String? = null,
    val expiresAtEpochMs: Long? = null,
)

@Serializable
data class StudentMonthlyAttendanceDto(
    val month: String,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val excusedCount: Int,
    val totalCount: Int,
    val attendancePercentage: Double,
)

@Serializable
data class StudentAttendanceSummaryDto(
    val totalSessions: Int,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val excusedCount: Int,
    val attendancePercentage: Double,
    val latestAttendanceDate: String? = null,
    val monthlyBreakdown: List<StudentMonthlyAttendanceDto> = emptyList(),
)

@Serializable
data class StudentAttendanceRecordDto(
    val id: String,
    val sessionId: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val dojoName: String,
    val status: String,
    val notes: String? = null,
    val recordedAt: String,
)

@Serializable
data class StudentAttendanceResponseDto(
    val summary: StudentAttendanceSummaryDto,
    val items: List<StudentAttendanceRecordDto> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false,
)

@Serializable
data class StudentGradingRecordDto(
    val id: String,
    val gradingDate: String,
    val passed: Boolean,
    val remarks: String? = null,
    val dojoName: String,
    val fromBeltName: String? = null,
    val fromBeltColorHex: String? = null,
    val toBeltName: String,
    val toBeltColorHex: String? = null,
    val toBeltIsDan: Boolean = false,
    val karateStyleName: String,
)

@Serializable
data class StudentGradingResponseDto(
    val karateStyleName: String? = null,
    val currentBeltRank: StudentBeltRankDto? = null,
    val latestGradingDate: String? = null,
    val beltCatalog: List<StudentBeltRankDto> = emptyList(),
    val history: List<StudentGradingRecordDto> = emptyList(),
)

@Serializable
data class StudentAchievementItemDto(
    val id: String,
    val achievementId: String,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val dojoName: String,
    val awardedAt: String,
    val notes: String? = null,
)

@Serializable
data class StudentCertificateItemDto(
    val id: String,
    val certificateNumber: String,
    val title: String,
    val issuedFor: String? = null,
    val issuedDate: String,
    val dojoName: String,
    val organisationName: String,
    val hasDownloadableFile: Boolean = false,
)

@Serializable
data class StudentCertificateFileDto(
    val certificateId: String,
    val certificateNumber: String,
    val fileName: String,
    val mimeType: String,
    val downloadUrl: String,
    val expiresInSeconds: Int,
)

@Serializable
data class StudentFeeSummaryDto(
    val currencyCode: String = "INR",
    val totalAssessedInr: String,
    val totalPaidInr: String,
    val totalOutstandingInr: String,
    val pendingCount: Int,
    val latestPaymentDate: String? = null,
)

@Serializable
data class StudentFeeAssessmentDto(
    val id: String,
    val feeTypeName: String,
    val feeTypeCode: String,
    val billingCycle: String,
    val billingPeriod: String,
    val billingPeriodStart: String,
    val billingPeriodEnd: String,
    val currencyCode: String = "INR",
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val status: String,
    val dueDate: String,
    val isOverdue: Boolean = false,
    val notes: String? = null,
    val updatedAt: String,
)

@Serializable
data class StudentFeesResponseDto(
    val summary: StudentFeeSummaryDto,
    val items: List<StudentFeeAssessmentDto> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false,
)

@Serializable
data class StudentFeeHistoryItemDto(
    val id: String,
    val assessmentId: String,
    val feeTypeName: String,
    val feeTypeCode: String,
    val billingPeriod: String,
    val previousStatus: String? = null,
    val newStatus: String,
    val previousAmountReceivedInr: String? = null,
    val newAmountReceivedInr: String,
    val deltaReceivedInr: String,
    val recordedByName: String,
    val reason: String? = null,
    val recordedAt: String,
)

@Serializable
data class StudentFeeReceiptDto(
    val receiptId: String? = null,
    val receiptNumber: String,
    val historyId: String,
    val assessmentId: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val currencyCode: String = "INR",
    val amountPaidInr: String,
    val cumulativePaidInr: String,
    val balanceAfterInr: String? = null,
    val paymentMethod: String? = null,
    val paymentDate: String? = null,
    val status: String,
    val issuedByName: String,
    val notes: String? = null,
    val issuedAt: String,
)

@Serializable
data class StudentAnnouncementItemDto(
    val id: String,
    val organisationId: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val scope: String,
    val isPublic: Boolean = false,
    val title: String,
    val body: String,
    val publishedAt: String,
    val expiresAt: String? = null,
)

@Serializable
data class StudentNotificationItemDto(
    val id: String,
    val organisationId: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val title: String,
    val body: String,
    val notificationType: String,
    val referenceType: String? = null,
    val referenceId: String? = null,
    val isRead: Boolean = false,
    val readAt: String? = null,
    val createdAt: String,
)

@Serializable
data class StudentNotificationsResponseDto(
    val unreadCount: Int = 0,
    val items: List<StudentNotificationItemDto> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false,
)

@Serializable
data class MarkAllNotificationsReadResponseDto(
    val updatedCount: Int,
)

@Serializable
data class StudentRecentActivityDto(
    val id: String,
    val activityType: String,
    val title: String,
    val subtitle: String,
    val occurredAt: String,
)

@Serializable
data class StudentDashboardDto(
    val profile: StudentProfileDto,
    val qrPreview: StudentQrTokenDto,
    val attendancePercentage: Double,
    val totalAttendanceSessions: Int,
    val achievementsCount: Int,
    val certificatesCount: Int,
    val pendingFeesCount: Int,
    val totalOutstandingInr: String,
    val unreadNotificationsCount: Int,
    val recentActivities: List<StudentRecentActivityDto> = emptyList(),
)

@Serializable
data class StudentTournamentResultDto(
    val judgeCount: Int,
    val droppedLowestScore: String,
    val droppedHighestScore: String,
    val finalScore: String,
    val placementRank: Int? = null,
)

@Serializable
data class StudentTournamentParticipationDto(
    val participantId: String,
    val tournamentId: String,
    val tournamentTitle: String,
    val venue: String? = null,
    val tournamentDate: String,
    val tournamentStatus: String,
    val categoryId: String,
    val categoryType: String,
    val kobudoEquipment: String? = null,
    val divisionName: String,
    val seedNumber: Int? = null,
    val participationStatus: String,
    val scoresSubmittedCount: Int,
    val result: StudentTournamentResultDto? = null,
)

@Serializable
data class StudentEventRegistrationDto(
    val registrationId: String,
    val eventId: String,
    val title: String,
    val eventType: String,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val status: String,
    val registeredAt: String,
)
