package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.CreateGmAnnouncementRequestDto
import com.koms.app.core.network.CreateGmDojoRequestDto
import com.koms.app.core.network.CreateGmMasterAssignmentRequestDto
import com.koms.app.core.network.GmAnnouncementDto
import com.koms.app.core.network.GmDojoItemDto
import com.koms.app.core.network.GmFeeSummaryDto
import com.koms.app.core.network.GmOrganisationDetailDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.ReassignGmMasterRequestDto
import com.koms.app.core.network.RevokeGmMasterRequestDto
import com.koms.app.core.network.UpdateGmAnnouncementRequestDto
import com.koms.app.core.network.UpdateGmDojoRequestDto
import com.koms.app.core.network.UpdateGmDojoStatusRequestDto
import com.koms.app.core.network.UpdateGmSettingsRequestDto
import com.koms.app.core.network.UpdateOrganisationRequestDto
import com.koms.app.domain.model.GmAnalyticsData
import com.koms.app.domain.model.GmAnnouncement
import com.koms.app.domain.model.GmAuditLogEntry
import com.koms.app.domain.model.GmDashboardData
import com.koms.app.domain.model.GmDashboardStats
import com.koms.app.domain.model.GmDojoComparison
import com.koms.app.domain.model.GmDojoDetailData
import com.koms.app.domain.model.GmDojoDistributionItem
import com.koms.app.domain.model.GmDojoItem
import com.koms.app.domain.model.GmDojoMasterInfo
import com.koms.app.domain.model.GmEligibleUser
import com.koms.app.domain.model.GmFeeSummary
import com.koms.app.domain.model.GmMasterAssignmentItem
import com.koms.app.domain.model.GmMonthlyGrowthPoint
import com.koms.app.domain.model.GmOrganisation
import com.koms.app.domain.model.GmRecentAnnouncement
import com.koms.app.domain.model.GmRecentAudit
import com.koms.app.domain.model.GmRecentDojo
import com.koms.app.domain.model.GmRecentMasterAssignment
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.GrandMasterPortalRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GrandMasterPortalRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val authRepository: AuthRepository,
    private val errorParser: ApiErrorParser,
    private val dispatchers: DispatcherProvider,
) : GrandMasterPortalRepository {

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> = withContext(dispatchers.io) {
        try {
            Result.success(block())
        } catch (t: Throwable) {
            val apiError = errorParser.parse(t)
            if (apiError.statusCode == 401) {
                authRepository.logout()
            }
            Result.failure(ApiException(apiError))
        }
    }

    override suspend fun getDashboard(): Result<GmDashboardData> = safeCall {
        val dto = apiService.getGrandMasterDashboard()
        GmDashboardData(
            orgName = dto.organisation.name,
            orgShortName = dto.organisation.shortName,
            orgMotto = dto.organisation.motto,
            orgLogoUrl = dto.organisation.logoUrl,
            orgEmail = dto.organisation.contactEmail,
            orgPhone = dto.organisation.officialPhone,
            orgActive = dto.organisation.isActive,
            stats = GmDashboardStats(
                totalDojos = dto.stats.totalDojos,
                activeDojos = dto.stats.activeDojos,
                inactiveDojos = dto.stats.inactiveDojos,
                activeStudents = dto.stats.activeStudents,
                totalStudents = dto.stats.totalStudents,
                totalMasters = dto.stats.totalMasters,
                totalSeniors = dto.stats.totalSeniors,
                pendingApplications = dto.stats.pendingApplications,
                upcomingEvents = dto.stats.upcomingEvents,
                overallAttendancePercent = dto.stats.overallAttendancePercent,
            ),
            monthlyGrowth = dto.analytics.monthlyGrowth.map {
                GmMonthlyGrowthPoint(month = it.month, newMembers = it.newMembers)
            },
            dojoDistribution = dto.analytics.dojoDistribution.map {
                GmDojoDistributionItem(
                    dojoId = it.dojoId,
                    dojoName = it.dojoName,
                    dojoCode = it.dojoCode,
                    isActive = it.isActive,
                    activeStudents = it.activeStudents,
                    attendancePercent = it.attendancePercent,
                )
            },
            feeSummary = dto.analytics.feeSummary.toDomain(),
            recentDojos = dto.recentActivity.dojos.map {
                GmRecentDojo(it.id, it.name, it.code, it.city, it.isActive, it.createdAt)
            },
            recentMasterAssignments = dto.recentActivity.masterAssignments.map {
                GmRecentMasterAssignment(
                    assignmentId = it.assignmentId,
                    masterName = it.masterName,
                    dojoName = it.dojoName,
                    dojoCode = it.dojoCode,
                    isActive = it.isActive,
                    assignedAt = it.assignedAt,
                )
            },
            recentAnnouncements = dto.recentActivity.announcements.map {
                GmRecentAnnouncement(it.id, it.title, it.category, it.status, it.isPublic, it.publishedAt)
            },
            recentAudits = dto.recentActivity.auditLogs.map {
                GmRecentAudit(it.id, it.action, it.entityType, it.actorName, it.actorRole, it.dojoName, it.createdAt)
            },
        )
    }

    override suspend fun getOrganisation(): Result<GmOrganisation> = safeCall {
        apiService.getGrandMasterOrganisation().toDomain()
    }

    override suspend fun updateOrganisation(
        name: String?,
        shortName: String?,
        description: String?,
        karateStyle: String?,
        kobudoAffiliation: String?,
        motto: String?,
        primaryContact: String?,
        contactEmail: String?,
        officialPhone: String?,
        officialAddress: String?,
        website: String?,
        logoUrl: String?,
    ): Result<GmOrganisation> = safeCall {
        apiService.updateGrandMasterOrganisation(
            UpdateOrganisationRequestDto(
                name = name?.trim()?.takeIf { it.isNotEmpty() },
                shortName = shortName?.trim(),
                description = description?.trim(),
                karateStyle = karateStyle?.trim(),
                kobudoAffiliation = kobudoAffiliation?.trim(),
                motto = motto?.trim(),
                primaryContact = primaryContact?.trim(),
                contactEmail = contactEmail?.trim()?.takeIf { it.isNotEmpty() },
                officialPhone = officialPhone?.trim(),
                officialAddress = officialAddress?.trim(),
                website = website?.trim()?.takeIf { it.isNotEmpty() },
                logoUrl = logoUrl?.trim()?.takeIf { it.isNotEmpty() },
            ),
        ).toDomain()
    }

    override suspend fun listDojos(
        query: String?,
        status: String,
        sort: String,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<GmDojoItem>> = safeCall {
        val dto = apiService.getGrandMasterDojos(
            query = query?.trim()?.takeIf { it.isNotEmpty() },
            status = status,
            sort = sort,
            page = page,
            limit = limit,
        )
        PaginatedList(
            items = dto.items.map { it.toDomain() },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        )
    }

    override suspend fun createDojo(
        name: String,
        code: String,
        branchIdentifier: String?,
        address: String?,
        city: String?,
        district: String?,
        state: String?,
        pinCode: String?,
        contactNumber: String?,
        email: String?,
        coverImageUrl: String?,
        trainingInfo: String?,
    ): Result<GmDojoItem> = safeCall {
        apiService.createGrandMasterDojo(
            CreateGmDojoRequestDto(
                name = name.trim(),
                code = code.trim().uppercase(),
                branchIdentifier = branchIdentifier?.trim()?.takeIf { it.isNotEmpty() },
                address = address?.trim()?.takeIf { it.isNotEmpty() },
                city = city?.trim()?.takeIf { it.isNotEmpty() },
                district = district?.trim()?.takeIf { it.isNotEmpty() },
                state = state?.trim()?.takeIf { it.isNotEmpty() },
                pinCode = pinCode?.trim()?.takeIf { it.isNotEmpty() },
                contactNumber = contactNumber?.trim()?.takeIf { it.isNotEmpty() },
                email = email?.trim()?.takeIf { it.isNotEmpty() },
                coverImageUrl = coverImageUrl?.trim()?.takeIf { it.isNotEmpty() },
                trainingInfo = trainingInfo?.trim()?.takeIf { it.isNotEmpty() },
                isActive = true,
            ),
        ).toDomain()
    }

    override suspend fun getDojoDetail(dojoId: String): Result<GmDojoDetailData> = safeCall {
        val dto = apiService.getGrandMasterDojoDetail(dojoId)
        GmDojoDetailData(
            dojo = dto.dojo.toDomain(),
            masters = dto.masters.map {
                GmDojoMasterInfo(
                    assignmentId = it.assignmentId,
                    userId = it.userId,
                    fullName = it.fullName,
                    email = it.email,
                    phone = it.phone,
                    assignedAt = it.assignedAt,
                )
            },
            activeStudents = dto.summary.activeStudents,
            totalStudents = dto.summary.totalStudents,
            inactiveStudents = dto.summary.inactiveStudents,
            pendingApplications = dto.summary.pendingApplications,
            activeSeniors = dto.summary.activeSeniors,
            attendanceRecordsTotal = dto.summary.attendanceRecordsTotal,
            attendancePercent = dto.summary.attendancePercent,
            outstandingFeesInr = dto.summary.outstandingFeesInr,
            recentActivity = dto.recentActivity.map {
                GmRecentAudit(it.id, it.action, it.entityType, it.actorName, it.actorRole, it.dojoName, it.createdAt)
            },
        )
    }

    override suspend fun updateDojo(
        dojoId: String,
        name: String?,
        branchIdentifier: String?,
        address: String?,
        city: String?,
        district: String?,
        state: String?,
        pinCode: String?,
        contactNumber: String?,
        email: String?,
        coverImageUrl: String?,
        trainingInfo: String?,
    ): Result<GmDojoItem> = safeCall {
        apiService.updateGrandMasterDojo(
            dojoId = dojoId,
            request = UpdateGmDojoRequestDto(
                name = name?.trim()?.takeIf { it.isNotEmpty() },
                branchIdentifier = branchIdentifier?.trim(),
                address = address?.trim(),
                city = city?.trim(),
                district = district?.trim(),
                state = state?.trim(),
                pinCode = pinCode?.trim(),
                contactNumber = contactNumber?.trim(),
                email = email?.trim()?.takeIf { it.isNotEmpty() },
                coverImageUrl = coverImageUrl?.trim()?.takeIf { it.isNotEmpty() },
                trainingInfo = trainingInfo?.trim(),
            ),
        ).toDomain()
    }

    override suspend fun setDojoStatus(
        dojoId: String,
        isActive: Boolean,
        reason: String?,
    ): Result<Boolean> = safeCall {
        apiService.updateGrandMasterDojoStatus(
            dojoId = dojoId,
            request = UpdateGmDojoStatusRequestDto(
                isActive = isActive,
                reason = reason?.trim()?.takeIf { it.isNotEmpty() },
            ),
        ).isActive
    }

    override suspend fun listMasters(
        query: String?,
        status: String,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<GmMasterAssignmentItem>> = safeCall {
        val dto = apiService.getGrandMasterMasters(
            query = query?.trim()?.takeIf { it.isNotEmpty() },
            status = status,
            page = page,
            limit = limit,
        )
        PaginatedList(
            items = dto.items.map {
                GmMasterAssignmentItem(
                    assignmentId = it.assignmentId,
                    userId = it.userId,
                    fullName = it.fullName,
                    email = it.email,
                    phone = it.phone,
                    dojoId = it.dojoId,
                    dojoName = it.dojoName,
                    dojoCode = it.dojoCode,
                    isActive = it.isActive,
                    assignedAt = it.assignedAt,
                    revokedAt = it.revokedAt,
                    revocationReason = it.revocationReason,
                    assignedByName = it.assignedByName,
                )
            },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        )
    }

    override suspend fun listEligibleUsers(
        query: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<GmEligibleUser>> = safeCall {
        val dto = apiService.getGrandMasterEligibleUsers(
            query = query?.trim()?.takeIf { it.isNotEmpty() },
            page = page,
            limit = limit,
        )
        PaginatedList(
            items = dto.items.map { u ->
                GmEligibleUser(
                    userId = u.userId,
                    fullName = u.fullName,
                    email = u.email,
                    phone = u.phone,
                    currentRolesSummary = u.currentRoles.joinToString(", ") {
                        if (it.dojoName != null) "${it.role} (${it.dojoName})" else it.role
                    }.ifBlank { "No active role" },
                )
            },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        )
    }

    override suspend fun assignMaster(userId: String, dojoId: String): Result<String> = safeCall {
        val res = apiService.createGrandMasterAssignment(
            CreateGmMasterAssignmentRequestDto(userId = userId, dojoId = dojoId),
        )
        "${res.fullName} assigned as Master of ${res.dojoName}."
    }

    override suspend fun reassignMaster(
        assignmentId: String,
        targetDojoId: String,
        reason: String?,
    ): Result<String> = safeCall {
        val res = apiService.reassignGrandMaster(
            assignmentId = assignmentId,
            request = ReassignGmMasterRequestDto(
                targetDojoId = targetDojoId,
                reason = reason?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
        "${res.fullName} reassigned to ${res.dojoName}."
    }

    override suspend fun revokeMaster(assignmentId: String, reason: String?): Result<String> = safeCall {
        apiService.revokeGrandMasterAssignment(
            assignmentId = assignmentId,
            request = RevokeGmMasterRequestDto(reason = reason?.trim()?.takeIf { it.isNotEmpty() }),
        )
        "Master assignment revoked. Historical records preserved."
    }

    override suspend fun listAnnouncements(
        status: String,
        query: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<GmAnnouncement>> = safeCall {
        val dto = apiService.getGrandMasterAnnouncements(
            status = status,
            query = query?.trim()?.takeIf { it.isNotEmpty() },
            page = page,
            limit = limit,
        )
        PaginatedList(
            items = dto.items.map { it.toDomain() },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        )
    }

    override suspend fun createAnnouncement(
        title: String,
        body: String,
        category: String,
        status: String,
        isPublic: Boolean,
        targetRoles: List<String>,
        targetDojoIds: List<String>,
    ): Result<GmAnnouncement> = safeCall {
        apiService.createGrandMasterAnnouncement(
            CreateGmAnnouncementRequestDto(
                title = title.trim(),
                body = body.trim(),
                category = category,
                status = status,
                isPublic = isPublic,
                targetRoles = targetRoles,
                targetDojoIds = targetDojoIds,
            ),
        ).toDomain()
    }

    override suspend fun updateAnnouncementStatus(
        announcementId: String,
        status: String,
        isPublic: Boolean?,
    ): Result<GmAnnouncement> = safeCall {
        apiService.updateGrandMasterAnnouncement(
            announcementId = announcementId,
            request = UpdateGmAnnouncementRequestDto(status = status, isPublic = isPublic),
        ).toDomain()
    }

    override suspend fun getFullAnalytics(dojoId: String?): Result<GmAnalyticsData> = safeCall {
        coroutineScope {
            val overviewDeferred = async { apiService.getGrandMasterAnalyticsOverview(dojoId = dojoId) }
            val dojosDeferred = async { apiService.getGrandMasterAnalyticsDojos() }
            val attendanceDeferred = async { apiService.getGrandMasterAnalyticsAttendance(dojoId = dojoId) }
            val feesDeferred = async { apiService.getGrandMasterAnalyticsFees(dojoId = dojoId) }

            val overview = overviewDeferred.await()
            val dojos = dojosDeferred.await()
            val attendance = attendanceDeferred.await()
            val fees = feesDeferred.await()

            GmAnalyticsData(
                totalDojos = overview.totalDojos,
                activeDojos = overview.activeDojos,
                inactiveDojos = overview.inactiveDojos,
                activeMemberships = overview.memberships.active,
                suspendedMemberships = overview.memberships.suspended,
                transferredMemberships = overview.memberships.transferred,
                inactiveMemberships = overview.memberships.inactive,
                monthlyRegistrations = overview.monthlyRegistrations.map {
                    GmMonthlyGrowthPoint(month = it.month, newMembers = it.count)
                },
                gradingTotal = overview.gradingSummary.totalAssessments,
                gradingPassed = overview.gradingSummary.passed,
                gradingFailed = overview.gradingSummary.failed,
                beltDistribution = overview.beltDistribution.map { it.beltName to it.count },
                upcomingEvents = overview.upcomingEvents,
                upcomingTournaments = overview.upcomingTournaments,
                dojoComparison = dojos.items.map {
                    GmDojoComparison(
                        dojoId = it.dojoId,
                        dojoName = it.dojoName,
                        dojoCode = it.dojoCode,
                        city = it.city,
                        isActive = it.isActive,
                        activeStudents = it.activeStudents,
                        totalStudents = it.totalStudents,
                        attendancePercent = it.attendancePercent,
                        totalFeesDueInr = it.totalFeesDueInr,
                        totalFeesReceivedInr = it.totalFeesReceivedInr,
                        outstandingFeesInr = it.outstandingFeesInr,
                    )
                },
                attendanceTotalRecords = attendance.totalRecords,
                attendanceOverallPercent = attendance.overallPercent,
                attendancePresent = attendance.statusBreakdown.PRESENT,
                attendanceAbsent = attendance.statusBreakdown.ABSENT,
                attendanceLate = attendance.statusBreakdown.LATE,
                attendanceExcused = attendance.statusBreakdown.EXCUSED,
                attendanceTrends = attendance.monthlyTrends.map { it.month to it.attendancePercent },
                feeSummary = fees.toDomain(),
            )
        }
    }

    override suspend fun listAuditLogs(
        query: String?,
        action: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<GmAuditLogEntry>> = safeCall {
        val dto = apiService.getGrandMasterAuditLogs(
            query = query?.trim()?.takeIf { it.isNotEmpty() },
            action = action?.trim()?.takeIf { it.isNotEmpty() },
            page = page,
            limit = limit,
        )
        PaginatedList(
            items = dto.items.map { item ->
                val metaSummary = item.metadata.entries.joinToString(" • ") { (k, v) ->
                    val valStr = if (v is JsonPrimitive) v.content else v.toString()
                    "$k: $valStr"
                }
                GmAuditLogEntry(
                    id = item.id,
                    action = item.action,
                    entityType = item.entityType,
                    entityId = item.entityId,
                    actorName = item.actorName,
                    actorRole = item.actorRole,
                    dojoName = item.dojoName,
                    metadataSummary = metaSummary,
                    createdAt = item.createdAt,
                )
            },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        )
    }

    override suspend fun getSettings(): Result<Map<String, String>> = safeCall {
        val dto = apiService.getGrandMasterSettings()
        dto.settings.mapValues { (_, v) -> if (v is JsonPrimitive) v.content else v.toString() }
    }

    override suspend fun updateSettings(settings: Map<String, String?>): Result<Map<String, String>> = safeCall {
        val dto = apiService.updateGrandMasterSettings(UpdateGmSettingsRequestDto(settings))
        dto.settings.mapValues { (_, v) -> if (v is JsonPrimitive) v.content else v.toString() }
    }

    private fun GmOrganisationDetailDto.toDomain() = GmOrganisation(
        id = id,
        name = name,
        slug = slug,
        shortName = shortName,
        description = description,
        karateStyle = karateStyle,
        kobudoAffiliation = kobudoAffiliation,
        motto = motto,
        primaryContact = primaryContact,
        contactEmail = contactEmail,
        officialPhone = officialPhone,
        officialAddress = officialAddress,
        website = website,
        logoUrl = logoUrl,
        isActive = isActive,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun GmDojoItemDto.toDomain() = GmDojoItem(
        id = id,
        name = name,
        code = code,
        branchIdentifier = branchIdentifier,
        address = address,
        city = city,
        district = district,
        state = state,
        pinCode = pinCode,
        country = country,
        contactNumber = contactNumber,
        email = email,
        coverImageUrl = coverImageUrl,
        trainingInfo = trainingInfo,
        isActive = isActive,
        activeStudentCount = activeStudentCount,
        assignedMasterId = assignedMasterId,
        assignedMasterName = assignedMasterName,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun GmFeeSummaryDto.toDomain() = GmFeeSummary(
        currencyCode = currencyCode,
        totalDueInr = totalDueInr,
        totalReceivedInr = totalReceivedInr,
        totalOutstandingInr = totalOutstandingInr,
        paidCount = paidCount,
        pendingCount = pendingCount,
        partialCount = partialCount,
        waivedCount = waivedCount,
    )

    private fun GmAnnouncementDto.toDomain() = GmAnnouncement(
        id = id,
        title = title,
        body = body,
        category = category,
        status = status,
        isPublic = isPublic,
        publishedByName = publishedByName,
        publishedAt = publishedAt,
        expiresAt = expiresAt,
        targetRoles = targetRoles,
        targetDojoNames = targetDojos.map { it.name },
        pushDeliveryStatus = pushDeliveryStatus,
    )
}
