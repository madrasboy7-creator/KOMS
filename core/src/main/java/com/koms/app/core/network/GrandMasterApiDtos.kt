package com.koms.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GmOrganisationSummaryDto(
    val id: String,
    val name: String,
    val slug: String,
    val shortName: String? = null,
    val motto: String? = null,
    val logoUrl: String? = null,
    val contactEmail: String? = null,
    val officialPhone: String? = null,
    val isActive: Boolean = true,
)

@Serializable
data class GmOrganisationDetailDto(
    val id: String,
    val name: String,
    val slug: String,
    val shortName: String? = null,
    val description: String? = null,
    val karateStyle: String? = null,
    val kobudoAffiliation: String? = null,
    val motto: String? = null,
    val primaryContact: String? = null,
    val contactEmail: String? = null,
    val officialPhone: String? = null,
    val officialAddress: String? = null,
    val website: String? = null,
    val logoUrl: String? = null,
    val isActive: Boolean = true,
    val createdAt: String,
    val updatedAt: String,
)

@Serializable
data class UpdateOrganisationRequestDto(
    val name: String? = null,
    val shortName: String? = null,
    val description: String? = null,
    val karateStyle: String? = null,
    val kobudoAffiliation: String? = null,
    val motto: String? = null,
    val primaryContact: String? = null,
    val contactEmail: String? = null,
    val officialPhone: String? = null,
    val officialAddress: String? = null,
    val website: String? = null,
    val logoUrl: String? = null,
)

@Serializable
data class GmDashboardStatsDto(
    val totalDojos: Int = 0,
    val activeDojos: Int = 0,
    val inactiveDojos: Int = 0,
    val activeStudents: Int = 0,
    val totalStudents: Int = 0,
    val totalMasters: Int = 0,
    val totalSeniors: Int = 0,
    val pendingApplications: Int = 0,
    val upcomingEvents: Int = 0,
    val overallAttendancePercent: Double = 0.0,
)

@Serializable
data class GmMonthlyGrowthPointDto(
    val month: String,
    val newMembers: Int = 0,
)

@Serializable
data class GmDojoDistributionDto(
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val isActive: Boolean = true,
    val activeStudents: Int = 0,
    val attendancePercent: Double = 0.0,
)

@Serializable
data class GmFeeSummaryDto(
    val currencyCode: String = "INR",
    val totalDueInr: String = "0.00",
    val totalReceivedInr: String = "0.00",
    val totalOutstandingInr: String = "0.00",
    val paidCount: Int = 0,
    val pendingCount: Int = 0,
    val partialCount: Int = 0,
    val waivedCount: Int = 0,
)

@Serializable
data class GmDashboardAnalyticsDto(
    val monthlyGrowth: List<GmMonthlyGrowthPointDto> = emptyList(),
    val dojoDistribution: List<GmDojoDistributionDto> = emptyList(),
    val feeSummary: GmFeeSummaryDto = GmFeeSummaryDto(),
)

@Serializable
data class GmRecentDojoDto(
    val id: String,
    val name: String,
    val code: String,
    val city: String? = null,
    val isActive: Boolean = true,
    val createdAt: String,
)

@Serializable
data class GmRecentMasterAssignmentDto(
    val assignmentId: String,
    val masterUserId: String,
    val masterName: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoCode: String? = null,
    val isActive: Boolean = true,
    val assignedAt: String,
)

@Serializable
data class GmRecentAnnouncementDto(
    val id: String,
    val title: String,
    val category: String? = null,
    val status: String = "PUBLISHED",
    val isPublic: Boolean = false,
    val publishedAt: String,
)

@Serializable
data class GmRecentAuditDto(
    val id: String,
    val action: String,
    val entityType: String,
    val actorName: String,
    val actorRole: String? = null,
    val dojoName: String? = null,
    val createdAt: String,
)

@Serializable
data class GmRecentActivityDto(
    val dojos: List<GmRecentDojoDto> = emptyList(),
    val masterAssignments: List<GmRecentMasterAssignmentDto> = emptyList(),
    val announcements: List<GmRecentAnnouncementDto> = emptyList(),
    val auditLogs: List<GmRecentAuditDto> = emptyList(),
)

@Serializable
data class GmDashboardDto(
    val organisation: GmOrganisationSummaryDto,
    val stats: GmDashboardStatsDto,
    val analytics: GmDashboardAnalyticsDto,
    val recentActivity: GmRecentActivityDto,
)

