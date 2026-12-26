package com.koms.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class SeniorIdentityDto(
    val userId: String,
    val fullName: String,
    val email: String,
)

@Serializable
data class SeniorDashboardStatsDto(
    val pendingApplications: Int = 0,
    val activeStudents: Int = 0,
    val todayAttendanceSessions: Int = 0,
    val pendingFeeAssessments: Int = 0,
)

@Serializable
data class SeniorDashboardDto(
    val senior: SeniorIdentityDto,
    val dojo: MasterDojoHeaderDto,
    val grantedPermissions: List<String> = emptyList(),
    val statistics: SeniorDashboardStatsDto,
)

@Serializable
data class SeniorStudentAttendanceSummaryDto(
    val totalSessions: Int = 0,
    val presentCount: Int = 0,
    val attendancePercentage: Double = 0.0,
)

@Serializable
data class SeniorStudentDetailDto(
    val membershipId: String,
    val userId: String,
    val membershipNumber: String,
    val status: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val karateStyleName: String? = null,
    val currentBeltName: String? = null,
    val joinedAt: String,
    val attendanceSummary: SeniorStudentAttendanceSummaryDto,
)

@Serializable
data class SeniorMarkAttendanceResponseDto(
    val sessionId: String,
    val markedCount: Int,
)

@Serializable
data class SeniorFeesOverviewDto(
    val summary: MasterFeeSummaryDto,
    val feeTypes: List<MasterFeeTypeDto> = emptyList(),
    val items: List<MasterFeeAssessmentItemDto> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false,
)

@Serializable
data class SeniorFeeAssessmentCreatedDto(
    val id: String,
    val status: String,
    val amountDueInr: String,
)

@Serializable
data class SeniorFeePaymentUpdatedDto(
    val id: String,
    val status: String,
    val amountDueInr: String,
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
data class SeniorGradingsOverviewDto(
    val beltCatalog: List<MasterBeltCatalogItemDto> = emptyList(),
    val history: List<MasterGradingRecordItemDto> = emptyList(),
)

@Serializable
data class SeniorGradingRecordedDto(
    val id: String,
    val passed: Boolean,
)

@Serializable
data class SeniorAnnouncementCreatedDto(
    val id: String,
    val title: String,
)
