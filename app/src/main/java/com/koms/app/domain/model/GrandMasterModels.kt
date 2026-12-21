package com.koms.app.domain.model

data class GmOrganisation(
    val id: String,
    val name: String,
    val slug: String,
    val shortName: String?,
    val description: String?,
    val karateStyle: String?,
    val kobudoAffiliation: String?,
    val motto: String?,
    val primaryContact: String?,
    val contactEmail: String?,
    val officialPhone: String?,
    val officialAddress: String?,
    val website: String?,
    val logoUrl: String?,
    val isActive: Boolean,
    val createdAt: String,
    val updatedAt: String,
)

data class GmDashboardStats(
    val totalDojos: Int,
    val activeDojos: Int,
    val inactiveDojos: Int,
    val activeStudents: Int,
    val totalStudents: Int,
    val totalMasters: Int,
    val totalSeniors: Int,
    val pendingApplications: Int,
    val upcomingEvents: Int,
    val overallAttendancePercent: Double,
)

data class GmMonthlyGrowthPoint(
    val month: String,
    val newMembers: Int,
)

data class GmDojoDistributionItem(
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val isActive: Boolean,
    val activeStudents: Int,
    val attendancePercent: Double,
)

data class GmFeeSummary(
    val currencyCode: String,
    val totalDueInr: String,
    val totalReceivedInr: String,
    val totalOutstandingInr: String,
    val paidCount: Int,
    val pendingCount: Int,
    val partialCount: Int,
    val waivedCount: Int,
)

data class GmRecentDojo(
    val id: String,
    val name: String,
    val code: String,
    val city: String?,
    val isActive: Boolean,
    val createdAt: String,
)

data class GmRecentMasterAssignment(
    val assignmentId: String,
    val masterName: String,
    val dojoName: String?,
    val dojoCode: String?,
    val isActive: Boolean,
    val assignedAt: String,
)

data class GmRecentAnnouncement(
    val id: String,
    val title: String,
    val category: String?,
    val status: String,
    val isPublic: Boolean,
    val publishedAt: String,
)

data class GmRecentAudit(
    val id: String,
    val action: String,
    val entityType: String,
    val actorName: String,
    val actorRole: String?,
    val dojoName: String?,
    val createdAt: String,
)

data class GmDashboardData(
    val orgName: String,
    val orgShortName: String?,
    val orgMotto: String?,
    val orgLogoUrl: String?,
    val orgEmail: String?,
    val orgPhone: String?,
    val orgActive: Boolean,
    val stats: GmDashboardStats,
    val monthlyGrowth: List<GmMonthlyGrowthPoint>,
    val dojoDistribution: List<GmDojoDistributionItem>,
    val feeSummary: GmFeeSummary,
    val recentDojos: List<GmRecentDojo>,
    val recentMasterAssignments: List<GmRecentMasterAssignment>,
    val recentAnnouncements: List<GmRecentAnnouncement>,
    val recentAudits: List<GmRecentAudit>,
)

data class GmDojoItem(
    val id: String,
    val name: String,
    val code: String,
    val branchIdentifier: String?,
    val address: String?,
    val city: String?,
    val district: String?,
    val state: String?,
    val pinCode: String?,
    val country: String,
    val contactNumber: String?,
    val email: String?,
    val coverImageUrl: String?,
    val trainingInfo: String?,
    val isActive: Boolean,
    val activeStudentCount: Int,
    val assignedMasterId: String?,
    val assignedMasterName: String?,
    val createdAt: String,
    val updatedAt: String,
)

data class GmDojoMasterInfo(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val assignedAt: String,
)

data class GmDojoDetailData(
    val dojo: GmDojoItem,
    val masters: List<GmDojoMasterInfo>,
    val activeStudents: Int,
    val totalStudents: Int,
    val inactiveStudents: Int,
    val pendingApplications: Int,
    val activeSeniors: Int,
    val attendanceRecordsTotal: Int,
    val attendancePercent: Double,
    val outstandingFeesInr: String,
    val recentActivity: List<GmRecentAudit>,
)

data class GmMasterAssignmentItem(
    val assignmentId: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val dojoId: String?,
    val dojoName: String?,
    val dojoCode: String?,
    val isActive: Boolean,
    val assignedAt: String,
    val revokedAt: String?,
    val revocationReason: String?,
    val assignedByName: String?,
)

data class GmEligibleUser(
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String?,
    val currentRolesSummary: String,
)

data class GmAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val category: String?,
    val status: String,
    val isPublic: Boolean,
    val publishedByName: String?,
    val publishedAt: String,
    val expiresAt: String?,
    val targetRoles: List<String>,
    val targetDojoNames: List<String>,
    val pushDeliveryStatus: String?,
)

data class GmAnalyticsData(
    val totalDojos: Int,
    val activeDojos: Int,
    val inactiveDojos: Int,
    val activeMemberships: Int,
    val suspendedMemberships: Int,
    val transferredMemberships: Int,
    val inactiveMemberships: Int,
    val monthlyRegistrations: List<GmMonthlyGrowthPoint>,
    val gradingTotal: Int,
    val gradingPassed: Int,
    val gradingFailed: Int,
    val beltDistribution: List<Pair<String, Int>>,
    val upcomingEvents: Int,
    val upcomingTournaments: Int,
    val dojoComparison: List<GmDojoComparison>,
    val attendanceTotalRecords: Int,
    val attendanceOverallPercent: Double,
    val attendancePresent: Int,
    val attendanceAbsent: Int,
    val attendanceLate: Int,
    val attendanceExcused: Int,
    val attendanceTrends: List<Pair<String, Double>>,
    val feeSummary: GmFeeSummary,
)

data class GmDojoComparison(
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val city: String?,
    val isActive: Boolean,
    val activeStudents: Int,
    val totalStudents: Int,
    val attendancePercent: Double,
    val totalFeesDueInr: String,
    val totalFeesReceivedInr: String,
    val outstandingFeesInr: String,
)

data class GmAuditLogEntry(
    val id: String,
    val action: String,
    val entityType: String,
    val entityId: String?,
    val actorName: String,
    val actorRole: String?,
    val dojoName: String?,
    val metadataSummary: String,
    val createdAt: String,
)
