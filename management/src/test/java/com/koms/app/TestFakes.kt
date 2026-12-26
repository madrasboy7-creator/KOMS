package com.koms.app

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.security.StoredAuthTokens
import com.koms.app.core.security.TokenStorage
import com.koms.app.data.local.AppSyncMetadataDao
import com.koms.app.data.local.AppSyncMetadataEntity
import com.koms.app.data.local.CachedDojoEntity
import com.koms.app.data.local.CachedMasterSnapshotEntity
import com.koms.app.data.local.CachedOrganisationEntity
import com.koms.app.data.local.CachedPublicAnnouncementEntity
import com.koms.app.data.local.CachedPublicCmsPageEntity
import com.koms.app.data.local.CachedPublicEventEntity
import com.koms.app.data.local.CachedPublicTournamentEntity
import com.koms.app.data.local.MasterCacheDao
import com.koms.app.data.local.PendingAttendanceDao
import com.koms.app.data.local.PendingAttendanceSyncEntity
import com.koms.app.data.local.PublicCatalogDao
import com.koms.app.data.local.SessionPreferencesRepository
import com.koms.app.data.local.StudentCacheDao
import com.koms.app.data.local.CachedStudentSnapshotEntity
import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.AttendanceBucketMetrics
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.AttendanceRosterEntry
import com.koms.app.domain.model.AttendanceSessionHistoryEntry
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.BeltDistributionItem
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterAchievement
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterAttendanceReportData
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterAuditLogItem
import com.koms.app.domain.model.MasterBeltCatalogItem
import com.koms.app.domain.model.MasterCertificate
import com.koms.app.domain.model.MasterDashboardData
import com.koms.app.domain.model.PublicGalleryItem
import com.koms.app.domain.model.MasterDashboardStats
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterDojoSummary
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.domain.model.MasterFeePaymentItem
import com.koms.app.domain.model.MasterFeePaymentOutcome
import com.koms.app.domain.model.MasterFeeSummary
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterFeesOverview
import com.koms.app.domain.model.MasterGradingOverview
import com.koms.app.domain.model.MasterGradingRecord
import com.koms.app.domain.model.MasterRecentActivity
import com.koms.app.domain.model.MasterReportsData
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.MasterStudentCreatedResult
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentDocument
import com.koms.app.domain.model.MasterStudentFormMetadata
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.MonthlyFeeReportData
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PermissionCatalogItem
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.SeniorDashboardData
import com.koms.app.domain.model.SeniorDashboardStats
import com.koms.app.domain.model.SeniorFeesOverview
import com.koms.app.domain.model.SeniorGradingsOverview
import com.koms.app.domain.model.SeniorIdentity
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.domain.model.StudentFeeReceipt
import com.koms.app.domain.model.TrainingBatch
import com.koms.app.domain.model.TournamentCalculatedResult
import com.koms.app.domain.model.TournamentCategoryDetail
import com.koms.app.domain.model.StudentEventRegistration
import com.koms.app.domain.model.StudentTournamentParticipation
import com.koms.app.domain.model.TournamentJudgeSlot
import com.koms.app.domain.model.TournamentParticipantDetail
import com.koms.app.domain.model.PublicAnnouncement
import com.koms.app.domain.model.PublicCategory
import com.koms.app.domain.model.PublicCmsPage
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicDojoDetail
import com.koms.app.domain.model.PublicDojoSummary
import com.koms.app.domain.model.PublicEvent
import com.koms.app.domain.model.PublicHomeData
import com.koms.app.domain.model.PublicKarateStyle
import com.koms.app.domain.model.PublicOrganisation
import com.koms.app.domain.model.PublicTournament
import com.koms.app.domain.model.PublicTournamentCategory
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.model.StudentAchievement
import com.koms.app.domain.model.StudentAnnouncement
import com.koms.app.domain.model.StudentAttendanceData
import com.koms.app.domain.model.StudentAttendanceRecord
import com.koms.app.domain.model.StudentAttendanceSummary
import com.koms.app.domain.model.StudentBeltRank
import com.koms.app.domain.model.StudentCertificate
import com.koms.app.domain.model.StudentCertificateFile
import com.koms.app.domain.model.StudentDashboardData
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentFeeAssessment
import com.koms.app.domain.model.StudentFeeSummary
import com.koms.app.domain.model.StudentFeesData
import com.koms.app.domain.model.StudentGradingData
import com.koms.app.domain.model.StudentGradingRecord
import com.koms.app.domain.model.StudentMonthlyAttendance
import com.koms.app.domain.model.StudentNotification
import com.koms.app.domain.model.StudentNotificationsData
import com.koms.app.domain.model.StudentProfile
import com.koms.app.domain.model.StudentQrToken
import com.koms.app.domain.model.StudentQrVerificationResult
import com.koms.app.domain.model.StudentRecentActivity
import com.koms.app.domain.model.StudentApplicationConfirmation
import com.koms.app.domain.model.StudentApplicationSubmission
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.MasterPortalRepository
import com.koms.app.domain.repository.PublicPortalRepository
import com.koms.app.domain.repository.SeniorPortalRepository
import com.koms.app.domain.repository.StudentPortalRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TestDispatcherProvider(
    private val dispatcher: CoroutineDispatcher,
) : DispatcherProvider {
    override val main: CoroutineDispatcher = dispatcher
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
}

class InMemoryTokenStorage(
    initialTokens: StoredAuthTokens? = null,
) : TokenStorage {
    private var stored: StoredAuthTokens? = initialTokens
    override fun getTokens(): StoredAuthTokens? = stored
    override fun saveTokens(tokens: StoredAuthTokens) {
        stored = tokens
    }
    override fun clearTokens() {
        stored = null
    }
}

class InMemorySessionPreferencesRepository(
    initialRole: PortalRole = PortalRole.PUBLIC,
) : SessionPreferencesRepository {
    private val state = MutableStateFlow(initialRole)
    override val activePortal: Flow<PortalRole> = state

    override suspend fun setActivePortal(role: PortalRole) {
        state.value = role
    }

    override suspend fun clearSessionPreferences() {
        state.value = PortalRole.PUBLIC
    }

    fun currentRole(): PortalRole = state.value
}

class FakeAuthRepository(
    initialState: SessionState = SessionState.Unauthenticated(),
) : AuthRepository {
    private val _sessionState = MutableStateFlow(initialState)
    override val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    var restoreCalls = 0
    var logoutCalls = 0
    var loginResult: Result<AuthenticatedSession>? = null
    var forgotPasswordResult: Result<String> = Result.success("Password reset instructions sent.")

    override suspend fun restoreSession() {
        restoreCalls += 1
    }

    override suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean,
    ): Result<AuthenticatedSession> {
        val res = loginResult ?: Result.failure(IllegalStateException("Invalid credentials"))
        res.onSuccess { session ->
            _sessionState.value = SessionState.Authenticated(session)
        }
        return res
    }

    override suspend fun forgotPassword(email: String): Result<String> = forgotPasswordResult

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<String> =
        Result.success("Password updated successfully.")

    override suspend fun logout() {
        logoutCalls += 1
        _sessionState.value = SessionState.Unauthenticated()
    }

    override fun clearNotice() {
        val current = _sessionState.value
        if (current is SessionState.Unauthenticated && current.notice != null) {
            _sessionState.value = SessionState.Unauthenticated(notice = null)
        }
    }

    fun emitState(state: SessionState) {
        _sessionState.value = state
    }
}

class FakePublicPortalRepository : PublicPortalRepository {
    val sampleStyle = PublicKarateStyle("style-1", "Shotokan", "SHOTO", "Traditional Shotokan Karate")
    val sampleOrg = PublicOrganisation("org-1", "KOMS India", "koms-india", listOf(sampleStyle))
    val sampleDojo = PublicDojoSummary(
        id = "dojo-1",
        organisationId = "org-1",
        organisationName = "KOMS India",
        name = "Chennai Honbu Dojo",
        code = "CHN-01",
        address = "12 Anna Salai",
        city = "Chennai",
        state = "Tamil Nadu",
        country = "India",
        karateStyles = listOf(sampleStyle),
    )
    val sampleEvent = PublicEvent(
        id = "event-1",
        organisationId = "org-1",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu Dojo",
        title = "Summer Kata Seminar",
        description = "Open regional Kata workshop",
        eventType = "SEMINAR",
        location = "Chennai Indoor Stadium",
        startsAtIso = "2027-01-20T09:00:00Z",
        endsAtIso = "2027-01-20T17:00:00Z",
        maxParticipants = 100,
    )
    val sampleTournament = PublicTournament(
        id = "tourn-1",
        organisationId = "org-1",
        hostDojoId = "dojo-1",
        hostDojoName = "Chennai Honbu Dojo",
        title = "All-India Open Championship",
        description = "Annual open karate championship",
        venue = "Nehru Stadium",
        tournamentDateIso = "2027-02-15",
        status = "SCHEDULED",
        categories = listOf(
            PublicTournamentCategory("cat-1", "KATA", null, "Senior Male Kata", "18+", "Black Belt"),
        ),
    )
    val sampleAnnouncement = PublicAnnouncement(
        id = "ann-1",
        organisationId = "org-1",
        dojoId = null,
        dojoName = null,
        title = "2027 Admissions Open",
        body = "Applications are open for all affiliated dojos.",
        publishedAtIso = "2026-12-16T08:00:00Z",
        expiresAtIso = null,
    )

