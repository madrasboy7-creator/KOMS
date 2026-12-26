package com.koms.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class MasterDojoHeaderDto(
    val id: String,
    val organisationId: String,
    val organisationName: String,
    val name: String,
    val code: String,
    val city: String? = null,
    val state: String? = null,
    val country: String = "India",
)

@Serializable
data class MasterDashboardStatsDto(
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val pendingApplications: Int = 0,
    val rejectedApplications: Int = 0,
    val totalSeniors: Int = 0,
    val todayAttendanceSessions: Int = 0,
    val attendancePercentage: Double = 0.0,
    val totalGradingRecords: Int = 0,
    val upcomingEvents: Int = 0,
    val pendingFeeAssessments: Int = 0,
    val outstandingFeeBalanceInr: String = "0.00",
    val upcomingTournaments: Int = 0,
)

@Serializable
data class MasterRecentActivityDto(
    val id: String,
    val action: String,
    val entityType: String,
    val entityId: String? = null,
    val createdAt: String,
)

@Serializable
data class MasterDashboardDto(
    val dojo: MasterDojoHeaderDto,
    val statistics: MasterDashboardStatsDto,
    val recentActivities: List<MasterRecentActivityDto> = emptyList(),
)

@Serializable
data class MasterApplicationMembershipRefDto(
    val id: String,
    val membershipNumber: String,
    val status: String,
)

@Serializable
data class MasterApplicationItemDto(
    val id: String,
    val referenceCode: String,
    val dojoId: String,
    val applicantUserId: String? = null,
    val applicantName: String,
    val applicantEmail: String,
    val applicantPhone: String,
    val dateOfBirth: String? = null,
    val guardianName: String? = null,
    val previousExperience: String? = null,
    val status: String,
    val reviewNotes: String? = null,
    val reviewedAt: String? = null,
    val submittedAt: String,
    val membership: MasterApplicationMembershipRefDto? = null,
)

@Serializable
data class ReviewApplicationRequestDto(
    val reviewNotes: String? = null,
)

@Serializable
data class RejectApplicationRequestDto(
    val reason: String,
)

@Serializable
data class RequestCorrectionRequestDto(
    val notes: String,
)

@Serializable
data class ApproveApplicationResponseDto(
    val applicationId: String,
    val status: String,
    val membershipId: String? = null,
    val membershipNumber: String? = null,
    val message: String,
)

@Serializable
data class RejectApplicationResponseDto(
    val applicationId: String,
    val status: String,
    val message: String,
)

@Serializable
data class MasterStudentSummaryDto(
    val membershipId: String,
    val userId: String,
    val membershipNumber: String,
    val status: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val photoUrl: String? = null,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val karateStyleName: String? = null,
    val currentBeltName: String? = null,
    val currentBeltColorHex: String? = null,
    val joinedAt: String,
)

