package com.koms.app

import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.GmAnalyticsData
import com.koms.app.domain.model.GmAnnouncement
import com.koms.app.domain.model.GmAuditLogEntry
import com.koms.app.domain.model.GmDashboardData
import com.koms.app.domain.model.GmDashboardStats
import com.koms.app.domain.model.GmDojoDetailData
import com.koms.app.domain.model.GmDojoItem
import com.koms.app.domain.model.GmEligibleUser
import com.koms.app.domain.model.GmFeeSummary
import com.koms.app.domain.model.GmMasterAssignmentItem
import com.koms.app.domain.model.GmOrganisation
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.dashboard.GrandMasterDashboardViewModel
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojosViewModel
import com.koms.management.navigation.ManagementDestinationResolver
import com.koms.management.navigation.ManagementRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GrandMasterPortalTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun grandMasterRoleRoutesToGrandMasterPortalOnly() {
        assertEquals(
            ManagementRoute.GrandMasterPortal,
            ManagementDestinationResolver.resolveStartDestination(PortalRole.GRAND_MASTER),
        )
        val masterSession = SessionState.Authenticated(
            AuthenticatedSession(
                userId = "u1",
                fullName = "Master",
                email = "m@koms.org",
                phone = null,
                portalRole = PortalRole.MASTER,
                organisationId = "o1",
                organisationName = "KOMS",
                dojoId = "d1",
                dojoName = "Dojo A",
                permissions = emptyList(),
                assignments = emptyList(),
            ),
        )
        assertFalse(masterSession.isAuthorisedFor(PortalRole.GRAND_MASTER))
    }

    @Test
    fun dashboardViewModelLoadsRealRepositoryMetrics() = runTest {
        val repo = FakeGrandMasterRepository()
        val authRepo = FakeAuthRepository(
            SessionState.Authenticated(
                AuthenticatedSession(
                    userId = "gm-1",
                    fullName = "Grand Master Test",
                    email = "gm@koms.org",
                    phone = null,
                    portalRole = PortalRole.GRAND_MASTER,
                    organisationId = "org-1",
                    organisationName = "Shorin-Ryu India",
                    dojoId = null,
                    dojoName = null,
                    permissions = emptyList(),
                    assignments = emptyList(),
                ),
            ),
        )
        val vm = GrandMasterDashboardViewModel(repo, authRepo)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.data)
        val data = requireNotNull(state.data)
        assertEquals(2, data.stats.totalDojos)
        assertEquals(42, data.stats.activeStudents)
        assertEquals("Grand Master Test", state.grandMasterName)
    }

    @Test
    fun dojosViewModelValidatesRequiredFieldsBeforeSubmitting() = runTest {
        val repo = FakeGrandMasterRepository()
        val vm = GrandMasterDojosViewModel(repo)
        advanceUntilIdle()

        vm.createDojo("", "", "", "", "", "", "", "", "", "")
        advanceUntilIdle()

        assertEquals("Dojo name and code are required.", vm.uiState.value.error)
        assertEquals(0, repo.createdDojoCount)

        vm.createDojo("Mass Dragon North", "MDD-N", "Chennai", "", "TN", "", "", "", "", "")
        advanceUntilIdle()

        assertEquals(1, repo.createdDojoCount)
        assertTrue(vm.uiState.value.message?.contains("MDD-N") == true)
    }

    private class FakeGrandMasterRepository : GrandMasterPortalRepository {
        var createdDojoCount = 0

        override suspend fun getDashboard(): Result<GmDashboardData> = Result.success(
            GmDashboardData(
                orgName = "Shorin-Ryu Karate-Do India",
                orgShortName = "MASS DRAGON",
                orgMotto = "Discipline · Strength · Internal Peace",
                orgLogoUrl = null,
                orgEmail = "hq@koms.org",
                orgPhone = "+919000000001",
                orgActive = true,
                stats = GmDashboardStats(2, 2, 0, 42, 45, 2, 3, 4, 1, 91.5),
                monthlyGrowth = emptyList(),
                dojoDistribution = emptyList(),
                feeSummary = GmFeeSummary("INR", "20000.00", "15000.00", "5000.00", 10, 3, 1, 0),
                recentDojos = emptyList(),
                recentMasterAssignments = emptyList(),
                recentAnnouncements = emptyList(),
                recentAudits = emptyList(),
            ),
        )

        override suspend fun getOrganisation(): Result<GmOrganisation> =
            Result.failure(UnsupportedOperationException())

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
        ): Result<GmOrganisation> = Result.failure(UnsupportedOperationException())

        override suspend fun listDojos(
            query: String?,
            status: String,
            sort: String,
            page: Int,
            limit: Int,
        ): Result<PaginatedList<GmDojoItem>> = Result.success(PaginatedList(emptyList(), 1, 20, 0, false))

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
        ): Result<GmDojoItem> {
            createdDojoCount++
            return Result.success(
                GmDojoItem(
                    id = "d-new",
                    name = name,
                    code = code.uppercase(),
                    branchIdentifier = branchIdentifier,
                    address = address,
                    city = city,
                    district = district,
                    state = state,
                    pinCode = pinCode,
                    country = "India",
                    contactNumber = contactNumber,
                    email = email,
                    coverImageUrl = coverImageUrl,
                    trainingInfo = trainingInfo,
                    isActive = true,
                    activeStudentCount = 0,
                    assignedMasterId = null,
                    assignedMasterName = null,
                    createdAt = "2026-12-21T00:00:00Z",
                    updatedAt = "2026-12-21T00:00:00Z",
                ),
            )
        }

        override suspend fun getDojoDetail(dojoId: String): Result<GmDojoDetailData> =
            Result.failure(UnsupportedOperationException())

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
        ): Result<GmDojoItem> = Result.failure(UnsupportedOperationException())

        override suspend fun setDojoStatus(
            dojoId: String,
            isActive: Boolean,
            reason: String?,
        ): Result<Boolean> = Result.success(isActive)

        override suspend fun listMasters(
            query: String?,
            status: String,
            page: Int,
            limit: Int,
        ): Result<PaginatedList<GmMasterAssignmentItem>> = Result.success(PaginatedList(emptyList(), 1, 20, 0, false))

        override suspend fun listEligibleUsers(
            query: String?,
            page: Int,
            limit: Int,
        ): Result<PaginatedList<GmEligibleUser>> = Result.success(PaginatedList(emptyList(), 1, 20, 0, false))

        override suspend fun assignMaster(userId: String, dojoId: String): Result<String> = Result.success("ok")

        override suspend fun reassignMaster(
            assignmentId: String,
            targetDojoId: String,
            reason: String?,
        ): Result<String> = Result.success("ok")

        override suspend fun revokeMaster(assignmentId: String, reason: String?): Result<String> = Result.success("ok")

        override suspend fun listAnnouncements(
            status: String,
            query: String?,
            page: Int,
            limit: Int,
        ): Result<PaginatedList<GmAnnouncement>> = Result.success(PaginatedList(emptyList(), 1, 20, 0, false))

        override suspend fun createAnnouncement(
            title: String,
            body: String,
            category: String,
            status: String,
            isPublic: Boolean,
            targetRoles: List<String>,
            targetDojoIds: List<String>,
        ): Result<GmAnnouncement> = Result.failure(UnsupportedOperationException())

        override suspend fun updateAnnouncementStatus(
            announcementId: String,
            status: String,
            isPublic: Boolean?,
        ): Result<GmAnnouncement> = Result.failure(UnsupportedOperationException())

        override suspend fun getFullAnalytics(dojoId: String?): Result<GmAnalyticsData> =
            Result.failure(UnsupportedOperationException())

        override suspend fun listAuditLogs(
            query: String?,
            action: String?,
            page: Int,
            limit: Int,
        ): Result<PaginatedList<GmAuditLogEntry>> = Result.success(PaginatedList(emptyList(), 1, 20, 0, false))

        override suspend fun getSettings(): Result<Map<String, String>> = Result.success(emptyMap())

        override suspend fun updateSettings(settings: Map<String, String?>): Result<Map<String, String>> =
            Result.success(emptyMap())
    }
}
