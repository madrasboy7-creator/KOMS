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
import com.koms.app.domain.model.StudentApplicationConfirmation
import com.koms.app.domain.model.StudentApplicationSubmission
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.PublicPortalRepository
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
