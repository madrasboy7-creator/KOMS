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
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CmsPageDetailDto
import com.koms.app.core.network.CmsPagesListDto
import com.koms.app.core.network.CmsRevisionsListDto
import com.koms.app.core.network.CmsSectionDto
import com.koms.app.core.network.DeleteResultDto
import com.koms.app.core.network.FcmOutboxDispatchResponseDto
import com.koms.app.core.network.GmCategoriesListDto
import com.koms.app.core.network.GmCategoryDto
import com.koms.app.core.network.GmCmsSummaryDto
import com.koms.app.core.network.GmMasterApplicationDetailDto
import com.koms.app.core.network.GmMasterApplicationsListDto
import com.koms.app.core.network.GmMasterApprovalStatsDto
import com.koms.app.core.network.GmMediaListDto
import com.koms.app.core.network.GmStylesListDto
import com.koms.app.core.network.GmUnpublishCmsResponseDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.MasterApplicationDecisionResponseDto
import com.koms.app.core.network.PublishCmsPageResponseDto
import com.koms.app.domain.model.PaginatedList
import com.koms.app.feature.grandmaster.cms.GrandMasterCategoriesStylesViewModel
import com.koms.app.feature.grandmaster.cms.GrandMasterCmsViewModel
import com.koms.app.feature.grandmaster.masterapprovals.GrandMasterMasterReviewViewModel
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.lang.reflect.Proxy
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
        val fakeApi = createProxyApiService { methodName, _ ->
            when (methodName) {
                "getGmCmsSummary" -> GmCmsSummaryDto(
                    publishedPages = 2,
                    draftPages = 1,
                    publishedSections = 4,
                    draftSections = 2,
                    activeAnnouncements = 3,
                    upcomingEvents = 1,
                    lastPublishedBy = "Grand Master Test",
                )
                "getGmMasterApplications" -> GmMasterApplicationsListDto(
                    stats = GmMasterApprovalStatsDto(
                        totalApplications = 10,
                        pendingApplications = 3,
                        approvedMasters = 5,
                        rejectedApplications = 1,
                        suspendedMasters = 1,
                    ),
                )
                else -> error("Unexpected API call: $methodName")
            }
        }
        val vm = GrandMasterDashboardViewModel(repo, authRepo, fakeApi)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.data)
        val data = requireNotNull(state.data)
        assertEquals(2, data.stats.totalDojos)
        assertEquals(42, data.stats.activeStudents)
        assertEquals("Grand Master Test", state.grandMasterName)
        assertEquals(4, state.cmsSummary?.publishedSections)
        assertEquals("Grand Master Test", state.cmsSummary?.lastPublishedBy)
        assertEquals(3, state.masterApprovalStats?.pendingApplications)
    }

    @Test
    fun cmsViewModelSaveDraftPublishAndUnpublishWorkflow() = runTest {
        var currentStatus = "DRAFT"
        val api = createProxyApiService { methodName, _ ->
            when (methodName) {
                "getGmCmsSummary" -> GmCmsSummaryDto(publishedSections = 2, draftSections = 1)
                "getGmCmsPages" -> CmsPagesListDto(availablePageKeys = listOf("home", "about"))
                "getGmCmsPage" -> CmsPageDetailDto(
                    id = "page-1",
                    exists = true,
                    pageKey = "home",
                    title = "KOMS Official Home",
                    status = currentStatus,
                    version = 1,
                    sections = listOf(CmsSectionDto(sectionKey = "hero_1", sectionType = "HERO", title = "Hero")),
                )
                "getGmCmsRevisions" -> CmsRevisionsListDto()
                "getGmMedia" -> GmMediaListDto()
                "saveGmCmsDraft" -> CmsPageDetailDto(id = "page-1", exists = true, pageKey = "home", title = "Updated Home", status = "DRAFT", version = 1)
                "publishGmCmsPage" -> {
                    currentStatus = "PUBLISHED"
                    PublishCmsPageResponseDto(pageKey = "home", status = "PUBLISHED", version = 2, publishedAt = "2026-12-23T00:00:00Z")
                }
                "unpublishGmCmsPage" -> {
                    currentStatus = "UNPUBLISHED"
                    GmUnpublishCmsResponseDto(pageKey = "home", status = "UNPUBLISHED")
                }
                else -> error("Unexpected CMS API call: $methodName")
            }
        }
        val vm = GrandMasterCmsViewModel(api, ApiErrorParser(Json { ignoreUnknownKeys = true }))
        advanceUntilIdle()

        assertEquals("KOMS Official Home", vm.uiState.value.title)
        vm.addSection("PROMO_BANNER")
        assertEquals(2, vm.uiState.value.sections.size)

        vm.saveDraft()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.message?.contains("Draft saved") == true)

        vm.publish()
        advanceUntilIdle()
        assertEquals("PUBLISHED", vm.uiState.value.status)

        vm.unpublish()
        advanceUntilIdle()
        assertEquals("UNPUBLISHED", vm.uiState.value.status)
    }

    @Test
    fun masterReviewViewModelValidatesRejectionCorrectionAndApprove() = runTest {
        var currentStatus = "PENDING"
        val api = createProxyApiService { methodName, _ ->
            when (methodName) {
                "getGmMasterApplicationDetail" -> GmMasterApplicationDetailDto(
                    id = "auth-1",
                    userId = "u-1",
                    applicationCode = "APP-2026-0001",
                    fullName = "Sensei Arun",
                    email = "arun@koms.org",
                    status = currentStatus,
                    accountActive = currentStatus == "APPROVED",
                )
                "approveGmMasterApplication" -> {
                    currentStatus = "APPROVED"
                    MasterApplicationDecisionResponseDto(
                        id = "auth-1",
                        status = "APPROVED",
                        masterCode = "MAS-0009",
                        dojoId = "dojo-1",
                        accountActive = true,
                        fcmDispatch = FcmOutboxDispatchResponseDto(
                            configured = false,
                            processed = 1,
                            sent = 0,
                            failed = 0,
                            status = "NOT_CONFIGURED",
                        ),
                    )
                }
                else -> error("Unexpected review API call: $methodName")
            }
        }
        val vm = GrandMasterMasterReviewViewModel(api, ApiErrorParser(Json { ignoreUnknownKeys = true }))
        vm.load("auth-1")
        advanceUntilIdle()

        vm.reject("auth-1", "")
        assertEquals("Rejection reason is required.", vm.uiState.value.error)

        vm.requestCorrection("auth-1", "")
        assertEquals("Correction comments are required.", vm.uiState.value.error)

        vm.approve("auth-1", "Verified documents")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.message?.contains("MAS-0009") == true)
        assertEquals("APPROVED", vm.uiState.value.detail?.status)
    }

    @Test
    fun categoriesStylesViewModelPromptsBeforeDeletingReferencedCategory() = runTest {
        var deleteForced = false
        val api = createProxyApiService { methodName, args ->
            when (methodName) {
                "getGmCategories" -> GmCategoriesListDto(
                    items = listOf(GmCategoryDto(id = "cat-1", name = "Traditional Karate", code = "TRADITIONAL_KARATE", dojosCount = 2)),
                )
                "getGmStyles" -> GmStylesListDto()
                "getGmMedia" -> GmMediaListDto()
                "deleteGmCategory" -> {
                    val force = (args.getOrNull(1) as? Boolean) == true
                    if (!force) {
                        val body = """{"message":"Category is referenced by 2 dojos."}"""
                            .toResponseBody("application/json".toMediaType())
                        throw HttpException(Response.error<Any>(409, body))
                    }
                    deleteForced = true
                    DeleteResultDto(deleted = true)
                }
                else -> error("Unexpected category API call: $methodName")
            }
        }
        val vm = GrandMasterCategoriesStylesViewModel(api, ApiErrorParser(Json { ignoreUnknownKeys = true }))
        advanceUntilIdle()

        vm.deleteCategory("cat-1", force = false)
        advanceUntilIdle()
        assertEquals("cat-1", vm.uiState.value.pendingForceDeleteCategoryId)
        assertTrue(vm.uiState.value.conflictMessage?.contains("referenced by 2 dojos") == true)

        vm.deleteCategory("cat-1", force = true)
        advanceUntilIdle()
        assertTrue(deleteForced)
        assertEquals(null, vm.uiState.value.pendingForceDeleteCategoryId)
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

    private fun createProxyApiService(
        handler: (methodName: String, args: Array<out Any?>) -> Any?,
    ): KomsApiService = Proxy.newProxyInstance(
        KomsApiService::class.java.classLoader,
        arrayOf(KomsApiService::class.java),
    ) { _, method, args ->
        handler(method.name, args ?: emptyArray())
    } as KomsApiService
}