    var homeResult: Result<PublicDataResult<PublicHomeData>> = Result.success(
        PublicDataResult(
            data = PublicHomeData(
                organisations = listOf(sampleOrg),
                featuredDojos = listOf(sampleDojo),
                upcomingEvents = listOf(sampleEvent),
                upcomingTournaments = listOf(sampleTournament),
                announcements = listOf(sampleAnnouncement),
            ),
            isFromCache = false,
            lastSyncedEpochMs = 1000L,
        ),
    )
    var dojosResult: Result<PublicDataResult<PaginatedList<PublicDojoSummary>>> = Result.success(
        PublicDataResult(
            data = PaginatedList(listOf(sampleDojo), page = 1, limit = 20, total = 1, hasMore = false),
            isFromCache = false,
            lastSyncedEpochMs = 1000L,
        ),
    )
    var dojoDetailResult: Result<PublicDataResult<PublicDojoDetail>> = Result.success(
        PublicDataResult(
            data = PublicDojoDetail(dojo = sampleDojo, upcomingEvents = listOf(sampleEvent)),
            isFromCache = false,
            lastSyncedEpochMs = 1000L,
        ),
    )
    var eventsResult: Result<PublicDataResult<PaginatedList<PublicEvent>>> = Result.success(
        PublicDataResult(
            data = PaginatedList(listOf(sampleEvent), page = 1, limit = 20, total = 1, hasMore = false),
            isFromCache = false,
            lastSyncedEpochMs = 1000L,
        ),
    )
    var eventDetailResult: Result<PublicDataResult<PublicEvent>> = Result.success(
        PublicDataResult(sampleEvent, isFromCache = false, lastSyncedEpochMs = 1000L),
    )
    var tournamentsResult: Result<PublicDataResult<PaginatedList<PublicTournament>>> = Result.success(
        PublicDataResult(
            data = PaginatedList(listOf(sampleTournament), page = 1, limit = 20, total = 1, hasMore = false),
            isFromCache = false,
            lastSyncedEpochMs = 1000L,
        ),
    )
    var tournamentDetailResult: Result<PublicDataResult<PublicTournament>> = Result.success(
        PublicDataResult(sampleTournament, isFromCache = false, lastSyncedEpochMs = 1000L),
    )
    var applicationResult: Result<StudentApplicationConfirmation> = Result.success(
        StudentApplicationConfirmation(
            applicationId = "app-1",
            referenceCode = "KOMS-APP-12345678",
            organisationId = "org-1",
            dojoId = "dojo-1",
            dojoName = "Chennai Honbu Dojo",
            applicantName = "Aarav Kumar",
            applicantEmail = "aarav@example.com",
            status = "PENDING",
            submittedAtIso = "2026-12-16T10:00:00Z",
            message = "Application pending Dojo Master approval.",
        ),
    )

    var lastSubmittedApplication: StudentApplicationSubmission? = null

    var galleryResult: Result<PublicDataResult<PaginatedList<PublicGalleryItem>>> = Result.success(
        PublicDataResult(
            data = PaginatedList(emptyList(), page = 1, limit = 30, total = 0, hasMore = false),
            isFromCache = false,
            lastSyncedEpochMs = 1000L,
        ),
    )

    override suspend fun loadHome() = homeResult
    override suspend fun loadPublishedCms(): Result<PublicDataResult<List<PublicCmsPage>>> =
        Result.success(PublicDataResult(emptyList(), isFromCache = false, lastSyncedEpochMs = 1000L))
    override suspend fun loadCategories(): Result<List<PublicCategory>> = Result.success(emptyList())
    override suspend fun loadStyles(): Result<List<PublicKarateStyle>> = Result.success(emptyList())
    override suspend fun loadAnnouncements(page: Int, limit: Int): Result<PublicDataResult<PaginatedList<PublicAnnouncement>>> =
        Result.success(PublicDataResult(PaginatedList(emptyList(), 1, 20, 0, false), isFromCache = false, lastSyncedEpochMs = 1000L))
    override suspend fun invalidatePublicCaches() {}
    override suspend fun loadDojos(
        query: String?,
        city: String?,
        area: String?,
        state: String?,
        lat: Double?,
        lng: Double?,
        sort: String?,
        page: Int,
        limit: Int,
    ) = dojosResult
    override suspend fun loadDojoDetail(dojoId: String) = dojoDetailResult
    override suspend fun loadEvents(timeframe: TimeframeFilter, dojoId: String?, page: Int, limit: Int) = eventsResult
    override suspend fun loadEventDetail(eventId: String) = eventDetailResult
    override suspend fun loadTournaments(timeframe: TimeframeFilter, dojoId: String?, page: Int, limit: Int) = tournamentsResult
    override suspend fun loadTournamentDetail(tournamentId: String) = tournamentDetailResult
    override suspend fun loadGallery(page: Int, limit: Int) = galleryResult
    override suspend fun submitStudentApplication(submission: StudentApplicationSubmission): Result<StudentApplicationConfirmation> {
        lastSubmittedApplication = submission
        return applicationResult
    }
    override suspend fun submitTransferRequest(targetDojoId: String, reason: String?): Result<StudentApplicationConfirmation> =
        applicationResult
    override suspend fun syncPublicCatalogForOffline(): Boolean = true
}

class InMemorySyncMetadataDao : AppSyncMetadataDao {
    private val map = mutableMapOf<String, AppSyncMetadataEntity>()
    private val flows = mutableMapOf<String, MutableStateFlow<AppSyncMetadataEntity?>>()

    override fun observeByKey(key: String): Flow<AppSyncMetadataEntity?> =
        flows.getOrPut(key) { MutableStateFlow(map[key]) }

    override suspend fun upsert(entity: AppSyncMetadataEntity) {
        map[entity.key] = entity
        flows.getOrPut(entity.key) { MutableStateFlow(null) }.value = entity
    }

    override suspend fun clearAll() {
        map.clear()
        flows.values.forEach { it.value = null }
    }
}

class InMemoryPublicCatalogDao : PublicCatalogDao {
    private val orgs = linkedMapOf<String, CachedOrganisationEntity>()
    private val dojos = linkedMapOf<String, CachedDojoEntity>()
    private val events = linkedMapOf<String, CachedPublicEventEntity>()
    private val tournaments = linkedMapOf<String, CachedPublicTournamentEntity>()
    private val announcements = linkedMapOf<String, CachedPublicAnnouncementEntity>()

    override suspend fun getOrganisations(): List<CachedOrganisationEntity> = orgs.values.toList()
    override suspend fun upsertOrganisations(items: List<CachedOrganisationEntity>) {
        items.forEach { orgs[it.id] = it }
    }
    override suspend fun clearOrganisations() = orgs.clear()
    override suspend fun getAllDojos(): List<CachedDojoEntity> = dojos.values.toList()
    override suspend fun getDojoById(dojoId: String): CachedDojoEntity? = dojos[dojoId]
    override suspend fun upsertDojos(items: List<CachedDojoEntity>) {
        items.forEach { dojos[it.id] = it }
    }
    override suspend fun clearDojos() = dojos.clear()
    override suspend fun getAllEvents(): List<CachedPublicEventEntity> = events.values.toList()
    override suspend fun getEventById(eventId: String): CachedPublicEventEntity? = events[eventId]
    override suspend fun getEventsByDojoId(dojoId: String): List<CachedPublicEventEntity> =
        events.values.filter { it.dojoId == dojoId }
    override suspend fun upsertEvents(items: List<CachedPublicEventEntity>) {
        items.forEach { events[it.id] = it }
    }
    override suspend fun clearEvents() = events.clear()
    override suspend fun getAllTournaments(): List<CachedPublicTournamentEntity> = tournaments.values.toList()
    override suspend fun getTournamentById(tournamentId: String): CachedPublicTournamentEntity? =
        tournaments[tournamentId]
    override suspend fun upsertTournaments(items: List<CachedPublicTournamentEntity>) {
        items.forEach { tournaments[it.id] = it }
    }
    override suspend fun clearTournaments() = tournaments.clear()
    override suspend fun getAllAnnouncements(): List<CachedPublicAnnouncementEntity> =
        announcements.values.toList()
    override suspend fun upsertAnnouncements(items: List<CachedPublicAnnouncementEntity>) {
        items.forEach { announcements[it.id] = it }
    }
    override suspend fun clearAnnouncements() = announcements.clear()

