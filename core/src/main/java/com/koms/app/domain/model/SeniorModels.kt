package com.koms.app.domain.model

data class SeniorIdentity(
    val userId: String,
    val fullName: String,
    val email: String,
)

data class SeniorDashboardStats(
    val pendingApplications: Int,
    val activeStudents: Int,
    val todayAttendanceSessions: Int,
    val pendingFeeAssessments: Int,
)

data class SeniorDashboardData(
    val senior: SeniorIdentity,
    val dojo: MasterDojoSummary,
    val grantedPermissions: Set<String>,
    val statistics: SeniorDashboardStats,
)

data class SeniorStudentDetail(
    val membershipId: String,
    val userId: String,
    val membershipNumber: String,
    val status: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val karateStyleName: String?,
    val currentBeltName: String?,
    val joinedAtIso: String,
    val totalAttendanceSessions: Int,
    val presentAttendanceCount: Int,
    val attendancePercentage: Double,
)

data class SeniorFeesOverview(
    val summary: MasterFeeSummary,
    val feeTypes: List<MasterFeeType>,
    val assessments: PaginatedList<MasterFeeAssessment>,
)

data class SeniorGradingsOverview(
    val beltCatalog: List<MasterBeltCatalogItem>,
    val history: List<MasterGradingRecord>,
)

object SeniorPermission {
    const val APPLICATION_VIEW = "APPLICATION_VIEW"
    const val STUDENT_APPROVE = "STUDENT_APPROVE"
    const val STUDENT_VIEW = "STUDENT_VIEW"
    const val STUDENT_EDIT = "STUDENT_EDIT"
    const val ATTENDANCE_VIEW = "ATTENDANCE_VIEW"
    const val ATTENDANCE_MARK = "ATTENDANCE_MARK"
    const val ATTENDANCE_EDIT = "ATTENDANCE_EDIT"
    const val FEE_VIEW = "FEE_VIEW"
    const val FEE_RECORD = "FEE_RECORD"
    const val FEE_CONFIG = "FEE_CONFIG"
    const val GRADING_VIEW = "GRADING_VIEW"
    const val GRADING_RECORD = "GRADING_RECORD"
    const val EVENT_MANAGE = "EVENT_MANAGE"
    const val TOURNAMENT_SCORE = "TOURNAMENT_SCORE"
    const val ANNOUNCEMENT_PUBLISH = "ANNOUNCEMENT_PUBLISH"
    const val DOJO_SETTINGS_VIEW = "DOJO_SETTINGS_VIEW"
    const val REPORT_VIEW = "REPORT_VIEW"
}
