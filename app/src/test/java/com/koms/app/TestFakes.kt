package com.koms.app

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.security.StoredAuthTokens
import com.koms.app.core.security.TokenStorage
import com.koms.app.data.local.AppSyncMetadataDao
import com.koms.app.data.local.AppSyncMetadataEntity
import com.koms.app.data.local.CachedDojoEntity
import com.koms.app.data.local.CachedOrganisationEntity
import com.koms.app.data.local.CachedPublicAnnouncementEntity
import com.koms.app.data.local.CachedPublicEventEntity
import com.koms.app.data.local.CachedPublicTournamentEntity
import com.koms.app.data.local.PublicCatalogDao
import com.koms.app.data.local.SessionPreferencesRepository
import com.koms.app.data.local.StudentCacheDao
import com.koms.app.data.local.CachedStudentSnapshotEntity
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.PublicAnnouncement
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
import com.koms.app.domain.repository.PublicPortalRepository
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
            data = PublicDojoDetail(sampleDojo, listOf(sampleEvent)),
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

    override suspend fun loadHome() = homeResult
    override suspend fun loadDojos(query: String?, city: String?, state: String?, page: Int, limit: Int) = dojosResult
    override suspend fun loadDojoDetail(dojoId: String) = dojoDetailResult
    override suspend fun loadEvents(timeframe: TimeframeFilter, dojoId: String?, page: Int, limit: Int) = eventsResult
    override suspend fun loadEventDetail(eventId: String) = eventDetailResult
    override suspend fun loadTournaments(timeframe: TimeframeFilter, dojoId: String?, page: Int, limit: Int) = tournamentsResult
    override suspend fun loadTournamentDetail(tournamentId: String) = tournamentDetailResult
    override suspend fun submitStudentApplication(submission: StudentApplicationSubmission): Result<StudentApplicationConfirmation> {
        lastSubmittedApplication = submission
        return applicationResult
    }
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
    override suspend fun updateProfile(phone: String?, email: String?) = updateProfileResult
    override suspend fun fetchQrId() = qrResult
    override suspend fun verifyQrId(token: String) = verifyQrResult
    override suspend fun loadAttendance(status: AttendanceFilterStatus, month: String?, from: String?, to: String?, page: Int, limit: Int) = attendanceResult
    override suspend fun loadGradings() = gradingsResult
    override suspend fun loadAchievements(category: String?, page: Int, limit: Int) = achievementsResult
    override suspend fun loadCertificates(page: Int, limit: Int) = certificatesResult
    override suspend fun loadCertificateDetail(certificateId: String) = certificateDetailResult
    override suspend fun fetchCertificateFile(certificateId: String) = certificateFileResult
    override suspend fun loadFees(page: Int, limit: Int) = feesResult
    override suspend fun loadAnnouncements(page: Int, limit: Int) = announcementsResult
    override suspend fun loadAnnouncementDetail(announcementId: String) = Result.success(StudentDataResult(sampleAnnouncement, false))
    override suspend fun loadNotifications(unreadOnly: Boolean, page: Int, limit: Int) = notificationsResult
    override suspend fun markNotificationRead(notificationId: String) = markReadResult
    override suspend fun markAllNotificationsRead() = Result.success(1)
    override suspend fun clearStudentCache() = Unit
}