    private val cmsPages = linkedMapOf<String, CachedPublicCmsPageEntity>()
    override suspend fun getAllCmsPages(): List<CachedPublicCmsPageEntity> = cmsPages.values.toList()
    override suspend fun upsertCmsPages(items: List<CachedPublicCmsPageEntity>) {
        items.forEach { cmsPages[it.pageKey] = it }
    }
    override suspend fun clearCmsPages() = cmsPages.clear()
}

class InMemoryStudentCacheDao : StudentCacheDao {
    private val map = linkedMapOf<String, CachedStudentSnapshotEntity>()

    override suspend fun getSnapshot(cacheKey: String, userId: String): CachedStudentSnapshotEntity? =
        map[cacheKey]?.takeIf { it.userId == userId }

    override suspend fun upsertSnapshot(entity: CachedStudentSnapshotEntity) {
        map[entity.cacheKey] = entity
    }

    override suspend fun clearOtherUsers(activeUserId: String) {
        val toRemove = map.filterValues { it.userId != activeUserId }.keys.toList()
        toRemove.forEach { map.remove(it) }
    }

    override suspend fun clearAllStudentSnapshots() {
        map.clear()
    }

    fun snapshotCount(): Int = map.size
}

class FakeStudentPortalRepository : StudentPortalRepository {
    val sampleBelt = StudentBeltRank("b-1", "Blue Belt", 5, "#1565C0", false, "s-1", "Shotokan", "SHOTO")
    val sampleProfile = StudentProfile(
        userId = "stu-1",
        membershipId = "mem-1",
        membershipNumber = "KOMS-CHN-0042",
        membershipStatus = "ACTIVE",
        fullName = "Meera Nair",
        email = "meera@koms.org",
        phone = "+919876543210",
        dateOfBirth = "2004-05-14",
        guardianName = null,
        previousExperience = "2 years basics",
        organisationId = "org-1",
        organisationName = "KOMS India",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu",
        dojoCode = "CHN-01",
        dojoLocation = "Chennai, India",
        joinedAtIso = "2026-01-10T00:00:00Z",
        karateStyleName = "Shotokan",
        currentBeltRank = sampleBelt,
    )
    val sampleQr = StudentQrToken(
        token = "encodedPayload.signedHex",
        membershipId = "mem-1",
        membershipNumber = "KOMS-CHN-0042",
        membershipStatus = "ACTIVE",
        fullName = "Meera Nair",
        organisationName = "KOMS India",
        dojoName = "Chennai Honbu",
        karateStyleName = "Shotokan",
        currentBeltName = "Blue Belt",
        currentBeltColorHex = "#1565C0",
        issuedAtEpochMs = 1000L,
        expiresAtEpochMs = 901_000L,
        ttlSeconds = 900,
    )
    val sampleAttendanceRecord = StudentAttendanceRecord(
        id = "att-1",
        sessionId = "ses-1",
        sessionDate = "2026-12-10",
        sessionTitle = "Morning Kata",
        startTime = "06:30",
        endTime = "07:30",
        dojoName = "Chennai Honbu",
        status = "PRESENT",
        notes = null,
        recordedAtIso = "2026-12-10T07:00:00Z",
    )
    val sampleGradingRecord = StudentGradingRecord(
        id = "grd-1",
        gradingDate = "2026-11-01",
        passed = true,
        remarks = "Strong form",
        dojoName = "Chennai Honbu",
        fromBeltName = "Green Belt",
        fromBeltColorHex = "#2E7D32",
        toBeltName = "Blue Belt",
        toBeltColorHex = "#1565C0",
        toBeltIsDan = false,
        karateStyleName = "Shotokan",
    )
    val sampleAchievement = StudentAchievement(
        id = "ach-1",
        achievementId = "a-1",
        title = "Best Kata Performer",
        description = "Awarded at annual camp",
        category = "KATA",
        dojoName = "Chennai Honbu",
        awardedAtIso = "2026-11-20T10:00:00Z",
        notes = null,
    )
    val sampleCertificate = StudentCertificate(
        id = "cert-1",
        certificateNumber = "CERT-2026-042",
        title = "5th Kyu Blue Belt Certificate",
        issuedFor = "Belt Grading Examination",
        issuedDate = "2026-11-02",
        dojoName = "Chennai Honbu",
        organisationName = "KOMS India",
        hasDownloadableFile = false,
    )
    val sampleFee = StudentFeeAssessment(
        id = "fee-1",
        feeTypeName = "Monthly Tuition",
        feeTypeCode = "TUITION",
        billingCycle = "MONTHLY",
        billingPeriod = "2026-12",
        billingPeriodStart = "2026-12-01",
        billingPeriodEnd = "2026-12-31",
        currencyCode = "INR",
        amountDueInr = "1500.00",
        amountReceivedInr = "500.00",
        outstandingBalanceInr = "1000.00",
        status = "PARTIAL",
        dueDate = "2026-12-05",
        isOverdue = true,
        notes = "Cash receipt #12",
        updatedAtIso = "2026-12-04T10:00:00Z",
    )
    val sampleAnnouncement = StudentAnnouncement(
        id = "ann-1",
        organisationId = "org-1",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu",
        scope = "DOJO",
        isPublic = false,
        title = "Winter Grading Schedule",
        body = "Grading exam starts 7 AM sharp.",
        publishedAtIso = "2026-12-10T09:00:00Z",
        expiresAtIso = null,
    )
    val sampleNotification = StudentNotification(
        id = "not-1",
        organisationId = "org-1",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu",
        title = "Fee Assessment Issued",
        body = "December monthly tuition has been recorded.",
        notificationType = "FEE",
        referenceType = "FEE",
        referenceId = "fee-1",
        isRead = false,
        readAtIso = null,
        createdAtIso = "2026-12-01T08:00:00Z",
    )

    var dashboardResult: Result<StudentDataResult<StudentDashboardData>> = Result.success(
        StudentDataResult(
            StudentDashboardData(
                profile = sampleProfile,
                qrPreview = sampleQr,
                attendancePercentage = 90.0,
                totalAttendanceSessions = 10,
                achievementsCount = 1,
                certificatesCount = 1,
                pendingFeesCount = 1,
                totalOutstandingInr = "1000.00",
                unreadNotificationsCount = 1,
                recentActivities = listOf(
                    StudentRecentActivity("act-1", "ATTENDANCE", "PRESENT — Morning Kata", "2026-12-10", "2026-12-10T07:00:00Z"),
                ),
            ),
            isFromCache = false,
        ),
    )
    var profileResult: Result<StudentDataResult<StudentProfile>> = Result.success(
        StudentDataResult(sampleProfile, isFromCache = false),
    )
    var updateProfileResult: Result<StudentProfile> = Result.success(
        sampleProfile.copy(phone = "+919999988888"),
    )
    var qrResult: Result<StudentQrToken> = Result.success(sampleQr)
    var verifyQrResult: Result<StudentQrVerificationResult> = Result.success(
        StudentQrVerificationResult(true, "Active KOMS membership verified", "KOMS-CHN-0042", "ACTIVE", "Chennai Honbu", 901_000L),
    )
    var attendanceResult: Result<StudentDataResult<StudentAttendanceData>> = Result.success(
        StudentDataResult(
            StudentAttendanceData(
                summary = StudentAttendanceSummary(
                    totalSessions = 1,
                    presentCount = 1,
                    absentCount = 0,
                    lateCount = 0,
                    excusedCount = 0,
                    attendancePercentage = 100.0,
                    latestAttendanceDate = "2026-12-10",
                    monthlyBreakdown = listOf(StudentMonthlyAttendance("2026-12", 1, 0, 0, 0, 1, 100.0)),
                ),
                records = PaginatedList(listOf(sampleAttendanceRecord), 1, 20, 1, false),
            ),
            isFromCache = false,
        ),
    )
    var gradingsResult: Result<StudentDataResult<StudentGradingData>> = Result.success(
        StudentDataResult(
            StudentGradingData("Shotokan", sampleBelt, "2026-11-01", listOf(sampleBelt), listOf(sampleGradingRecord)),
            isFromCache = false,
        ),
    )
    var achievementsResult: Result<StudentDataResult<PaginatedList<StudentAchievement>>> = Result.success(
        StudentDataResult(PaginatedList(listOf(sampleAchievement), 1, 50, 1, false), isFromCache = false),
    )
    var certificatesResult: Result<StudentDataResult<PaginatedList<StudentCertificate>>> = Result.success(
        StudentDataResult(PaginatedList(listOf(sampleCertificate), 1, 50, 1, false), isFromCache = false),
    )
    var certificateDetailResult: Result<StudentDataResult<StudentCertificate>> = Result.success(
        StudentDataResult(sampleCertificate, isFromCache = false),
    )
    var certificateFileResult: Result<StudentCertificateFile> = Result.failure(
        IllegalStateException("No downloadable document file is attached to this certificate"),
    )
    var feesResult: Result<StudentDataResult<StudentFeesData>> = Result.success(
        StudentDataResult(
            StudentFeesData(
                summary = StudentFeeSummary("INR", "1500.00", "500.00", "1000.00", 1, "2026-12-04T10:00:00Z"),
                assessments = PaginatedList(listOf(sampleFee), 1, 50, 1, false),
            ),
            isFromCache = false,
        ),
    )
    var announcementsResult: Result<StudentDataResult<PaginatedList<StudentAnnouncement>>> = Result.success(
        StudentDataResult(PaginatedList(listOf(sampleAnnouncement), 1, 20, 1, false), isFromCache = false),
    )
    var notificationsResult: Result<StudentDataResult<StudentNotificationsData>> = Result.success(
        StudentDataResult(
            StudentNotificationsData(1, PaginatedList(listOf(sampleNotification), 1, 50, 1, false)),
            isFromCache = false,
        ),
    )
    var markReadResult: Result<StudentNotification> = Result.success(
        sampleNotification.copy(isRead = true, readAtIso = "2026-12-16T10:00:00Z"),
    )