@Serializable
data class MasterStudentAttendanceSummaryDto(
    val totalSessions: Int = 0,
    val presentCount: Int = 0,
    val exactPresentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val eligibleSessions: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class TrainingBatchDto(
    val id: String,
    val name: String,
    val code: String,
    val scheduleSummary: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val instructorName: String? = null,
    val maxCapacity: Int? = null,
    val isActive: Boolean = true,
    val studentCount: Int = 0,
    val sessionCount: Int = 0,
)

@Serializable
data class CreateTrainingBatchRequestDto(
    val name: String,
    val code: String,
    val scheduleSummary: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val instructorName: String? = null,
    val maxCapacity: Int? = null,
)

@Serializable
data class UpdateTrainingBatchRequestDto(
    val name: String? = null,
    val scheduleSummary: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val instructorName: String? = null,
    val maxCapacity: Int? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class StudentFormDojoDto(
    val id: String,
    val name: String,
    val code: String,
    val branchIdentifier: String? = null,
)

@Serializable
data class StudentFormStyleDto(
    val id: String,
    val name: String,
    val code: String,
)

@Serializable
data class StudentFormStaffDto(
    val userId: String,
    val fullName: String,
)

@Serializable
data class MasterStudentFormMetadataDto(
    val dojo: StudentFormDojoDto? = null,
    val batches: List<TrainingBatchDto> = emptyList(),
    val karateStyles: List<StudentFormStyleDto> = emptyList(),
    val beltRanks: List<MasterBeltCatalogItemDto> = emptyList(),
    val masters: List<StudentFormStaffDto> = emptyList(),
    val seniors: List<StudentFormStaffDto> = emptyList(),
)

@Serializable
data class CreateMasterStudentRequestDto(
    val fullName: String,
    val email: String,
    val primaryWhatsapp: String,
    val alternatePhone: String? = null,
    val dateOfBirth: String? = null,
    val dateOfJoining: String? = null,
    val gender: String? = null,
    val bloodGroup: String? = null,
    val photoUrl: String? = null,
    val photoMediaId: String? = null,
    val fatherName: String? = null,
    val motherName: String? = null,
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

@Serializable
data class CreateMasterStudentResponseDto(
    val membershipId: String,
    val membershipNumber: String,
    val temporaryPassword: String? = null,
    val provisioningMode: String = "LOCAL_PROVISIONED",
)

@Serializable
data class StudentDocumentDto(
    val id: String,
    val documentType: String,
    val title: String,
    val fileUrl: String,
    val createdAt: String,
)

@Serializable
data class StudentStatusHistoryDto(
    val id: String,
    val previousStatus: String? = null,
    val newStatus: String,
    val reason: String? = null,
    val changedAt: String,
)

@Serializable
data class StudentPaymentHistoryItemDto(
    val id: String,
    val receiptId: String? = null,
    val receiptNumber: String? = null,
    val amountPaidInr: String,
    val paymentMethod: String,
    val paymentDate: String,
    val referenceNote: String? = null,
    val remarks: String? = null,
)

@Serializable
data class AddStudentDocumentRequestDto(
    val documentType: String,
    val title: String,
    val mediaObjectId: String? = null,
    val fileUrl: String,
)

@Serializable
data class UpdateStudentStatusRequestDto(
    val status: String,
    val reason: String? = null,
)

@Serializable
data class MasterStudentGradingDto(
    val id: String,
    val gradingDate: String,
    val fromBeltName: String? = null,
    val toBeltName: String,
    val passed: Boolean,
    val remarks: String? = null,
)

@Serializable
data class MasterStudentAchievementDto(
    val id: String,
    val title: String,
    val category: String? = null,
    val awardedAt: String,
)

@Serializable
data class MasterStudentCertificateDto(
    val id: String,
    val certificateNumber: String,
    val title: String,
    val issuedDate: String,
)

@Serializable
data class MasterStudentFeeDto(
    val id: String,
    val feeTypeName: String,
    val billingPeriod: String,
    val amountDueInr: String,
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val status: String,
    val dueDate: String,
)

@Serializable
data class MasterStudentDetailDto(
    val membershipId: String,
    val userId: String,
    val membershipNumber: String,
    val status: String,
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
    val guardianName: String? = null,
    val primaryWhatsapp: String? = null,
    val alternatePhone: String? = null,
    val residentialAddress: String? = null,
    val previousExperience: String? = null,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoCode: String? = null,
    val branchCode: String? = null,
    val assignedMasterUserId: String? = null,
    val assignedMasterName: String? = null,
    val assignedSeniorUserId: String? = null,
    val assignedSeniorName: String? = null,
    val karateStyleId: String? = null,
    val karateStyleName: String? = null,
    val currentBeltRankId: String? = null,
    val currentBeltName: String? = null,
    val currentBeltColorHex: String? = null,
    val danKyuGrade: String? = null,
    val previousGradingDate: String? = null,
    val nextGradingEligibleDate: String? = null,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val trainingBatchSchedule: String? = null,
    val emergencyContact: String? = null,
    val medicalNotes: String? = null,
    val joinedAt: String,
    val attendanceSummary: MasterStudentAttendanceSummaryDto,
    val documents: List<StudentDocumentDto> = emptyList(),
    val statusHistory: List<StudentStatusHistoryDto> = emptyList(),
    val gradings: List<MasterStudentGradingDto> = emptyList(),
    val achievements: List<MasterStudentAchievementDto> = emptyList(),
    val certificates: List<MasterStudentCertificateDto> = emptyList(),
    val fees: List<MasterStudentFeeDto> = emptyList(),
    val paymentHistory: List<StudentPaymentHistoryItemDto> = emptyList(),
)

@Serializable
data class UpdateMasterStudentRequestDto(
    val membershipStatus: String? = null,
    val fullName: String? = null,
    val phone: String? = null,
    val email: String? = null,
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

@Serializable
data class MasterSeniorItemDto(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val assignedAt: String,
    val grantedPermissions: List<String> = emptyList(),
)

@Serializable
data class AssignSeniorRequestDto(
    val email: String? = null,
    val userId: String? = null,
)

@Serializable
data class AssignSeniorResponseDto(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val grantedPermissions: List<String> = emptyList(),
)

@Serializable
data class PermissionCatalogItemDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val scopeLevel: String,
)

@Serializable
data class UpdateSeniorPermissionsRequestDto(
    val permissionCodes: List<String>,
)

@Serializable
data class UpdateSeniorPermissionsResponseDto(
    val seniorUserId: String,
    val grantedPermissions: List<String> = emptyList(),
)

@Serializable
data class MasterAttendanceSessionDto(
    val id: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val totalMarked: Int = 0,
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val leaveCount: Int = 0,
    val lateCount: Int = 0,
)

@Serializable
data class CreateAttendanceSessionRequestDto(
    val sessionTitle: String,
    val sessionDate: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val trainingBatchId: String? = null,
)

@Serializable
data class AttendanceRosterItemDto(
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val status: String? = null,
    val notes: String? = null,
    val recordedAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class AttendanceSyncMetaDto(
    val processedCount: Int = 0,
    val deduplicatedCount: Int = 0,
    val skippedStaleCount: Int = 0,
)

@Serializable
data class AttendanceSessionDetailDto(
    val id: String,
    val sessionDate: String,
    val sessionTitle: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val trainingBatchId: String? = null,
    val trainingBatchName: String? = null,
    val roster: List<AttendanceRosterItemDto> = emptyList(),
    val syncMeta: AttendanceSyncMetaDto? = null,
)

@Serializable
data class AttendanceSessionHistoryItemDto(
    val id: String,
    val studentName: String,
    val membershipNumber: String,
    val previousStatus: String? = null,
    val newStatus: String,
    val changedByName: String,
    val notes: String? = null,
    val changedAt: String,
)

@Serializable
data class AttendanceBatchSummaryDto(
    val sessionId: String,
    val sessionTitle: String,
    val batchId: String? = null,
    val batchName: String,
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val lateCount: Int = 0,
    val leaveCount: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class AttendanceDashboardDto(
    val date: String,
    val totalStudents: Int = 0,
    val presentToday: Int = 0,
    val absentToday: Int = 0,
    val leaveToday: Int = 0,
    val lateToday: Int = 0,
    val eligibleRecordsToday: Int = 0,
    val attendancePercentage: Double = 0.0,
    val sessionsCount: Int = 0,
    val batchesSummary: List<AttendanceBatchSummaryDto> = emptyList(),
)

@Serializable
data class AttendanceStatsBucketDto(
    val totalSessions: Int = 0,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val eligibleSessions: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class AttendancePeriodBucketDto(
    val label: String,
    val totalSessions: Int = 0,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val eligibleSessions: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class AttendanceBatchReportBucketDto(
    val batchId: String? = null,
    val batchName: String,
    val totalSessions: Int = 0,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val eligibleSessions: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class AttendanceStudentReportBucketDto(
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val totalSessions: Int = 0,
    val presentCount: Int = 0,
    val lateCount: Int = 0,
    val absentCount: Int = 0,
    val excusedCount: Int = 0,
    val eligibleSessions: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class MasterAttendanceReportResponseDto(
    val period: String,
    val overall: AttendanceStatsBucketDto = AttendanceStatsBucketDto(),
    val periodBreakdown: List<AttendancePeriodBucketDto> = emptyList(),
    val batchBreakdown: List<AttendanceBatchReportBucketDto> = emptyList(),
    val studentBreakdown: List<AttendanceStudentReportBucketDto> = emptyList(),
    val csvContent: String = "",
)

@Serializable
data class MarkAttendanceEntryRequestDto(
    val membershipId: String,
    val status: String,
    val notes: String? = null,
    val clientMutationId: String? = null,
    val clientMarkedAt: String? = null,
)

@Serializable
data class BulkMarkAttendanceRequestDto(
    val entries: List<MarkAttendanceEntryRequestDto>,
)

@Serializable
data class QrCheckInRequestDto(
    val token: String,
)

@Serializable
data class QrCheckInResponseDto(
    val recordId: String,
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val status: String,
    val recordedAt: String,
)

@Serializable
data class BeltDistributionDto(
    val beltName: String,
    val studentCount: Int,
)

@Serializable
data class MasterBeltCatalogItemDto(
    val id: String,
    val name: String,
    val rankOrder: Int,
    val colorHex: String? = null,
    val isDan: Boolean = false,
    val karateStyleId: String,
    val karateStyleName: String,
)

@Serializable
data class MasterGradingRecordItemDto(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val fromBeltName: String? = null,
    val toBeltName: String,
    val karateStyleName: String,
    val gradingDate: String,
    val passed: Boolean,
    val remarks: String? = null,
)

@Serializable
data class MasterGradingOverviewDto(
    val beltDistribution: List<BeltDistributionDto> = emptyList(),
    val beltCatalog: List<MasterBeltCatalogItemDto> = emptyList(),
    val history: List<MasterGradingRecordItemDto> = emptyList(),
)

@Serializable
data class RecordGradingRequestDto(
    val membershipId: String,
    val toBeltRankId: String,
    val gradingDate: String,
    val passed: Boolean,
    val remarks: String? = null,
)

@Serializable
data class MasterAchievementItemDto(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val title: String,
    val category: String? = null,
    val description: String? = null,
    val awardedAt: String,
    val notes: String? = null,
)

@Serializable
data class AwardAchievementRequestDto(
    val membershipId: String,
    val title: String,
    val category: String? = null,
    val description: String? = null,
    val notes: String? = null,
)

@Serializable
data class MasterCertificateItemDto(
    val id: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val certificateNumber: String,
    val title: String,
    val issuedFor: String? = null,
    val issuedDate: String,
)

@Serializable
data class IssueCertificateRequestDto(
    val membershipId: String,
    val title: String,
    val issuedFor: String? = null,
    val issuedDate: String,
)

@Serializable
data class MasterFeeTypeDto(
    val id: String,
    val name: String,
    val code: String,
    val feeCategory: String = "OTHER",
    val description: String? = null,
    val defaultAmountInr: String,
    val billingCycle: String,
    val isActive: Boolean = true,
)

@Serializable
data class CreateFeeTypeRequestDto(
    val name: String,
    val code: String,
    val defaultAmountInr: String,
    val billingCycle: String,
    val feeCategory: String = "OTHER",
    val description: String? = null,
)

@Serializable
data class UpdateFeeTypeRequestDto(
    val name: String? = null,
    val defaultAmountInr: String? = null,
    val billingCycle: String? = null,
    val feeCategory: String? = null,
    val description: String? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class MasterFeeSummaryDto(
    val currencyCode: String = "INR",
    val totalAssessedInr: String,
    val totalExpectedInr: String = "0.00",
    val totalCollectedInr: String,
    val totalOutstandingInr: String,
    val pendingCount: Int,
    val partialCount: Int = 0,
    val partialCollectedInr: String = "0.00",
    val waivedCount: Int = 0,
    val waivedAmountInr: String = "0.00",
    val monthlyCollectionInr: String = "0.00",
)

@Serializable
data class MasterFeeAssessmentItemDto(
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
    val notes: String? = null,
)

@Serializable
data class MasterFeesOverviewDto(
    val summary: MasterFeeSummaryDto,
    val items: List<MasterFeeAssessmentItemDto> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false,
)

@Serializable
data class CreateFeeAssessmentRequestDto(
    val membershipId: String,
    val feeTypeId: String,
    val billingPeriod: String,
    val billingPeriodStart: String,
    val billingPeriodEnd: String,
    val dueDate: String,
    val amountDueInr: String,
    val notes: String? = null,
)

@Serializable
data class RecordManualPaymentRequestDto(
    val amountReceivedInr: String,
    val notes: String? = null,
    val waiveRemaining: Boolean = false,
    val paymentMethod: String = "CASH",
    val paymentDate: String? = null,
    val referenceNote: String? = null,
)

@Serializable
data class MasterFeePaymentOutcomeDto(
    val id: String,
    val status: String,
    val amountDueInr: String = "0.00",
    val amountReceivedInr: String,
    val outstandingBalanceInr: String,
    val paymentId: String? = null,
    val receiptId: String? = null,
    val receiptNumber: String? = null,
    val paymentMethod: String = "CASH",
    val paymentDate: String? = null,
    val deltaPaidInr: String = "0.00",
)

@Serializable
data class MasterFeePaymentItemDto(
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
    val referenceNote: String? = null,
    val remarks: String? = null,
    val isWaiver: Boolean = false,
    val recordedByName: String,
    val receiptId: String? = null,
    val receiptNumber: String? = null,
    val recordedAt: String,
)

@Serializable
data class FeeReceiptDetailDto(
    val id: String,
    val receiptNumber: String,
    val currencyCode: String = "INR",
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
    val studentPhone: String? = null,
    val dojoName: String,
    val dojoCode: String,
    val dojoAddress: String? = null,
    val issuedByName: String,
    val referenceNote: String? = null,
    val remarks: String? = null,
    val isWaiver: Boolean = false,
    val issuedAt: String,
)

@Serializable
data class FeeReportSummaryDto(
    val totalExpectedInr: String = "0.00",
    val totalCollectedInr: String = "0.00",
    val totalOutstandingInr: String = "0.00",
    val paymentCount: Int = 0,
    val paidCount: Int = 0,
    val pendingCount: Int = 0,
    val partialCount: Int = 0,
    val waivedCount: Int = 0,
)

@Serializable
data class MonthlyCollectionPointDto(
    val month: String,
    val collectedInr: String,
)

@Serializable
data class PaymentMethodCollectionDto(
    val paymentMethod: String,
    val collectedInr: String,
)

@Serializable
data class MonthlyFeeReportDto(
    val currencyCode: String = "INR",
    val summary: FeeReportSummaryDto = FeeReportSummaryDto(),
    val monthlyCollections: List<MonthlyCollectionPointDto> = emptyList(),
    val methodBreakdown: List<PaymentMethodCollectionDto> = emptyList(),
    val csvContent: String = "",
)

@Serializable
data class FeeHistoryEntryDto(
    val id: String,
    val previousStatus: String? = null,
    val newStatus: String,
    val newAmountReceivedInr: String,
    val deltaReceivedInr: String,
    val reason: String? = null,
    val recordedAt: String,
)

@Serializable
data class MasterEventItemDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val eventType: String,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isPublic: Boolean = false,
    val maxParticipants: Int? = null,
    val registrationCount: Int = 0,
)

@Serializable
data class CreateMasterEventRequestDto(
    val title: String,
    val description: String? = null,
    val eventType: String,
    val location: String? = null,
    val startsAt: String,
    val endsAt: String,
    val isPublic: Boolean = false,
    val maxParticipants: Int? = null,
)

@Serializable
data class UpdateMasterEventRequestDto(
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val isPublic: Boolean? = null,
)

@Serializable
data class MasterEventRegistrationItemDto(
    val registrationId: String,
    val membershipId: String,
    val membershipNumber: String,
    val studentName: String,
    val status: String,
    val registeredAt: String,
)

@Serializable
data class MasterTournamentSummaryDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val venue: String? = null,
    val tournamentDate: String,
    val isPublic: Boolean = false,
    val status: String,
    val categoryCount: Int = 0,
    val participantCount: Int = 0,
)

@Serializable
data class CreateMasterTournamentRequestDto(
    val title: String,
    val description: String? = null,
    val venue: String? = null,
    val tournamentDate: String,
    val isPublic: Boolean = false,
)

@Serializable
data class TournamentJudgeDto(
    val assignmentId: String,
    val judgeUserId: String,
    val judgeName: String,
    val judgeSlot: Int,
    val isCurrentUser: Boolean = false,
)

@Serializable
data class TournamentScoreEntryDto(
    val judgeAssignmentId: String,
    val rawScore: String,
)

@Serializable
data class TournamentCalculatedResultDto(
    val judgeCount: Int,
    val droppedLowestScore: String,
    val droppedHighestScore: String,
    val finalScore: String,
)

@Serializable
data class TournamentParticipantDetailDto(
    val participantId: String,
    val membershipId: String,
    val studentName: String,
    val membershipNumber: String,
    val scoresCount: Int = 0,
    val scores: List<TournamentScoreEntryDto> = emptyList(),
    val result: TournamentCalculatedResultDto? = null,
)

@Serializable
data class TournamentCategoryDetailDto(
    val id: String,
    val categoryType: String,
    val kobudoEquipment: String? = null,
    val divisionName: String,
    val ageGroup: String? = null,
    val beltGroup: String? = null,
    val judges: List<TournamentJudgeDto> = emptyList(),
    val participants: List<TournamentParticipantDetailDto> = emptyList(),
)

@Serializable
data class MasterTournamentDetailDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val venue: String? = null,
    val tournamentDate: String,
    val isPublic: Boolean = false,
    val status: String,
    val categories: List<TournamentCategoryDetailDto> = emptyList(),
)

@Serializable
data class CreateTournamentCategoryRequestDto(
    val categoryType: String,
    val kobudoEquipment: String? = null,
    val divisionName: String,
    val ageGroup: String? = null,
    val beltGroup: String? = null,
)

@Serializable
data class RegisterTournamentParticipantRequestDto(
    val categoryId: String,
    val membershipId: String,
)

@Serializable
data class AssignJudgeSlotRequestDto(
    val categoryId: String,
    val judgeUserId: String,
    val judgeSlot: Int,
)

@Serializable
data class SubmitJudgeScoreRequestDto(
    val categoryId: String,
    val participantId: String,
    val rawScore: Double,
)

@Serializable
data class SubmitJudgeScoreResponseDto(
    val scoreId: String,
    val rawScore: String,
    val calculatedResult: TournamentCalculatedResultDto? = null,
)

@Serializable
data class MasterStudentReportDto(
    val totalRegistered: Int = 0,
    val active: Int = 0,
    val suspended: Int = 0,
    val inactive: Int = 0,
)

@Serializable
data class MasterAttendanceReportDto(
    val totalRecords: Int = 0,
    val presentOrLate: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class MasterGradingReportDto(
    val totalGradings: Int = 0,
    val passed: Int = 0,
    val failedOrPending: Int = 0,
)

@Serializable
data class MasterFeeReportDto(
    val currencyCode: String = "INR",
    val totalAssessedInr: String = "0.00",
    val totalCollectedInr: String = "0.00",
    val totalOutstandingInr: String = "0.00",
)

@Serializable
data class MasterEventTournamentReportDto(
    val totalDojoEvents: Int = 0,
    val totalHostedTournaments: Int = 0,
)

@Serializable
data class MasterReportsDto(
    val studentReport: MasterStudentReportDto,
    val attendanceReport: MasterAttendanceReportDto,
    val gradingReport: MasterGradingReportDto,
    val feeReport: MasterFeeReportDto,
    val eventTournamentReport: MasterEventTournamentReportDto,
)

@Serializable
data class MasterAnnouncementItemDto(
    val id: String,
    val title: String,
    val body: String,
    val isPublic: Boolean = false,
    val targetRole: String? = null,
    val publishedAt: String,
    val expiresAt: String? = null,
)

@Serializable
data class CreateMasterAnnouncementRequestDto(
    val title: String,
    val body: String,
    val isPublic: Boolean = false,
    val targetRole: String? = null,
    val expiresAt: String? = null,
)

@Serializable
data class MasterDojoSettingsDto(
    val dojoId: String,
    val name: String,
    val code: String,
    val address: String? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String = "India",
    val timezone: String = "Asia/Kolkata",
    val currencyCode: String = "INR",
    val attendanceGraceMinutes: Int = 15,
    val allowPublicRegistration: Boolean = true,
)

@Serializable
data class UpdateDojoSettingsRequestDto(
    val address: String? = null,
    val city: String? = null,
    val state: String? = null,
    val timezone: String? = null,
    val attendanceGraceMinutes: Int? = null,
    val allowPublicRegistration: Boolean? = null,
)

@Serializable
data class MasterAuditLogItemDto(
    val id: String,
    val actorUserId: String? = null,
    val actorRole: String? = null,
    val action: String,
    val entityType: String,
    val entityId: String? = null,
    val metadata: JsonElement? = null,
    val createdAt: String,
)
