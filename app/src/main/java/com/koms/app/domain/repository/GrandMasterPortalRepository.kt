package com.koms.app.domain.repository

import com.koms.app.domain.model.GmAnalyticsData
import com.koms.app.domain.model.GmAnnouncement
import com.koms.app.domain.model.GmAuditLogEntry
import com.koms.app.domain.model.GmDashboardData
import com.koms.app.domain.model.GmDojoDetailData
import com.koms.app.domain.model.GmDojoItem
import com.koms.app.domain.model.GmEligibleUser
import com.koms.app.domain.model.GmMasterAssignmentItem
import com.koms.app.domain.model.GmOrganisation
import com.koms.app.domain.model.PaginatedList

interface GrandMasterPortalRepository {
    suspend fun getDashboard(): Result<GmDashboardData>

    suspend fun getOrganisation(): Result<GmOrganisation>

    suspend fun updateOrganisation(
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
    ): Result<GmOrganisation>

    suspend fun listDojos(
        query: String? = null,
        status: String = "all",
        sort: String = "name_asc",
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<GmDojoItem>>

    suspend fun createDojo(
        name: String,
        code: String,
        branchIdentifier: String? = null,
        address: String? = null,
        city: String? = null,
        district: String? = null,
        state: String? = null,
        pinCode: String? = null,
        contactNumber: String? = null,
        email: String? = null,
        coverImageUrl: String? = null,
        trainingInfo: String? = null,
    ): Result<GmDojoItem>

    suspend fun getDojoDetail(dojoId: String): Result<GmDojoDetailData>

    suspend fun updateDojo(
        dojoId: String,
        name: String? = null,
        branchIdentifier: String? = null,
        address: String? = null,
        city: String? = null,
        district: String? = null,
        state: String? = null,
        pinCode: String? = null,
        contactNumber: String? = null,
        email: String? = null,
        coverImageUrl: String? = null,
        trainingInfo: String? = null,
    ): Result<GmDojoItem>

    suspend fun setDojoStatus(
        dojoId: String,
        isActive: Boolean,
        reason: String? = null,
    ): Result<Boolean>

    suspend fun listMasters(
        query: String? = null,
        status: String = "active",
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<GmMasterAssignmentItem>>

    suspend fun listEligibleUsers(
        query: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<GmEligibleUser>>

    suspend fun assignMaster(userId: String, dojoId: String): Result<String>

    suspend fun reassignMaster(assignmentId: String, targetDojoId: String, reason: String? = null): Result<String>

    suspend fun revokeMaster(assignmentId: String, reason: String? = null): Result<String>

    suspend fun listAnnouncements(
        status: String = "ALL",
        query: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<GmAnnouncement>>

    suspend fun createAnnouncement(
        title: String,
        body: String,
        category: String,
        status: String,
        isPublic: Boolean,
        targetRoles: List<String>,
        targetDojoIds: List<String>,
    ): Result<GmAnnouncement>

    suspend fun updateAnnouncementStatus(
        announcementId: String,
        status: String,
        isPublic: Boolean? = null,
    ): Result<GmAnnouncement>

    suspend fun getFullAnalytics(dojoId: String? = null): Result<GmAnalyticsData>

    suspend fun listAuditLogs(
        query: String? = null,
        action: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<GmAuditLogEntry>>

    suspend fun getSettings(): Result<Map<String, String>>

    suspend fun updateSettings(settings: Map<String, String?>): Result<Map<String, String>>
}