    override suspend fun loadDashboard() = dashboardResult
    override suspend fun loadProfile() = profileResult
    override suspend fun updateProfile(
        phone: String?,
        email: String?,
        primaryWhatsapp: String?,
        alternatePhone: String?,
        residentialAddress: String?,
    ) = updateProfileResult
    override suspend fun fetchQrId() = qrResult
    override suspend fun verifyQrId(token: String) = verifyQrResult
    override suspend fun loadAttendance(status: AttendanceFilterStatus, month: String?, from: String?, to: String?, page: Int, limit: Int) = attendanceResult
    override suspend fun loadGradings() = gradingsResult
    override suspend fun loadAchievements(category: String?, page: Int, limit: Int) = achievementsResult
    override suspend fun loadCertificates(page: Int, limit: Int) = certificatesResult
    override suspend fun loadCertificateDetail(certificateId: String) = certificateDetailResult
    override suspend fun fetchCertificateFile(certificateId: String) = certificateFileResult
    override suspend fun loadFees(page: Int, limit: Int) = feesResult
    override suspend fun loadFeeReceipts(page: Int, limit: Int) = Result.success(
        PaginatedList(
            items = listOf(
                StudentFeeReceipt("rcpt-1", "RCPT-2026-0001", "fh-1", "fee-1", "Monthly Training Fee", "2026-12", "INR", "500.00", "500.00", "1000.00", "CASH", "2026-12-04", "PARTIAL", "Sensei Arun", "Cash payment", "2026-12-04T10:00:00Z"),
            ),
            page = 1,
            limit = 20,
            total = 1,
            hasMore = false,
        ),
    )
    override suspend fun loadFeeReceiptDetail(receiptId: String) = Result.success(
        StudentFeeReceipt(receiptId, "RCPT-2026-0001", "fh-1", "fee-1", "Monthly Training Fee", "2026-12", "INR", "500.00", "500.00", "1000.00", "CASH", "2026-12-04", "PARTIAL", "Sensei Arun", "Cash payment", "2026-12-04T10:00:00Z"),
    )
    override suspend fun loadAnnouncements(page: Int, limit: Int) = announcementsResult
    override suspend fun loadAnnouncementDetail(announcementId: String) = Result.success(StudentDataResult(sampleAnnouncement, false))
    override suspend fun loadNotifications(unreadOnly: Boolean, page: Int, limit: Int) = notificationsResult
    override suspend fun markNotificationRead(notificationId: String) = markReadResult
    override suspend fun markAllNotificationsRead() = Result.success(1)
    override suspend fun loadTournaments(): Result<List<StudentTournamentParticipation>> = Result.success(emptyList())
    override suspend fun loadEvents(): Result<List<StudentEventRegistration>> = Result.success(emptyList())
    override suspend fun clearStudentCache() = Unit
}

class InMemoryMasterCacheDao : MasterCacheDao {
    private val store = LinkedHashMap<String, CachedMasterSnapshotEntity>()

    override suspend fun getSnapshot(
        cacheKey: String,
        userId: String,
        dojoId: String,
    ): CachedMasterSnapshotEntity? {
        return store[cacheKey]?.takeIf { it.userId == userId && it.dojoId == dojoId }
    }

    override suspend fun upsertSnapshot(entity: CachedMasterSnapshotEntity) {
        store[entity.cacheKey] = entity
    }

    override suspend fun clearOtherUsers(activeUserId: String) {
        val keys = store.filterValues { it.userId != activeUserId }.keys.toList()
        keys.forEach { store.remove(it) }
    }

    override suspend fun clearAllMasterSnapshots() {
        store.clear()
    }
}

class FakeMasterPortalRepository : MasterPortalRepository {
    val sampleDojoSummary = MasterDojoSummary(
        id = "dojo-1",
        organisationId = "org-1",
        organisationName = "All India Shotokan Karate Federation",
        name = "Chennai Honbu",
        code = "CHN-01",
        city = "Chennai",
        state = "Tamil Nadu",
        country = "India",
    )

    val sampleApplication = MasterApplication(
        id = "app-1",
        referenceCode = "APP-2026-0001",
        dojoId = "dojo-1",
        applicantUserId = "user-applicant-1",
        applicantName = "Aarav Sharma",
        applicantEmail = "aarav@example.com",
        applicantPhone = "+919876543210",
        dateOfBirth = "2010-05-14",
        guardianName = "Ramesh Sharma",
        previousExperience = "None",
        status = "PENDING",
        reviewNotes = null,
        reviewedAtIso = null,
        submittedAtIso = "2026-12-10T09:00:00Z",
    )

    val sampleStudent = MasterStudentSummary(
        membershipId = "mem-1",
        userId = "user-student-1",
        membershipNumber = "KOMS-CHN-0042",
        status = "ACTIVE",
        fullName = "Karthik Subramanian",
        email = "karthik@example.com",
        phone = "+919811122233",
        karateStyleName = "Shotokan",
        currentBeltName = "Yellow Belt",
        currentBeltColorHex = "#FFD600",
        joinedAtIso = "2025-01-10T00:00:00Z",
    )

    val sampleStudentDetail = MasterStudentDetail(
        membershipId = "mem-1",
        userId = "user-student-1",
        membershipNumber = "KOMS-CHN-0042",
        status = "ACTIVE",
        fullName = "Karthik Subramanian",
        email = "karthik@example.com",
        phone = "+919811122233",
        dateOfBirth = "2008-03-21",
        guardianName = null,
        previousExperience = "2 years",
        karateStyleName = "Shotokan",
        currentBeltName = "Yellow Belt",
        joinedAtIso = "2025-01-10T00:00:00Z",
        totalAttendanceSessions = 10,
        presentAttendanceCount = 9,
        attendancePercentage = 90.0,
        gradings = emptyList(),
        achievements = emptyList(),
        certificates = emptyList(),
        fees = emptyList(),
    )

    val sampleSenior = MasterSenior(
        assignmentId = "assign-senior-1",
        userId = "user-senior-1",
        fullName = "Sempai Vikram Rao",
        email = "vikram@example.com",
        phone = "+919844455566",
        assignedAtIso = "2025-06-01T00:00:00Z",
        grantedPermissions = listOf("ATTENDANCE_VIEW", "ATTENDANCE_MARK"),
    )

    val sampleCatalog = listOf(
        PermissionCatalogItem("perm-1", "APPLICATION_VIEW", "View Applications", "Inspect registration applications", "DOJO"),
        PermissionCatalogItem("perm-2", "ATTENDANCE_VIEW", "View Attendance", "View attendance sessions", "DOJO"),
        PermissionCatalogItem("perm-3", "ATTENDANCE_MARK", "Mark Attendance", "Mark student attendance", "DOJO"),
        PermissionCatalogItem("perm-4", "TOURNAMENT_SCORE", "Submit Tournament Scores", "Submit 5-judge scores when assigned", "DOJO"),
    )

    val sampleAttendanceSession = MasterAttendanceSession(
        id = "sess-1",
        sessionDate = "2026-12-16",
        sessionTitle = "Evening Kata & Kumite",
        startTime = "18:00",
        endTime = "19:30",
        totalMarked = 1,
        presentCount = 1,
    )

    val sampleAttendanceDetail = MasterAttendanceSessionDetail(
        id = "sess-1",
        sessionDate = "2026-12-16",
        sessionTitle = "Evening Kata & Kumite",
        startTime = "18:00",
        endTime = "19:30",
        roster = listOf(
            AttendanceRosterEntry(
                membershipId = "mem-1",
                membershipNumber = "KOMS-CHN-0042",
                studentName = "Karthik Subramanian",
                status = "PRESENT",
                notes = null,
                recordedAtIso = "2026-12-16T18:05:00Z",
            ),
        ),
    )

    val sampleFeeType = MasterFeeType(
        id = "ftype-1",
        name = "Monthly Training Fee",
        code = "MONTHLY_TRAINING",
        feeCategory = "MONTHLY_TRAINING",
        description = null,
        defaultAmountInr = "1500.00",
        billingCycle = "MONTHLY",
    )