@Serializable
data class GmDojoItemDto(
    val id: String,
    val name: String,
    val code: String,
    val branchIdentifier: String? = null,
    val address: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val country: String = "India",
    val contactNumber: String? = null,
    val email: String? = null,
    val coverImageUrl: String? = null,
    val trainingInfo: String? = null,
    val isActive: Boolean = true,
    val activeStudentCount: Int = 0,
    val assignedMasterId: String? = null,
    val assignedMasterName: String? = null,
    val createdAt: String,
    val updatedAt: String,
)

@Serializable
data class GmDojoMasterInfoDto(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val assignedAt: String,
)

@Serializable
data class GmDojoDetailSummaryDto(
    val activeStudents: Int = 0,
    val totalStudents: Int = 0,
    val inactiveStudents: Int = 0,
    val pendingApplications: Int = 0,
    val activeSeniors: Int = 0,
    val attendanceRecordsTotal: Int = 0,
    val attendancePercent: Double = 0.0,
    val outstandingFeesInr: String = "0.00",
)

@Serializable
data class GmDojoDetailDto(
    val dojo: GmDojoItemDto,
    val masters: List<GmDojoMasterInfoDto> = emptyList(),
    val summary: GmDojoDetailSummaryDto = GmDojoDetailSummaryDto(),
    val recentActivity: List<GmRecentAuditDto> = emptyList(),
)

@Serializable
data class CreateGmDojoRequestDto(
    val name: String,
    val code: String,
    val branchIdentifier: String? = null,
    val address: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val country: String = "India",
    val contactNumber: String? = null,
    val email: String? = null,
    val coverImageUrl: String? = null,
    val trainingInfo: String? = null,
    val isActive: Boolean = true,
)

@Serializable
data class UpdateGmDojoRequestDto(
    val name: String? = null,
    val branchIdentifier: String? = null,
    val address: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val country: String? = null,
    val contactNumber: String? = null,
    val email: String? = null,
    val coverImageUrl: String? = null,
    val trainingInfo: String? = null,
)

@Serializable
data class UpdateGmDojoStatusRequestDto(
    val isActive: Boolean,
    val reason: String? = null,
)

@Serializable
data class GmDojoStatusResponseDto(
    val id: String,
    val name: String,
    val code: String,
    val isActive: Boolean,
    val updatedAt: String,
)

@Serializable
data class GmMasterAssignmentDto(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val userIsActive: Boolean = true,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoCode: String? = null,
    val dojoIsActive: Boolean = true,
    val isActive: Boolean = true,
    val assignedAt: String,
    val revokedAt: String? = null,
    val revocationReason: String? = null,
    val assignedByName: String? = null,
)

@Serializable
data class GmEligibleRoleSummaryDto(
    val role: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
)

@Serializable
data class GmEligibleUserDto(
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val currentRoles: List<GmEligibleRoleSummaryDto> = emptyList(),
)

@Serializable
data class CreateGmMasterAssignmentRequestDto(
    val userId: String,
    val dojoId: String,
)

@Serializable
data class ReassignGmMasterRequestDto(
    val targetDojoId: String,
    val reason: String? = null,
)

@Serializable
data class RevokeGmMasterRequestDto(
    val reason: String? = null,
)

@Serializable
data class GmMasterAssignmentResultDto(
    val assignmentId: String,
    val previousAssignmentId: String? = null,
    val userId: String,
    val fullName: String,
    val email: String,
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val isActive: Boolean,
    val assignedAt: String,
)

@Serializable
data class GmMasterRevokeResultDto(
    val assignmentId: String,
    val isActive: Boolean,
    val revokedAt: String,
    val revocationReason: String? = null,
)

@Serializable
data class GmAnnouncementTargetDojoDto(
    val id: String,
    val name: String,
    val code: String,
)

@Serializable
data class GmAnnouncementDto(
    val id: String,
    val title: String,
    val shortDescription: String? = null,
    val body: String,
    val coverImageUrl: String? = null,
    val category: String? = null,
    val status: String = "PUBLISHED",
    val isPublic: Boolean = false,
    val publishedByName: String? = null,
    val publishedAt: String,
    val scheduledAt: String? = null,
    val expiresAt: String? = null,
    val createdAt: String? = null,
    val targetRoles: List<String> = emptyList(),
    val targetDojos: List<GmAnnouncementTargetDojoDto> = emptyList(),
    val pushDeliveryStatus: String? = null,
)