    val sampleFeeAssessment = MasterFeeAssessment(
        id = "fee-1",
        membershipId = "mem-1",
        studentName = "Karthik Subramanian",
        membershipNumber = "KOMS-CHN-0042",
        feeTypeName = "Monthly Training Fee",
        billingPeriod = "2026-12",
        amountDueInr = "1500.00",
        amountReceivedInr = "500.00",
        outstandingBalanceInr = "1000.00",
        status = "PARTIAL",
        dueDate = "2026-12-10",
        notes = "First installment recorded",
    )

    val sampleTournamentDetail = MasterTournamentDetail(
        id = "tour-1",
        title = "Chennai Open Karate & Kobudo Championship",
        description = "Official 5-judge WKF/Kobudo tournament",
        venue = "Chennai Honbu Arena",
        tournamentDate = "2026-12-28",
        isPublic = true,
        status = "ACTIVE",
        categories = listOf(
            TournamentCategoryDetail(
                id = "cat-1",
                categoryType = "KATA",
                kobudoEquipment = null,
                divisionName = "Senior Male Kata",
                ageGroup = "18+",
                beltGroup = "Brown/Black",
                judges = listOf(
                    TournamentJudgeSlot("j-1", "user-master-1", "Sensei Arun", 1, true),
                ),
                participants = listOf(
                    TournamentParticipantDetail(
                        participantId = "part-1",
                        membershipId = "mem-1",
                        studentName = "Karthik Subramanian",
                        membershipNumber = "KOMS-CHN-0042",
                        scoresCount = 5,
                        scores = listOf("user-master-1" to "8.40"),
                        result = TournamentCalculatedResult(5, "8.10", "8.90", "25.40"),
                    ),
                ),
            ),
        ),
    )

    var dashboardResult: Result<MasterDataResult<MasterDashboardData>> = Result.success(
        MasterDataResult(
            data = MasterDashboardData(
                dojo = sampleDojoSummary,
                statistics = MasterDashboardStats(
                    totalStudents = 18,
                    activeStudents = 16,
                    pendingApplications = 3,
                    rejectedApplications = 1,
                    totalSeniors = 2,
                    todayAttendanceSessions = 1,
                    attendancePercentage = 91.5,
                    totalGradingRecords = 24,
                    upcomingEvents = 2,
                    pendingFeeAssessments = 4,
                    outstandingFeeBalanceInr = "6500.00",
                    upcomingTournaments = 1,
                ),
                recentActivities = listOf(
                    MasterRecentActivity("audit-1", "APPLICATION_SUBMITTED", "MEMBERSHIP_APPLICATION", "app-1", "2026-12-16T09:00:00Z"),
                ),
            ),
            isFromCache = false,
            lastSyncedEpochMs = 1_765_880_000_000L,
        ),
    )

    var applicationsResult: Result<MasterDataResult<PaginatedList<MasterApplication>>> = Result.success(
        MasterDataResult(PaginatedList(listOf(sampleApplication), 1, 20, 1, false), isFromCache = false),
    )
    var applicationDetailResult: Result<MasterApplication> = Result.success(sampleApplication)
    var approveResult: Result<ApplicationDecisionResult> = Result.success(
        ApplicationDecisionResult("app-1", "APPROVED", "mem-2", "KOMS-CHN-0043", "Application approved"),
    )
    var rejectResult: Result<ApplicationDecisionResult> = Result.success(
        ApplicationDecisionResult("app-1", "REJECTED", null, null, "Application rejected"),
    )
    var studentsResult: Result<MasterDataResult<PaginatedList<MasterStudentSummary>>> = Result.success(
        MasterDataResult(PaginatedList(listOf(sampleStudent), 1, 20, 1, false), isFromCache = false),
    )
    var studentDetailResult: Result<MasterStudentDetail> = Result.success(sampleStudentDetail)
    var updateStudentResult: Result<MasterStudentDetail> = Result.success(sampleStudentDetail.copy(status = "SUSPENDED"))
    var seniorsResult: Result<List<MasterSenior>> = Result.success(listOf(sampleSenior))
    var permissionCatalogResult: Result<List<PermissionCatalogItem>> = Result.success(sampleCatalog)
    var updatePermissionsResult: Result<List<String>> = Result.success(listOf("ATTENDANCE_VIEW", "ATTENDANCE_MARK", "APPLICATION_VIEW"))
    var qrCheckInResult: Result<QrCheckInOutcome> = Result.success(
        QrCheckInOutcome("rec-1", "mem-1", "KOMS-CHN-0042", "Karthik Subramanian", "PRESENT", "2026-12-16T18:10:00Z"),
    )
    var feesOverviewResult: Result<MasterFeesOverview> = Result.success(
        MasterFeesOverview(
            summary = MasterFeeSummary("INR", "1500.00", "1500.00", "500.00", "1000.00", 1),
            assessments = PaginatedList(listOf(sampleFeeAssessment), 1, 20, 1, false),
        ),
    )
    var submitScoreResult: Result<TournamentCalculatedResult?> = Result.success(
        TournamentCalculatedResult(5, "8.10", "8.90", "25.40"),
    )

    override suspend fun loadDashboard(dojoId: String) = dashboardResult
    override suspend fun loadApplications(dojoId: String, status: String?, from: String?, to: String?, page: Int, limit: Int) = applicationsResult
    override suspend fun loadApplicationDetail(dojoId: String, applicationId: String) = applicationDetailResult
    override suspend fun approveApplication(dojoId: String, applicationId: String, reviewNotes: String?) = approveResult
    override suspend fun rejectApplication(dojoId: String, applicationId: String, reason: String) = rejectResult
    override suspend fun requestCorrection(dojoId: String, applicationId: String, notes: String) =
        Result.success(ApplicationDecisionResult(applicationId, "NEEDS_CORRECTION", message = "Correction requested"))
    override suspend fun loadTrainingBatches(dojoId: String) = Result.success(
        listOf(TrainingBatch("batch-1", "Morning Batch", "MORN-A", "Mon/Wed/Fri", "06:30", "08:00", "Sensei Arun", 30, true, 16, 4)),
    )
    override suspend fun createTrainingBatch(dojoId: String, name: String, code: String, scheduleSummary: String?, startTime: String?, endTime: String?, instructorName: String?, maxCapacity: Int?) =
        Result.success(TrainingBatch("batch-new", name, code, scheduleSummary, startTime, endTime, instructorName, maxCapacity, true, 0, 0))
    override suspend fun updateTrainingBatch(dojoId: String, batchId: String, name: String?, scheduleSummary: String?, startTime: String?, endTime: String?, instructorName: String?, maxCapacity: Int?, isActive: Boolean?) =
        Result.success(TrainingBatch(batchId, name ?: "Morning Batch", "MORN-A", scheduleSummary, startTime, endTime, instructorName, maxCapacity, isActive ?: true, 16, 4))
    override suspend fun loadStudentFormMetadata(dojoId: String) = Result.success(
        MasterStudentFormMetadata(null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
    )
    override suspend fun loadStudents(dojoId: String, query: String?, status: String?, beltRankId: String?, batchId: String?, page: Int, limit: Int) = studentsResult
    override suspend fun createStudent(dojoId: String, input: StudentBiodataInput) = Result.success(
        MasterStudentCreatedResult("mem-new", "KOMS-CHN-9999", "TempPass@123", "DIRECT_CREATE"),
    )
    override suspend fun loadStudentDetail(dojoId: String, membershipId: String) = studentDetailResult
    override suspend fun updateStudentMembership(dojoId: String, membershipId: String, membershipStatus: String?, reason: String?, phone: String?, email: String?) = updateStudentResult
    override suspend fun updateStudentFullProfile(dojoId: String, membershipId: String, input: StudentBiodataInput) = updateStudentResult
    override suspend fun updateStudentStatus(dojoId: String, membershipId: String, status: String, reason: String?) =
        studentDetailResult.map { it.copy(status = status) }
    override suspend fun addStudentDocument(dojoId: String, membershipId: String, documentType: String, title: String, mediaObjectId: String?, fileUrl: String) =
        Result.success(MasterStudentDocument("doc-1", documentType, title, fileUrl, "2026-12-20T00:00:00Z"))
    override suspend fun deleteStudentDocument(dojoId: String, membershipId: String, documentId: String) = Result.success(Unit)
    override suspend fun loadSeniors(dojoId: String) = seniorsResult
    override suspend fun assignSenior(dojoId: String, email: String) = Result.success(sampleSenior)
    override suspend fun revokeSenior(dojoId: String, seniorUserId: String) = Result.success(Unit)
    override suspend fun loadPermissionCatalog(dojoId: String) = permissionCatalogResult
    override suspend fun updateSeniorPermissions(dojoId: String, seniorUserId: String, permissionCodes: List<String>) = updatePermissionsResult
    override suspend fun loadAttendanceDashboard(dojoId: String, date: String?, batchId: String?) = Result.success(
        AttendanceDashboardData("2026-12-26", 18, 15, 1, 1, 1, 17, 94.1, 1, emptyList()),
    )
    override suspend fun loadAttendanceReport(dojoId: String, period: String, from: String?, to: String?, batchId: String?, membershipId: String?) = Result.success(
        MasterAttendanceReportData(period, AttendanceBucketMetrics(period, null, 20, 17, 1, 1, 1, 19, 94.7), emptyList(), emptyList(), emptyList(), "student,status\n"),
    )
    override suspend fun loadAttendanceSessions(dojoId: String, date: String?, from: String?, to: String?, batchId: String?, page: Int, limit: Int) =
        Result.success(MasterDataResult(PaginatedList(listOf(sampleAttendanceSession), 1, 20, 1, false), false))
    override suspend fun createAttendanceSession(dojoId: String, sessionTitle: String, sessionDate: String, startTime: String?, endTime: String?, trainingBatchId: String?) =
        Result.success(sampleAttendanceSession.copy(sessionTitle = sessionTitle, sessionDate = sessionDate, trainingBatchId = trainingBatchId))
    override suspend fun loadAttendanceSessionDetail(dojoId: String, sessionId: String) = Result.success(sampleAttendanceDetail)
    override suspend fun loadAttendanceSessionHistory(dojoId: String, sessionId: String) = Result.success(emptyList<AttendanceSessionHistoryEntry>())
    override suspend fun markAttendance(dojoId: String, sessionId: String, entries: List<Triple<String, String, String?>>) = Result.success(sampleAttendanceDetail)
    private val pendingQueueCountFlow = MutableStateFlow(0)
    fun setPendingQueueCount(count: Int) { pendingQueueCountFlow.value = count }
    override fun observePendingAttendanceForDojo(dojoId: String): Flow<Int> = pendingQueueCountFlow
    override suspend fun retryPendingAttendanceSync() = Unit
    override suspend fun qrCheckIn(dojoId: String, sessionId: String, token: String) = qrCheckInResult
    override suspend fun loadGradings(dojoId: String) = Result.success(
        MasterDataResult(
            MasterGradingOverview(
                beltDistribution = listOf(BeltDistributionItem("Yellow Belt", 6)),
                beltCatalog = listOf(MasterBeltCatalogItem("belt-1", "Orange Belt", 3, "#FF9800", false, "style-1", "Shotokan")),
                history = listOf(MasterGradingRecord("grad-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "White Belt", "Yellow Belt", "Shotokan", "2026-11-01", true, "Strong kihon")),
            ),
            isFromCache = false,
        ),
    )
    override suspend fun recordGrading(dojoId: String, membershipId: String, toBeltRankId: String, gradingDate: String, passed: Boolean, remarks: String?) = Result.success(Unit)
    override suspend fun loadAchievements(dojoId: String) = Result.success(
        listOf(MasterAchievement("ach-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "Best Kata Form", "TOURNAMENT", "Gold medal", "2026-11-15T00:00:00Z", null)),
    )
    override suspend fun awardAchievement(dojoId: String, membershipId: String, title: String, category: String?, description: String?, notes: String?) = Result.success(Unit)
    override suspend fun loadCertificates(dojoId: String) = Result.success(
        listOf(MasterCertificate("cert-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "CERT-2026-0001", "Yellow Belt Promotion", "Grading", "2026-11-01")),
    )
    override suspend fun issueCertificate(dojoId: String, membershipId: String, title: String, issuedFor: String?, issuedDate: String) = Result.success("CERT-2026-0002")
    override suspend fun loadFeeTypes(dojoId: String) = Result.success(listOf(sampleFeeType))
    override suspend fun createFeeType(dojoId: String, name: String, code: String, defaultAmountInr: String, billingCycle: String, feeCategory: String, description: String?) = Result.success(sampleFeeType.copy(name = name, code = code, defaultAmountInr = defaultAmountInr, billingCycle = billingCycle, feeCategory = feeCategory))
    override suspend fun updateFeeType(dojoId: String, feeTypeId: String, name: String?, defaultAmountInr: String?, billingCycle: String?, feeCategory: String?, description: String?, isActive: Boolean?) =
        Result.success(sampleFeeType.copy(id = feeTypeId, isActive = isActive ?: true))
    override suspend fun loadFeeAssessments(dojoId: String, status: String?, billingPeriod: String?, membershipId: String?, page: Int, limit: Int) = feesOverviewResult
    override suspend fun createFeeAssessment(dojoId: String, membershipId: String, feeTypeId: String, billingPeriod: String, billingPeriodStart: String, billingPeriodEnd: String, dueDate: String, amountDueInr: String, notes: String?) = Result.success(Unit)
    override suspend fun recordManualFeePayment(dojoId: String, assessmentId: String, amountReceivedInr: String, notes: String?, waiveRemaining: Boolean, paymentMethod: String, paymentDate: String?, referenceNote: String?) = Result.success(
        MasterFeePaymentOutcome(assessmentId, if (waiveRemaining) "WAIVED" else "PAID", "1500.00", "1500.00", "0.00", "pay-1", "rcpt-1", "RCPT-2026-0001", paymentMethod, paymentDate ?: "2026-12-26", amountReceivedInr),
    )
    override suspend fun loadFeeHistory(dojoId: String, assessmentId: String) = Result.success(
        listOf(FeeHistoryEntry("fh-1", "PENDING", "PARTIAL", "500.00", "500.00", "Cash receipt #12", "2026-12-04T10:00:00Z")),
    )
    override suspend fun loadFeePayments(dojoId: String, membershipId: String?, page: Int, limit: Int) = Result.success(
        PaginatedList(
            listOf(MasterFeePaymentItem("pay-1", "fee-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "Monthly Training Fee", "2026-12", "500.00", "CASH", "2026-12-04", null, "First payment", false, "Sensei Arun", "rcpt-1", "RCPT-2026-0001", "2026-12-04T10:00:00Z")),
            1,
            20,
            1,
            false,
        ),
    )
    override suspend fun loadFeeReceipt(dojoId: String, receiptId: String) = Result.success(
        FeeReceiptDetail(receiptId, "RCPT-2026-0001", "INR", "500.00", "1000.00", "1500.00", "PARTIAL", "CASH", "2026-12-04", "2026-12", "Monthly Training Fee", "Karthik Subramanian", "KOMS-CHN-0042", "+919811122233", "Chennai Honbu", "CHN-01", "12 Anna Salai", "Sensei Arun", null, null, false, "2026-12-04T10:00:00Z"),
    )
    override suspend fun loadMonthlyFeeReport(dojoId: String, month: String?, from: String?, to: String?) = Result.success(
        MonthlyFeeReportData("INR", "1500.00", "500.00", "1000.00", 1, 0, 0, 1, 0, listOf("2026-12" to "500.00"), listOf("CASH" to "500.00"), "receipt,amount\n"),
    )
    override suspend fun loadEvents(dojoId: String) = Result.success(
        listOf(MasterEvent("ev-1", "Winter Gasshuku", "Intensive training", "SEMINAR", "Chennai Honbu", "2026-12-22T09:00:00Z", "2026-12-22T17:00:00Z", true, 60, 12)),
    )
    override suspend fun createEvent(dojoId: String, title: String, description: String?, eventType: String, location: String?, startsAt: String, endsAt: String, isPublic: Boolean, maxParticipants: Int?) = Result.success(Unit)
    override suspend fun toggleEventVisibility(dojoId: String, eventId: String, isPublic: Boolean) = Result.success(Unit)
    override suspend fun loadEventRegistrations(dojoId: String, eventId: String) = Result.success(
        listOf(MasterEventRegistration("reg-1", "mem-1", "KOMS-CHN-0042", "Karthik Subramanian", "REGISTERED", "2026-12-16T10:00:00Z")),
    )
    override suspend fun loadTournaments(dojoId: String) = Result.success(
        listOf(MasterTournamentSummary("tour-1", "Chennai Open Karate & Kobudo Championship", null, "Chennai Honbu Arena", "2026-12-28", true, "ACTIVE", 1, 1)),
    )
    override suspend fun createTournament(dojoId: String, title: String, description: String?, venue: String?, tournamentDate: String, isPublic: Boolean) = Result.success(Unit)
    override suspend fun loadTournamentDetail(dojoId: String, tournamentId: String) = Result.success(sampleTournamentDetail)
    override suspend fun addTournamentCategory(dojoId: String, tournamentId: String, categoryType: String, kobudoEquipment: String?, divisionName: String, ageGroup: String?, beltGroup: String?) = Result.success(Unit)
    override suspend fun registerTournamentParticipant(dojoId: String, tournamentId: String, categoryId: String, membershipId: String) = Result.success(Unit)
    override suspend fun assignJudgeSlot(dojoId: String, tournamentId: String, categoryId: String, judgeUserId: String, judgeSlot: Int) = Result.success(Unit)
    override suspend fun submitJudgeScore(dojoId: String, tournamentId: String, categoryId: String, participantId: String, rawScore: Double) = submitScoreResult
    override suspend fun loadReports(dojoId: String, from: String?, to: String?) = Result.success(
        MasterReportsData(18, 16, 1, 1, 40, 36, 90.0, 24, 22, 2, "15000.00", "11500.00", "3500.00", 2, 1),
    )
    override suspend fun loadAnnouncements(dojoId: String) = Result.success(
        listOf(MasterAnnouncement("ann-1", "Holiday Schedule", "Dojo closed on Jan 1", true, "2026-12-15T10:00:00Z", null)),
    )
    override suspend fun createAnnouncement(dojoId: String, title: String, body: String, isPublic: Boolean, targetRole: String?) = Result.success(Unit)
    override suspend fun loadDojoSettings(dojoId: String) = Result.success(
        MasterDojoSettings("dojo-1", "Chennai Honbu", "CHN-01", "12 Anna Salai", "Chennai", "Tamil Nadu", "India", "Asia/Kolkata", "INR", 15, true),
    )
    override suspend fun updateDojoSettings(dojoId: String, address: String?, city: String?, state: String?, timezone: String?, attendanceGraceMinutes: Int?, allowPublicRegistration: Boolean?) = Result.success(
        MasterDojoSettings("dojo-1", "Chennai Honbu", "CHN-01", address, city, state, "India", timezone ?: "Asia/Kolkata", "INR", attendanceGraceMinutes ?: 15, allowPublicRegistration ?: true),
    )
    override suspend fun loadAuditLogs(dojoId: String, page: Int, limit: Int) = Result.success(
        PaginatedList(listOf(MasterAuditLogItem("log-1", "user-master-1", "MASTER", "APPROVE_APPLICATION", "MEMBERSHIP_APPLICATION", "app-1", "Approved", "2026-12-16T09:30:00Z")), 1, 20, 1, false),
    )
    override suspend fun clearMasterCache() = Unit
}

class FakeSeniorPortalRepository : SeniorPortalRepository {
    var grantedPermissions: Set<String> = emptySet()
    var studentsResult: Result<PaginatedList<MasterStudentSummary>> = Result.success(
        PaginatedList(
            items = listOf(
                MasterStudentSummary(
                    membershipId = "mem-1",
                    userId = "user-stu-1",
                    membershipNumber = "KOMS-CHN-0042",
                    status = "ACTIVE",
                    fullName = "Karthik Subramanian",
                    email = "karthik@koms.org",
                    phone = "+919876543210",
                    karateStyleName = "Shotokan",
                    currentBeltName = "Yellow Belt",
                    currentBeltColorHex = "#FDD835",
                    joinedAtIso = "2026-01-15T00:00:00Z",
                ),
            ),
            page = 1,
            limit = 20,
            total = 1,
            hasMore = false,
        ),
    )
    var submitScoreResult: Result<TournamentCalculatedResult?> = Result.success(
        TournamentCalculatedResult(5, "8.20", "9.10", "25.40"),
    )

    override suspend fun loadDashboard(dojoId: String?) = Result.success(
        SeniorDashboardData(
            senior = SeniorIdentity("sen-1", "Senpai Vikram", "senior@koms.org"),
            dojo = MasterDojoSummary(
                id = dojoId ?: "dojo-1",
                organisationId = "org-1",
                organisationName = "KOMS India",
                name = "Chennai Honbu",
                code = "CHN-01",
                city = "Chennai",
                state = "Tamil Nadu",
                country = "India",
            ),
            grantedPermissions = grantedPermissions,
            statistics = SeniorDashboardStats(2, 16, 1, 3),
        ),
    )

    override suspend fun loadApplications(dojoId: String?, status: String?, page: Int, limit: Int) = Result.success(
        PaginatedList(
            items = listOf(
                MasterApplication(
                    id = "app-1",
                    referenceCode = "KOMS-APP-001",
                    dojoId = dojoId ?: "dojo-1",
                    applicantUserId = null,
                    applicantName = "Meera Nair",
                    applicantEmail = "meera@example.com",
                    applicantPhone = "+919811122233",
                    dateOfBirth = "2014-05-12",
                    guardianName = "Lakshmi Nair",
                    previousExperience = "1 year Shotokan",
                    status = status ?: "PENDING",
                    reviewNotes = null,
                    reviewedAtIso = null,
                    submittedAtIso = "2026-12-16T08:00:00Z",
                ),
            ),
            page = 1,
            limit = 20,
            total = 1,
            hasMore = false,
        ),
    )

    override suspend fun approveApplication(dojoId: String?, applicationId: String, reviewNotes: String?) = Result.success(
        ApplicationDecisionResult(applicationId, "APPROVED", "mem-new", "KOMS-CHN-0099", "Student membership activated."),
    )

    override suspend fun requestCorrection(dojoId: String?, applicationId: String, notes: String) = Result.success(
        ApplicationDecisionResult(applicationId, "NEEDS_CORRECTION", message = "Correction requested from applicant."),
    )

    override suspend fun rejectApplication(dojoId: String?, applicationId: String, reason: String) = Result.success(
        ApplicationDecisionResult(applicationId, "REJECTED", message = "Application rejected."),
    )

    override suspend fun loadBatches(dojoId: String?) = Result.success(
        listOf(TrainingBatch("batch-1", "Morning Batch", "MORN-A", "Mon/Wed/Fri", "06:30", "08:00", "Senpai Vikram", 25, true, 12, 3)),
    )

    override suspend fun loadStudents(dojoId: String?, query: String?, status: String?, beltRankId: String?, batchId: String?, page: Int, limit: Int) = studentsResult

    override suspend fun loadStudentDetail(dojoId: String?, membershipId: String) = Result.success(
        MasterStudentDetail(
            membershipId = membershipId,
            userId = "user-stu-1",
            membershipNumber = "KOMS-CHN-0042",
            status = "ACTIVE",
            fullName = "Karthik Subramanian",
            email = "karthik@koms.org",
            phone = "+919876543210",
            dateOfBirth = "2008-03-21",
            guardianName = null,
            previousExperience = "1 year",
            karateStyleName = "Shotokan",
            currentBeltName = "Yellow Belt",
            joinedAtIso = "2026-01-15T00:00:00Z",
            totalAttendanceSessions = 20,
            presentAttendanceCount = 18,
            attendancePercentage = 90.0,
            gradings = emptyList(),
            achievements = emptyList(),
            certificates = emptyList(),
            fees = emptyList(),
        ),
    )

    override suspend fun updateStudentBiodata(dojoId: String?, membershipId: String, input: StudentBiodataInput) =
        loadStudentDetail(dojoId, membershipId)

    override suspend fun loadAttendanceDashboard(dojoId: String?, date: String?, batchId: String?) = Result.success(
        AttendanceDashboardData("2026-12-26", 16, 14, 1, 0, 1, 16, 93.8, 1, emptyList()),
    )

    override suspend fun loadAttendanceReport(dojoId: String?, period: String, from: String?, to: String?, batchId: String?) = Result.success(
        MasterAttendanceReportData(period, AttendanceBucketMetrics(period, null, 20, 17, 1, 2, 0, 20, 90.0), emptyList(), emptyList(), emptyList(), "student,status\n"),
    )

    override suspend fun loadAttendanceSessions(dojoId: String?, date: String?, batchId: String?, page: Int, limit: Int) = Result.success(
        PaginatedList(listOf(MasterAttendanceSession("ses-1", "2026-12-18", "Evening Kata", "18:00", "19:30", null, null, 12, 11)), 1, 20, 1, false),
    )

    override suspend fun createAttendanceSession(dojoId: String?, sessionTitle: String, sessionDate: String, startTime: String?, endTime: String?, trainingBatchId: String?) = Result.success(
        MasterAttendanceSession("ses-new", sessionDate, sessionTitle, startTime, endTime, trainingBatchId, null, 0, 0),
    )

    override suspend fun loadAttendanceSessionDetail(dojoId: String?, sessionId: String) = Result.success(
        MasterAttendanceSessionDetail(
            id = sessionId,
            sessionDate = "2026-12-18",
            sessionTitle = "Evening Kata",
            startTime = "18:00",
            endTime = "19:30",
            roster = listOf(AttendanceRosterEntry("mem-1", "KOMS-CHN-0042", "Karthik Subramanian", status = "PRESENT", notes = null, recordedAtIso = "2026-12-18T18:05:00Z")),
        ),
    )

    override suspend fun markAttendance(dojoId: String?, sessionId: String, entries: List<Pair<String, String>>) = Result.success(Unit)

    override suspend fun submitQrCheckIn(dojoId: String?, sessionId: String, token: String) = Result.success(
        QrCheckInOutcome("rec-1", "mem-1", "KOMS-CHN-0042", "Karthik Subramanian", "PRESENT", "2026-12-18T18:06:00Z"),
    )

    override suspend fun loadFeeTypes(dojoId: String?) = Result.success(
        listOf(MasterFeeType("ft-1", "Monthly Training Fee", "MONTHLY", "MONTHLY_TRAINING", null, "1500.00", "MONTHLY")),
    )

    override suspend fun createFeeType(dojoId: String?, name: String, code: String, defaultAmountInr: String, billingCycle: String, feeCategory: String, description: String?) = Result.success(
        MasterFeeType("ft-new", name, code, feeCategory, description, defaultAmountInr, billingCycle),
    )

    override suspend fun loadFeeAssessments(dojoId: String?, status: String?, billingPeriod: String?, page: Int, limit: Int) = Result.success(
        SeniorFeesOverview(
            summary = MasterFeeSummary("INR", "4500.00", "4500.00", "3000.00", "1500.00", 1),
            feeTypes = listOf(MasterFeeType("ft-1", "Monthly Training Fee", "MONTHLY", "MONTHLY_TRAINING", null, "1500.00", "MONTHLY")),
            assessments = PaginatedList(
                listOf(MasterFeeAssessment("fee-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "Monthly Training Fee", "MONTHLY_TRAINING", "2026-12", "1500.00", "500.00", "1000.00", "PARTIAL", "2026-12-10", null)),
                1,
                20,
                1,
                false,
            ),
        ),
    )

    override suspend fun loadFeePayments(dojoId: String?, membershipId: String?, page: Int, limit: Int) = Result.success(
        PaginatedList(
            listOf(MasterFeePaymentItem("pay-1", "fee-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "Monthly Training Fee", "2026-12", "500.00", "CASH", "2026-12-04", null, null, false, "Senpai Vikram", "rcpt-1", "RCPT-2026-0001", "2026-12-04T10:00:00Z")),
            1,
            20,
            1,
            false,
        ),
    )

    override suspend fun loadFeeReceipt(dojoId: String?, receiptId: String) = Result.success(
        FeeReceiptDetail(receiptId, "RCPT-2026-0001", "INR", "500.00", "1000.00", "1500.00", "PARTIAL", "CASH", "2026-12-04", "2026-12", "Monthly Training Fee", "Karthik Subramanian", "KOMS-CHN-0042", "+919876543210", "Chennai Honbu", "CHN-01", "12 Anna Salai", "Senpai Vikram", null, null, false, "2026-12-04T10:00:00Z"),
    )

    override suspend fun createFeeAssessment(dojoId: String?, membershipId: String, feeTypeId: String, billingPeriod: String, billingPeriodStart: String, billingPeriodEnd: String, dueDate: String, amountDueInr: String, notes: String?) = Result.success("fee-new")

    override suspend fun recordManualFeePayment(dojoId: String?, assessmentId: String, amountReceivedInr: String, notes: String?, waiveRemaining: Boolean, paymentMethod: String, paymentDate: String?, referenceNote: String?) = Result.success(
        MasterFeePaymentOutcome(assessmentId, if (waiveRemaining) "WAIVED" else "PAID", "1500.00", "1500.00", "0.00", "pay-1", "rcpt-1", "RCPT-2026-0001", paymentMethod, paymentDate ?: "2026-12-26", amountReceivedInr),
    )

    override suspend fun loadGradings(dojoId: String?) = Result.success(
        SeniorGradingsOverview(
            beltCatalog = listOf(MasterBeltCatalogItem("belt-1", "Orange Belt", 3, "#FF9800", false, "style-1", "Shotokan")),
            history = listOf(MasterGradingRecord("grad-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", "White Belt", "Yellow Belt", "Shotokan", "2026-11-01", true, "Strong kihon")),
        ),
    )

    override suspend fun recordGrading(dojoId: String?, membershipId: String, toBeltRankId: String, gradingDate: String, passed: Boolean, remarks: String?) = Result.success(passed)

    override suspend fun loadEvents(dojoId: String?) = Result.success(
        listOf(MasterEvent("ev-1", "Winter Gasshuku", "Intensive training", "SEMINAR", "Chennai Honbu", "2026-12-22T09:00:00Z", "2026-12-22T17:00:00Z", true, 60, 12)),
    )

    override suspend fun createEvent(dojoId: String?, title: String, description: String?, eventType: String, location: String?, startsAt: String, endsAt: String, isPublic: Boolean, maxParticipants: Int?) = Result.success(
        MasterEvent("ev-new", title, description, eventType, location, startsAt, endsAt, isPublic, maxParticipants, 0),
    )

    override suspend fun toggleEventVisibility(dojoId: String?, eventId: String, isPublic: Boolean) = Result.success(
        MasterEvent(eventId, "Winter Gasshuku", "Intensive training", "SEMINAR", "Chennai Honbu", "2026-12-22T09:00:00Z", "2026-12-22T17:00:00Z", isPublic, 60, 12),
    )

    override suspend fun loadEventRegistrations(dojoId: String?, eventId: String) = Result.success(
        listOf(MasterEventRegistration("reg-1", "mem-1", "KOMS-CHN-0042", "Karthik Subramanian", "REGISTERED", "2026-12-16T10:00:00Z")),
    )

    override suspend fun loadTournaments(dojoId: String?) = Result.success(
        listOf(MasterTournamentSummary("tour-1", "Chennai Open Karate & Kobudo Championship", null, "Chennai Honbu Arena", "2026-12-28", true, "ACTIVE", 1, 1)),
    )

    override suspend fun loadTournamentDetail(dojoId: String?, tournamentId: String) = Result.success(
        MasterTournamentDetail(
            id = tournamentId,
            title = "Chennai Open",
            description = null,
            venue = "Chennai Arena",
            tournamentDate = "2026-12-28",
            isPublic = true,
            status = "ACTIVE",
            categories = listOf(
                TournamentCategoryDetail(
                    id = "cat-1",
                    categoryType = "KOBUDO",
                    kobudoEquipment = "BO",
                    divisionName = "Senior Bo Kata",
                    ageGroup = "18+",
                    beltGroup = "Brown/Black",
                    judges = listOf(TournamentJudgeSlot("ja-1", "sen-1", "Senpai Vikram", 1, true)),
                    participants = listOf(TournamentParticipantDetail("part-1", "mem-1", "Karthik Subramanian", "KOMS-CHN-0042", 1, listOf("ja-1" to "8.50"), null)),
                ),
            ),
        ),
    )

    override suspend fun submitJudgeScore(dojoId: String?, tournamentId: String, categoryId: String, participantId: String, rawScore: Double) = submitScoreResult

    override suspend fun loadAnnouncements(dojoId: String?) = Result.success(
        listOf(MasterAnnouncement("ann-1", "Holiday Schedule", "Dojo closed on Jan 1", true, "2026-12-15T10:00:00Z", null, "STUDENT")),
    )

    override suspend fun createAnnouncement(dojoId: String?, title: String, body: String, isPublic: Boolean, targetRole: String?) = Result.success("ann-new")

    override suspend fun loadDojoSettings(dojoId: String?) = Result.success(
        MasterDojoSettings("dojo-1", "Chennai Honbu", "CHN-01", "12 Anna Salai", "Chennai", "Tamil Nadu", "India", "Asia/Kolkata", "INR", 15, true),
    )
}

class InMemoryPendingAttendanceDao : PendingAttendanceDao {
    private val rows = MutableStateFlow<List<PendingAttendanceSyncEntity>>(emptyList())

    override fun observePendingForDojo(userId: String, dojoId: String): Flow<List<PendingAttendanceSyncEntity>> =
        kotlinx.coroutines.flow.flow {
            rows.collect { list -> emit(list.filter { it.userId == userId && it.dojoId == dojoId }) }
        }

    override fun observePendingForSession(
        userId: String,
        dojoId: String,
        sessionId: String,
    ): Flow<List<PendingAttendanceSyncEntity>> = kotlinx.coroutines.flow.flow {
        rows.collect { list ->
            emit(list.filter { it.userId == userId && it.dojoId == dojoId && it.sessionId == sessionId })
        }
    }

    override suspend fun getAllPending(): List<PendingAttendanceSyncEntity> = rows.value

    override suspend fun findBySessionMember(
        userId: String,
        dojoId: String,
        sessionId: String,
        membershipId: String,
    ): PendingAttendanceSyncEntity? = rows.value.firstOrNull {
        it.userId == userId && it.dojoId == dojoId && it.sessionId == sessionId && it.membershipId == membershipId
    }

    override suspend fun upsertAll(entries: List<PendingAttendanceSyncEntity>) {
        val next = rows.value.toMutableList()
        for (entry in entries) {
            next.removeAll { it.id == entry.id || (it.userId == entry.userId && it.dojoId == entry.dojoId && it.sessionId == entry.sessionId && it.membershipId == entry.membershipId) }
            next.add(entry)
        }
        rows.value = next
    }

    override suspend fun deleteByIds(ids: List<String>) {
        rows.value = rows.value.filterNot { it.id in ids }
    }

    override suspend fun markAttemptsFailed(ids: List<String>, syncStatus: String, error: String?) {
        rows.value = rows.value.map {
            if (it.id in ids) it.copy(syncStatus = syncStatus, attemptCount = it.attemptCount + 1, lastError = error) else it
        }
    }

    override suspend fun clearForUser(userId: String) {
        rows.value = rows.value.filterNot { it.userId == userId }
    }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}