@Serializable
data class CreateGmAnnouncementRequestDto(
    val title: String,
    val shortDescription: String? = null,
    val body: String,
    val coverImageUrl: String? = null,
    val category: String? = "GENERAL",
    val status: String = "PUBLISHED",
    val isPublic: Boolean = false,
    val targetRoles: List<String> = emptyList(),
    val targetDojoIds: List<String> = emptyList(),
    val scheduledAt: String? = null,
    val expiresAt: String? = null,
)

@Serializable
data class UpdateGmAnnouncementRequestDto(
    val title: String? = null,
    val shortDescription: String? = null,
    val body: String? = null,
    val coverImageUrl: String? = null,
    val category: String? = null,
    val status: String? = null,
    val isPublic: Boolean? = null,
    val scheduledAt: String? = null,
    val expiresAt: String? = null,
)

@Serializable
data class GmMembershipBreakdownDto(
    val active: Int = 0,
    val suspended: Int = 0,
    val transferred: Int = 0,
    val inactive: Int = 0,
)

@Serializable
data class GmMonthCountDto(
    val month: String,
    val count: Int = 0,
)

@Serializable
data class GmGradingSummaryDto(
    val totalAssessments: Int = 0,
    val passed: Int = 0,
    val failed: Int = 0,
)

@Serializable
data class GmBeltDistributionDto(
    val beltName: String,
    val rankOrder: Int = 0,
    val isDan: Boolean = false,
    val count: Int = 0,
)

@Serializable
data class GmOverviewAttendanceSummaryDto(
    val totalRecords: Int = 0,
    val eligibleRecords: Int = 0,
    val overallPercent: Double = 0.0,
    val statusBreakdown: GmAttendanceStatusBreakdownDto = GmAttendanceStatusBreakdownDto(),
)

@Serializable
data class GmAnalyticsOverviewDto(
    val totalDojos: Int = 0,
    val activeDojos: Int = 0,
    val inactiveDojos: Int = 0,
    val memberships: GmMembershipBreakdownDto = GmMembershipBreakdownDto(),
    val monthlyRegistrations: List<GmMonthCountDto> = emptyList(),
    val gradingSummary: GmGradingSummaryDto = GmGradingSummaryDto(),
    val attendanceSummary: GmOverviewAttendanceSummaryDto = GmOverviewAttendanceSummaryDto(),
    val feeSummary: GmFeeSummaryDto = GmFeeSummaryDto(),
    val beltDistribution: List<GmBeltDistributionDto> = emptyList(),
    val upcomingEvents: Int = 0,
    val upcomingTournaments: Int = 0,
)

@Serializable
data class GmDojoAnalyticsItemDto(
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val city: String? = null,
    val isActive: Boolean = true,
    val activeStudents: Int = 0,
    val totalStudents: Int = 0,
    val attendancePercent: Double = 0.0,
    val totalFeesDueInr: String = "0.00",
    val totalFeesReceivedInr: String = "0.00",
    val outstandingFeesInr: String = "0.00",
)

@Serializable
data class GmDojoAnalyticsListDto(
    val items: List<GmDojoAnalyticsItemDto> = emptyList(),
)

@Serializable
data class GmAttendanceStatusBreakdownDto(
    val PRESENT: Int = 0,
    val ABSENT: Int = 0,
    val LATE: Int = 0,
    val EXCUSED: Int = 0,
)

@Serializable
data class GmMonthlyAttendanceTrendDto(
    val month: String,
    val totalRecords: Int = 0,
    val presentEquivalent: Int = 0,
    val attendancePercent: Double = 0.0,
)

@Serializable
data class GmAttendanceAnalyticsDto(
    val totalRecords: Int = 0,
    val overallPercent: Double = 0.0,
    val statusBreakdown: GmAttendanceStatusBreakdownDto = GmAttendanceStatusBreakdownDto(),
    val monthlyTrends: List<GmMonthlyAttendanceTrendDto> = emptyList(),
)

@Serializable
data class GmAuditLogItemDto(
    val id: String,
    val action: String,
    val entityType: String,
    val entityId: String? = null,
    val actorUserId: String? = null,
    val actorName: String,
    val actorRole: String? = null,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoCode: String? = null,
    val metadata: Map<String, JsonElement> = emptyMap(),
    val createdAt: String,
)

@Serializable
data class GmSettingsResponseDto(
    val organisationId: String,
    val settings: Map<String, JsonElement> = emptyMap(),
)

@Serializable
data class UpdateGmSettingsRequestDto(
    val settings: Map<String, String?>,
)
