package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.CmsSectionDto
import com.koms.app.core.network.CreateStudentApplicationRequestDto
import com.koms.app.core.network.CreateTransferRequestDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.PublicAnnouncementItemDto
import com.koms.app.core.network.PublicCategoryDto
import com.koms.app.core.network.PublicDojoSummaryDto
import com.koms.app.core.network.PublicEventItemDto
import com.koms.app.core.network.PublicKarateStyleDto
import com.koms.app.core.network.PublicOrganisationDto
import com.koms.app.core.network.PublicTournamentCategoryDto
import com.koms.app.core.network.PublicTournamentItemDto
import com.koms.app.data.local.AppSyncMetadataDao
import com.koms.app.data.local.AppSyncMetadataEntity
import com.koms.app.data.local.CachedDojoEntity
import com.koms.app.data.local.CachedOrganisationEntity
import com.koms.app.data.local.CachedPublicAnnouncementEntity
import com.koms.app.data.local.CachedPublicCmsPageEntity
import com.koms.app.data.local.CachedPublicEventEntity
import com.koms.app.data.local.CachedPublicTournamentEntity
import com.koms.app.data.local.PublicCatalogDao
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PublicAnnouncement
import com.koms.app.domain.model.PublicCategory
import com.koms.app.domain.model.PublicCmsPage
import com.koms.app.domain.model.PublicCmsSection
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicDojoDetail
import com.koms.app.domain.model.PublicDojoInstructor
import com.koms.app.domain.model.PublicDojoMaster
import com.koms.app.domain.model.PublicDojoSummary
import com.koms.app.domain.model.PublicEvent
import com.koms.app.domain.model.PublicGalleryItem
import com.koms.app.domain.model.PublicHomeData
import com.koms.app.domain.model.PublicKarateStyle
import com.koms.app.domain.model.PublicOrganisation
import com.koms.app.domain.model.PublicTournament
import com.koms.app.domain.model.PublicTournamentCategory
import com.koms.app.domain.model.StudentApplicationConfirmation
import com.koms.app.domain.model.StudentApplicationSubmission
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.domain.repository.PublicPortalRepository
import com.koms.app.ui.components.KomsImageMemoryCache
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PublicPortalRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val publicCatalogDao: PublicCatalogDao,
    private val syncMetadataDao: AppSyncMetadataDao,
    private val errorParser: ApiErrorParser,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : PublicPortalRepository {

    override suspend fun loadHome(): Result<PublicDataResult<PublicHomeData>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicHome()
            val nowMs = System.currentTimeMillis()
            val homeData = PublicHomeData(
                organisations = dto.organisations.map(::mapOrganisation),
                featuredDojos = dto.featuredDojos.map(::mapDojoSummary),
                upcomingEvents = dto.upcomingEvents.map(::mapEvent),
                upcomingTournaments = dto.upcomingTournaments.map(::mapTournament),
                announcements = dto.announcements.map(::mapAnnouncement),
            )
            cacheHomeData(dto.organisations, dto.featuredDojos, dto.upcomingEvents, dto.upcomingTournaments, dto.announcements, nowMs)
            PublicDataResult(data = homeData, isFromCache = false, lastSyncedEpochMs = nowMs)
        }.recoverCatching { throwable ->
            val cached = loadHomeFromCache()
            if (cached != null) {
                cached
            } else {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
        }
    }

    override suspend fun loadPublishedCms(): Result<PublicDataResult<List<PublicCmsPage>>> = withContext(dispatchers.io) {
        runCatching {
            val res = apiService.getPublicPublishedCms()
            val nowMs = System.currentTimeMillis()
            val pages = res.pages.map { p ->
                val flatConfig = p.config.mapValues { (_, v) ->
                    (v as? JsonPrimitive)?.content.orEmpty()
                }.filterValues { it.isNotBlank() }
                PublicCmsPage(
                    pageKey = p.pageKey,
                    title = p.title,
                    subtitle = p.subtitle,
                    version = p.version,
                    config = flatConfig,
                    publishedAtIso = p.publishedAt,
                    sections = p.sections.sortedBy { it.sortOrder }.map { sec ->
                        PublicCmsSection(
                            sectionKey = sec.sectionKey,
                            sectionType = sec.sectionType,
                            title = sec.title,
                            sortOrder = sec.sortOrder,
                            config = sec.config.mapValues { (_, v) ->
                                (v as? JsonPrimitive)?.content.orEmpty()
                            }.filterValues { it.isNotBlank() },
                        )
                    },
                )
            }
            publicCatalogDao.replaceCmsPages(
                res.pages.map { p ->
                    val flatConfig = p.config.mapValues { (_, v) ->
                        (v as? JsonPrimitive)?.content.orEmpty()
                    }
                    CachedPublicCmsPageEntity(
                        pageKey = p.pageKey,
                        title = p.title,
                        subtitle = p.subtitle,
                        version = p.version,
                        configJson = json.encodeToString(
                            MapSerializer(String.serializer(), String.serializer()),
                            flatConfig,
                        ),
                        publishedAtIso = p.publishedAt,
                        sectionsJson = json.encodeToString(
                            ListSerializer(CmsSectionDto.serializer()),
                            p.sections,
                        ),
                        cachedAtEpochMs = nowMs,
                    )
                },
            )
            updateSyncTimestamp(SYNC_KEY_CMS, nowMs)
            PublicDataResult(data = pages, isFromCache = false, lastSyncedEpochMs = nowMs)
        }.recoverCatching { throwable ->
            val lastSynced = getSyncTimestamp(SYNC_KEY_CMS)
            if (!isSyncFresh(lastSynced)) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val cached = publicCatalogDao.getAllCmsPages().map { entity ->
                val cfg = runCatching {
                    json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), entity.configJson)
                }.getOrDefault(emptyMap())
                val secs = runCatching {
                    json.decodeFromString(ListSerializer(CmsSectionDto.serializer()), entity.sectionsJson)
                }.getOrDefault(emptyList())
                PublicCmsPage(
                    pageKey = entity.pageKey,
                    title = entity.title,
                    subtitle = entity.subtitle,
                    version = entity.version,
                    config = cfg,
                    publishedAtIso = entity.publishedAtIso,
                    sections = secs.sortedBy { it.sortOrder }.map { sec ->
                        PublicCmsSection(
                            sectionKey = sec.sectionKey,
                            sectionType = sec.sectionType,
                            title = sec.title,
                            sortOrder = sec.sortOrder,
                            config = sec.config.mapValues { (_, v) ->
                                (v as? JsonPrimitive)?.content.orEmpty()
                            }.filterValues { it.isNotBlank() },
                        )
                    },
                )
            }
            if (cached.isEmpty()) throw ApiException(errorParser.parse(throwable), throwable)
            PublicDataResult(data = cached, isFromCache = true, lastSyncedEpochMs = lastSynced)
        }
    }

    override suspend fun loadCategories(): Result<List<PublicCategory>> = withContext(dispatchers.io) {
        runCatching {
            apiService.getPublicCategories().map(::mapCategory)
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun loadStyles(): Result<List<PublicKarateStyle>> = withContext(dispatchers.io) {
        runCatching {
            apiService.getPublicStyles().map(::mapStyle)
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun loadAnnouncements(
        page: Int,
        limit: Int,
    ): Result<PublicDataResult<PaginatedList<PublicAnnouncement>>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicAnnouncements(page = page, limit = limit)
            val nowMs = System.currentTimeMillis()
            val items = dto.items.map(::mapAnnouncement).distinctBy { it.id }
            if (page == 1) {
                publicCatalogDao.replaceAnnouncements(items.map { it.toEntity(nowMs) })
                updateSyncTimestamp(SYNC_KEY_ANNOUNCEMENTS, nowMs)
            } else if (items.isNotEmpty()) {
                publicCatalogDao.upsertAnnouncements(items.map { it.toEntity(nowMs) })
            }
            PublicDataResult(
                data = PaginatedList(
                    items = items,
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val lastSynced = getSyncTimestamp(SYNC_KEY_ANNOUNCEMENTS)
            if (!isSyncFresh(lastSynced)) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val nowInstant = Instant.now()
            val cached = publicCatalogDao.getAllAnnouncements()
                .map { it.toDomain() }
                .filter { isAnnouncementActive(it, nowInstant) }
                .distinctBy { it.id }
            if (cached.isEmpty()) throw ApiException(errorParser.parse(throwable), throwable)
            PublicDataResult(
                data = PaginatedList(
                    items = cached,
                    page = 1,
                    limit = cached.size.coerceAtLeast(1),
                    total = cached.size,
                    hasMore = false,
                ),
                isFromCache = true,
                lastSyncedEpochMs = lastSynced,
            )
        }
    }

    override suspend fun invalidatePublicCaches() = withContext(dispatchers.io) {
        publicCatalogDao.clearOrganisations()
        publicCatalogDao.clearDojos()
        publicCatalogDao.clearEvents()
        publicCatalogDao.clearTournaments()
        publicCatalogDao.clearAnnouncements()
        publicCatalogDao.clearCmsPages()
        syncMetadataDao.clearAll()
        KomsImageMemoryCache.clear()
    }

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
    ): Result<PublicDataResult<PaginatedList<PublicDojoSummary>>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicDojos(
                query = query?.takeIf { it.isNotBlank() },
                city = city?.takeIf { it.isNotBlank() },
                area = area?.takeIf { it.isNotBlank() },
                state = state?.takeIf { it.isNotBlank() },
                lat = lat,
                lng = lng,
                sort = sort?.takeIf { it.isNotBlank() },
                page = page,
                limit = limit,
            )
            val nowMs = System.currentTimeMillis()
            val items = dto.items.map(::mapDojoSummary)
            if (page == 1 && query.isNullOrBlank() && city.isNullOrBlank() && area.isNullOrBlank() && state.isNullOrBlank() && sort.isNullOrBlank()) {
                publicCatalogDao.replaceDojos(items.map { it.toEntity(nowMs) })
                updateSyncTimestamp(SYNC_KEY_DOJOS, nowMs)
            } else if (items.isNotEmpty()) {
                publicCatalogDao.upsertDojos(items.map { it.toEntity(nowMs) })
            }
            PublicDataResult(
                data = PaginatedList(
                    items = items,
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val lastSynced = getSyncTimestamp(SYNC_KEY_DOJOS)
            if (!isSyncFresh(lastSynced)) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val cachedAll = publicCatalogDao.getAllDojos().map { it.toDomain() }
            if (cachedAll.isEmpty()) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val filtered = cachedAll.filter { dojo ->
                val matchesQuery = query.isNullOrBlank() ||
                    dojo.name.contains(query, ignoreCase = true) ||
                    dojo.code.contains(query, ignoreCase = true) ||
                    (dojo.city?.contains(query, ignoreCase = true) == true) ||
                    (dojo.state?.contains(query, ignoreCase = true) == true)
                val matchesCity = city.isNullOrBlank() || dojo.city.equals(city, ignoreCase = true)
                val matchesState = state.isNullOrBlank() || dojo.state.equals(state, ignoreCase = true)
                matchesQuery && matchesCity && matchesState
            }
            PublicDataResult(
                data = PaginatedList(
                    items = filtered,
                    page = 1,
                    limit = filtered.size.coerceAtLeast(1),
                    total = filtered.size,
                    hasMore = false,
                ),
                isFromCache = true,
                lastSyncedEpochMs = lastSynced,
            )
        }
    }

    override suspend fun loadDojoDetail(dojoId: String): Result<PublicDataResult<PublicDojoDetail>> =
        withContext(dispatchers.io) {
            runCatching {
                val dto = apiService.getPublicDojoDetail(dojoId)
                val nowMs = System.currentTimeMillis()
                val summary = PublicDojoSummary(
                    id = dto.id,
                    organisationId = dto.organisationId,
                    organisationName = dto.organisationName,
                    name = dto.name,
                    code = dto.code,
                    address = dto.address,
                    area = dto.area,
                    city = dto.city,
                    district = dto.district,
                    state = dto.state,
                    pinCode = dto.pinCode,
                    country = dto.country,
                    latitude = dto.latitude,
                    longitude = dto.longitude,
                    distanceKm = dto.distanceKm,
                    coverImageUrl = dto.coverImageUrl,
                    trainingInfo = dto.trainingInfo,
                    entryFeeInr = dto.entryFeeInr,
                    monthlyFeeInr = dto.monthlyFeeInr,
                    masterName = dto.masterName ?: dto.master?.fullName,
                    masterBeltRank = dto.masterBeltRank ?: dto.master?.rank,
                    masterExperienceYears = dto.masterExperienceYears ?: dto.master?.experienceYears,
                    approvalStatus = dto.approvalStatus,
                    googleMapsUrl = dto.googleMapsUrl,
                    classDays = dto.classDays,
                    contactNumber = dto.contactNumber,
                    karateStyles = dto.karateStyles.map(::mapStyle),
                )
                val master = dto.master?.let {
                    PublicDojoMaster(
                        fullName = it.fullName,
                        rank = it.rank,
                        experienceYears = it.experienceYears,
                        trainedUnder = it.trainedUnder,
                        achievements = it.achievements,
                        age = it.age,
                        professionalWork = it.professionalWork,
                        avatarUrl = it.avatarUrl,
                    )
                }
                val instructors = dto.instructors.map {
                    PublicDojoInstructor(
                        id = it.id,
                        fullName = it.fullName,
                        beltRank = it.beltRank,
                        experienceYears = it.experienceYears,
                        profileImageUrl = it.profileImageUrl,
                        isPrimary = it.isPrimary,
                        status = it.status,
                    )
                }
                val events = dto.upcomingEvents.map(::mapEvent)
                publicCatalogDao.upsertDojos(listOf(summary.toEntity(nowMs)))
                if (events.isNotEmpty()) {
                    publicCatalogDao.upsertEvents(events.map { it.toEntity(nowMs) })
                }
                PublicDataResult(
                    data = PublicDojoDetail(
                        dojo = summary,
                        contactNumber = dto.contactNumber,
                        email = dto.email,
                        master = master,
                        instructors = instructors,
                        upcomingEvents = events,
                    ),
                    isFromCache = false,
                    lastSyncedEpochMs = nowMs,
                )
            }.recoverCatching { throwable ->
                val cachedDojo = publicCatalogDao.getDojoById(dojoId)?.toDomain()
                    ?: throw ApiException(errorParser.parse(throwable), throwable)
                val cachedEvents = publicCatalogDao.getEventsByDojoId(dojoId).map { it.toDomain() }
                PublicDataResult(
                    data = PublicDojoDetail(dojo = cachedDojo, upcomingEvents = cachedEvents),
                    isFromCache = true,
                    lastSyncedEpochMs = getSyncTimestamp(SYNC_KEY_DOJOS),
                )
            }
        }

    override suspend fun loadEvents(
        timeframe: TimeframeFilter,
        dojoId: String?,
        page: Int,
        limit: Int,
    ): Result<PublicDataResult<PaginatedList<PublicEvent>>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicEvents(
                timeframe = timeframe.apiValue,
                dojoId = dojoId,
                page = page,
                limit = limit,
            )
            val nowMs = System.currentTimeMillis()
            val items = dto.items.map(::mapEvent)
            if (page == 1 && dojoId == null && timeframe == TimeframeFilter.UPCOMING) {
                publicCatalogDao.replaceEvents(items.map { it.toEntity(nowMs) })
                updateSyncTimestamp(SYNC_KEY_EVENTS, nowMs)
            } else if (items.isNotEmpty()) {
                publicCatalogDao.upsertEvents(items.map { it.toEntity(nowMs) })
            }
            PublicDataResult(
                data = PaginatedList(
                    items = items,
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val lastSynced = getSyncTimestamp(SYNC_KEY_EVENTS)
            if (!isSyncFresh(lastSynced)) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val cachedAll = publicCatalogDao.getAllEvents().map { it.toDomain() }
            if (cachedAll.isEmpty()) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val nowInstant = Instant.now()
            val filtered = cachedAll.filter { event ->
                val matchesDojo = dojoId == null || event.dojoId == dojoId
                val endsAt = runCatching { Instant.parse(event.endsAtIso) }.getOrNull()
                val matchesTimeframe = when (timeframe) {
                    TimeframeFilter.UPCOMING -> endsAt == null || !endsAt.isBefore(nowInstant)
                    TimeframeFilter.PAST -> endsAt != null && endsAt.isBefore(nowInstant)
                    TimeframeFilter.ALL -> true
                }
                matchesDojo && matchesTimeframe
            }
            PublicDataResult(
                data = PaginatedList(
                    items = filtered,
                    page = 1,
                    limit = filtered.size.coerceAtLeast(1),
                    total = filtered.size,
                    hasMore = false,
                ),
                isFromCache = true,
                lastSyncedEpochMs = lastSynced,
            )
        }
    }

    override suspend fun loadEventDetail(eventId: String): Result<PublicDataResult<PublicEvent>> =
        withContext(dispatchers.io) {
            runCatching {
                val dto = apiService.getPublicEventDetail(eventId)
                val nowMs = System.currentTimeMillis()
                val event = mapEvent(dto)
                publicCatalogDao.upsertEvents(listOf(event.toEntity(nowMs)))
                PublicDataResult(data = event, isFromCache = false, lastSyncedEpochMs = nowMs)
            }.recoverCatching { throwable ->
                val cached = publicCatalogDao.getEventById(eventId)?.toDomain()
                    ?: throw ApiException(errorParser.parse(throwable), throwable)
                PublicDataResult(
                    data = cached,
                    isFromCache = true,
                    lastSyncedEpochMs = getSyncTimestamp(SYNC_KEY_EVENTS),
                )
            }
        }

    override suspend fun loadTournaments(
        timeframe: TimeframeFilter,
        dojoId: String?,
        page: Int,
        limit: Int,
    ): Result<PublicDataResult<PaginatedList<PublicTournament>>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicTournaments(
                timeframe = timeframe.apiValue,
                dojoId = dojoId,
                page = page,
                limit = limit,
            )
            val nowMs = System.currentTimeMillis()
            val items = dto.items.map(::mapTournament)
            if (page == 1 && dojoId == null && timeframe == TimeframeFilter.UPCOMING) {
                publicCatalogDao.replaceTournaments(items.map { it.toEntity(nowMs) })
                updateSyncTimestamp(SYNC_KEY_TOURNAMENTS, nowMs)
            } else if (items.isNotEmpty()) {
                publicCatalogDao.upsertTournaments(items.map { it.toEntity(nowMs) })
            }
            PublicDataResult(
                data = PaginatedList(
                    items = items,
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val cachedAll = publicCatalogDao.getAllTournaments().map { it.toDomain() }
            if (cachedAll.isEmpty()) {
                throw ApiException(errorParser.parse(throwable), throwable)
            }
            val today = LocalDate.now()
            val filtered = cachedAll.filter { tournament ->
                val matchesDojo = dojoId == null || tournament.hostDojoId == dojoId
                val date = runCatching { LocalDate.parse(tournament.tournamentDateIso) }.getOrNull()
                val matchesTimeframe = when (timeframe) {
                    TimeframeFilter.UPCOMING -> date == null || !date.isBefore(today)
                    TimeframeFilter.PAST -> date != null && date.isBefore(today)
                    TimeframeFilter.ALL -> true
                }
                matchesDojo && matchesTimeframe
            }
            PublicDataResult(
                data = PaginatedList(
                    items = filtered,
                    page = 1,
                    limit = filtered.size.coerceAtLeast(1),
                    total = filtered.size,
                    hasMore = false,
                ),
                isFromCache = true,
                lastSyncedEpochMs = getSyncTimestamp(SYNC_KEY_TOURNAMENTS),
            )
        }
    }

    override suspend fun loadTournamentDetail(
        tournamentId: String,
    ): Result<PublicDataResult<PublicTournament>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicTournamentDetail(tournamentId)
            val nowMs = System.currentTimeMillis()
            val tournament = mapTournament(dto)
            publicCatalogDao.upsertTournaments(listOf(tournament.toEntity(nowMs)))
            PublicDataResult(data = tournament, isFromCache = false, lastSyncedEpochMs = nowMs)
        }.recoverCatching { throwable ->
            val cached = publicCatalogDao.getTournamentById(tournamentId)?.toDomain()
                ?: throw ApiException(errorParser.parse(throwable), throwable)
            PublicDataResult(
                data = cached,
                isFromCache = true,
                lastSyncedEpochMs = getSyncTimestamp(SYNC_KEY_TOURNAMENTS),
            )
        }
    }

    override suspend fun submitStudentApplication(
        submission: StudentApplicationSubmission,
    ): Result<StudentApplicationConfirmation> = withContext(dispatchers.io) {
        runCatching {
            val response = apiService.submitStudentApplication(
                CreateStudentApplicationRequestDto(
                    dojoId = submission.dojoId,
                    applicantName = submission.applicantName.trim(),
                    applicantEmail = submission.applicantEmail.trim().lowercase(),
                    applicantPhone = submission.applicantPhone.trim(),
                    dateOfBirth = submission.dateOfBirth?.takeIf { it.isNotBlank() },
                    guardianName = submission.guardianName?.takeIf { it.isNotBlank() },
                    previousExperience = submission.previousExperience?.takeIf { it.isNotBlank() },
                    gender = submission.gender?.takeIf { it.isNotBlank() },
                    bloodGroup = submission.bloodGroup?.takeIf { it.isNotBlank() },
                    fatherName = submission.fatherName?.takeIf { it.isNotBlank() },
                    motherName = submission.motherName?.takeIf { it.isNotBlank() },
                    whatsappNumber = submission.whatsappNumber?.takeIf { it.isNotBlank() },
                    alternateNumber = submission.alternateNumber?.takeIf { it.isNotBlank() },
                    address = submission.address?.takeIf { it.isNotBlank() },
                    profilePhotoUrl = submission.profilePhotoUrl?.takeIf { it.isNotBlank() },
                ),
            )
            StudentApplicationConfirmation(
                applicationId = response.applicationId,
                referenceCode = response.referenceCode,
                organisationId = response.organisationId,
                dojoId = response.dojoId,
                dojoName = response.dojoName,
                applicantName = response.applicantName,
                applicantEmail = response.applicantEmail,
                status = response.status,
                submittedAtIso = response.submittedAt,
                message = response.message,
            )
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun submitTransferRequest(
        targetDojoId: String,
        reason: String?,
    ): Result<StudentApplicationConfirmation> = withContext(dispatchers.io) {
        runCatching {
            val response = apiService.submitTransferRequest(
                CreateTransferRequestDto(
                    targetDojoId = targetDojoId,
                    reason = reason?.takeIf { it.isNotBlank() },
                ),
            )
            StudentApplicationConfirmation(
                applicationId = response.applicationId,
                referenceCode = response.referenceCode,
                organisationId = response.organisationId,
                dojoId = response.dojoId,
                dojoName = response.dojoName,
                applicantName = response.applicantName,
                applicantEmail = response.applicantEmail,
                status = response.status,
                submittedAtIso = response.submittedAt,
                message = response.message,
            )
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    override suspend fun syncPublicCatalogForOffline(): Boolean = withContext(dispatchers.io) {
        runCatching {
            val home = apiService.getPublicHome()
            val dojos = apiService.getPublicDojos(page = 1, limit = 50)
            val events = apiService.getPublicEvents(timeframe = "upcoming", page = 1, limit = 50)
            val tournaments = apiService.getPublicTournaments(timeframe = "upcoming", page = 1, limit = 50)
            val nowMs = System.currentTimeMillis()
            cacheHomeData(
                organisations = home.organisations,
                dojos = dojos.items,
                events = events.items,
                tournaments = tournaments.items,
                announcements = home.announcements,
                nowMs = nowMs,
            )
            true
        }.getOrDefault(false)
    }

    private suspend fun cacheHomeData(
        organisations: List<PublicOrganisationDto>,
        dojos: List<PublicDojoSummaryDto>,
        events: List<PublicEventItemDto>,
        tournaments: List<PublicTournamentItemDto>,
        announcements: List<PublicAnnouncementItemDto>,
        nowMs: Long,
    ) {
        publicCatalogDao.replaceOrganisations(
            organisations.map { org ->
                CachedOrganisationEntity(
                    id = org.id,
                    name = org.name,
                    slug = org.slug,
                    karateStylesJson = json.encodeToString(
                        ListSerializer(PublicKarateStyleDto.serializer()),
                        org.karateStyles,
                    ),
                    cachedAtEpochMs = nowMs,
                )
            },
        )
        publicCatalogDao.replaceDojos(dojos.map { mapDojoSummary(it).toEntity(nowMs) })
        publicCatalogDao.replaceEvents(events.map { mapEvent(it).toEntity(nowMs) })
        publicCatalogDao.replaceTournaments(tournaments.map { mapTournament(it).toEntity(nowMs) })
        publicCatalogDao.replaceAnnouncements(
            announcements.map { item ->
                CachedPublicAnnouncementEntity(
                    id = item.id,
                    organisationId = item.organisationId,
                    dojoId = item.dojoId,
                    dojoName = item.dojoName,
                    title = item.title,
                    shortDescription = item.shortDescription,
                    body = item.body,
                    coverImageUrl = item.coverImageUrl,
                    publishedAtIso = item.publishedAt,
                    expiresAtIso = item.expiresAt,
                    cachedAtEpochMs = nowMs,
                )
            },
        )
        updateSyncTimestamp(SYNC_KEY_HOME, nowMs)
    }

    private suspend fun loadHomeFromCache(): PublicDataResult<PublicHomeData>? {
        val lastSynced = getSyncTimestamp(SYNC_KEY_HOME)
        if (!isSyncFresh(lastSynced)) {
            return null
        }
        val orgs = publicCatalogDao.getOrganisations()
        val dojos = publicCatalogDao.getAllDojos()
        val nowInstant = Instant.now()
        val events = publicCatalogDao.getAllEvents().filter { entity ->
            val endsAt = runCatching { Instant.parse(entity.endsAtIso) }.getOrNull()
            endsAt == null || !endsAt.isBefore(nowInstant)
        }
        val tournaments = publicCatalogDao.getAllTournaments()
        val announcements = publicCatalogDao.getAllAnnouncements()
            .map { it.toDomain() }
            .filter { isAnnouncementActive(it, nowInstant) }

        if (orgs.isEmpty() && dojos.isEmpty() && events.isEmpty() && tournaments.isEmpty() && announcements.isEmpty()) {
            return null
        }

        return PublicDataResult(
            data = PublicHomeData(
                organisations = orgs.map { entity ->
                    PublicOrganisation(
                        id = entity.id,
                        name = entity.name,
                        slug = entity.slug,
                        karateStyles = decodeStyles(entity.karateStylesJson),
                    )
                },
                featuredDojos = dojos.take(5).map { it.toDomain() },
                upcomingEvents = events.take(5).map { it.toDomain() },
                upcomingTournaments = tournaments.take(5).map { it.toDomain() },
                announcements = announcements,
            ),
            isFromCache = true,
            lastSyncedEpochMs = lastSynced,
        )
    }

    private fun isSyncFresh(lastSyncedEpochMs: Long?, nowMs: Long = System.currentTimeMillis()): Boolean =
        lastSyncedEpochMs != null && (nowMs - lastSyncedEpochMs) <= PUBLIC_CACHE_TTL_MS

    private fun isAnnouncementActive(item: PublicAnnouncement, nowInstant: Instant): Boolean {
        val pubAt = runCatching { Instant.parse(item.publishedAtIso) }.getOrNull()
        if (pubAt != null && pubAt.isAfter(nowInstant)) return false
        val expAt = item.expiresAtIso?.let { runCatching { Instant.parse(it) }.getOrNull() }
        return expAt == null || expAt.isAfter(nowInstant)
    }

    private suspend fun updateSyncTimestamp(key: String, epochMs: Long) {
        syncMetadataDao.upsert(AppSyncMetadataEntity(key = key, lastSyncedEpochMs = epochMs))
    }

    private suspend fun getSyncTimestamp(key: String): Long? =
        syncMetadataDao.observeByKey(key).firstOrNull()?.lastSyncedEpochMs

    private fun mapCategory(dto: PublicCategoryDto) = PublicCategory(
        id = dto.id,
        name = dto.name,
        code = dto.code,
        description = dto.description,
        imageUrl = dto.imageUrl,
        displayOrder = dto.displayOrder,
    )

    private fun mapStyle(dto: PublicKarateStyleDto) = PublicKarateStyle(
        id = dto.id,
        name = dto.name,
        code = dto.code,
        description = dto.description,
        categoryId = dto.categoryId,
        imageUrl = dto.imageUrl,
        features = dto.features,
        displayOrder = dto.displayOrder,
    )

    private fun mapOrganisation(dto: PublicOrganisationDto) = PublicOrganisation(
        id = dto.id,
        name = dto.name,
        slug = dto.slug,
        karateStyles = dto.karateStyles.map(::mapStyle),
    )

    private fun mapDojoSummary(dto: PublicDojoSummaryDto) = PublicDojoSummary(
        id = dto.id,
        organisationId = dto.organisationId,
        organisationName = dto.organisationName,
        name = dto.name,
        code = dto.code,
        address = dto.address,
        area = dto.area,
        city = dto.city,
        district = dto.district,
        state = dto.state,
        pinCode = dto.pinCode,
        country = dto.country,
        latitude = dto.latitude,
        longitude = dto.longitude,
        distanceKm = dto.distanceKm,
        coverImageUrl = dto.coverImageUrl,
        logoUrl = dto.logoUrl,
        description = dto.description,
        styleNames = dto.styleNames,
        socialLinks = dto.socialLinks,
        trainingInfo = dto.trainingInfo,
        entryFeeInr = dto.entryFeeInr,
        monthlyFeeInr = dto.monthlyFeeInr,
        masterName = dto.masterName,
        masterBeltRank = dto.masterBeltRank,
        masterExperienceYears = dto.masterExperienceYears,
        approvalStatus = dto.approvalStatus,
        googleMapsUrl = dto.googleMapsUrl,
        classDays = dto.classDays,
        contactNumber = dto.contactNumber,
        karateStyles = dto.karateStyles.map(::mapStyle),
    )

    override suspend fun loadGallery(
        page: Int,
        limit: Int,
    ): Result<PublicDataResult<PaginatedList<PublicGalleryItem>>> = withContext(dispatchers.io) {
        runCatching {
            val dto = apiService.getPublicGallery(page = page, limit = limit)
            val nowMs = System.currentTimeMillis()
            val items = dto.items.map { item ->
                PublicGalleryItem(
                    id = item.id,
                    organisationId = item.organisationId,
                    dojoId = item.dojoId,
                    dojoName = item.dojoName,
                    title = item.title,
                    imageUrl = item.imageUrl,
                    mimeType = item.mimeType,
                    createdAtIso = item.createdAt,
                )
            }
            PublicDataResult(
                data = PaginatedList(
                    items = items,
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            throw ApiException(errorParser.parse(throwable), throwable)
        }
    }

    private fun mapEvent(dto: PublicEventItemDto) = PublicEvent(
        id = dto.id,
        organisationId = dto.organisationId,
        dojoId = dto.dojoId,
        dojoName = dto.dojoName,
        title = dto.title,
        description = dto.description,
        eventType = dto.eventType,
        location = dto.location,
        startsAtIso = dto.startsAt,
        endsAtIso = dto.endsAt,
        maxParticipants = dto.maxParticipants,
        bannerUrl = dto.bannerUrl,
        registrationInfo = dto.registrationInfo,
        contactInfo = dto.contactInfo,
    )

    private fun mapTournament(dto: PublicTournamentItemDto) = PublicTournament(
        id = dto.id,
        organisationId = dto.organisationId,
        hostDojoId = dto.hostDojoId,
        hostDojoName = dto.hostDojoName,
        title = dto.title,
        description = dto.description,
        venue = dto.venue,
        tournamentDateIso = dto.tournamentDate,
        status = dto.status,
        categories = dto.categories.map { cat ->
            PublicTournamentCategory(
                id = cat.id,
                categoryType = cat.categoryType,
                kobudoEquipment = cat.kobudoEquipment,
                divisionName = cat.divisionName,
                ageGroup = cat.ageGroup,
                beltGroup = cat.beltGroup,
            )
        },
    )

    private fun mapAnnouncement(dto: PublicAnnouncementItemDto) = PublicAnnouncement(
        id = dto.id,
        organisationId = dto.organisationId,
        dojoId = dto.dojoId,
        dojoName = dto.dojoName,
        title = dto.title,
        body = dto.body,
        publishedAtIso = dto.publishedAt,
        expiresAtIso = dto.expiresAt,
        shortDescription = dto.shortDescription,
        coverImageUrl = dto.coverImageUrl,
    )

    private fun PublicAnnouncement.toEntity(nowMs: Long) = CachedPublicAnnouncementEntity(
        id = id,
        organisationId = organisationId,
        dojoId = dojoId,
        dojoName = dojoName,
        title = title,
        shortDescription = shortDescription,
        body = body,
        coverImageUrl = coverImageUrl,
        publishedAtIso = publishedAtIso,
        expiresAtIso = expiresAtIso,
        cachedAtEpochMs = nowMs,
    )

    private fun CachedPublicAnnouncementEntity.toDomain() = PublicAnnouncement(
        id = id,
        organisationId = organisationId,
        dojoId = dojoId,
        dojoName = dojoName,
        title = title,
        body = body,
        publishedAtIso = publishedAtIso,
        expiresAtIso = expiresAtIso,
        shortDescription = shortDescription,
        coverImageUrl = coverImageUrl,
    )

    private fun PublicDojoSummary.toEntity(nowMs: Long) = CachedDojoEntity(
        id = id,
        organisationId = organisationId,
        organisationName = organisationName,
        name = name,
        code = code,
        address = address,
        city = city,
        state = state,
        country = country,
        karateStylesJson = json.encodeToString(
            ListSerializer(PublicKarateStyleDto.serializer()),
            karateStyles.map { PublicKarateStyleDto(it.id, it.categoryId, it.name, it.code, it.description) },
        ),
        logoUrl = logoUrl,
        cachedAtEpochMs = nowMs,
    )

    private fun CachedDojoEntity.toDomain() = PublicDojoSummary(
        id = id,
        organisationId = organisationId,
        organisationName = organisationName,
        name = name,
        code = code,
        address = address,
        city = city,
        state = state,
        country = country,
        karateStyles = decodeStyles(karateStylesJson),
        logoUrl = logoUrl,
    )

    private fun PublicEvent.toEntity(nowMs: Long) = CachedPublicEventEntity(
        id = id,
        organisationId = organisationId,
        dojoId = dojoId,
        dojoName = dojoName,
        title = title,
        description = description,
        eventType = eventType,
        location = location,
        startsAtIso = startsAtIso,
        endsAtIso = endsAtIso,
        maxParticipants = maxParticipants,
        bannerUrl = bannerUrl,
        registrationInfo = registrationInfo,
        contactInfo = contactInfo,
        cachedAtEpochMs = nowMs,
    )

    private fun CachedPublicEventEntity.toDomain() = PublicEvent(
        id = id,
        organisationId = organisationId,
        dojoId = dojoId,
        dojoName = dojoName,
        title = title,
        description = description,
        eventType = eventType,
        location = location,
        startsAtIso = startsAtIso,
        endsAtIso = endsAtIso,
        maxParticipants = maxParticipants,
        bannerUrl = bannerUrl,
        registrationInfo = registrationInfo,
        contactInfo = contactInfo,
    )

    private fun PublicTournament.toEntity(nowMs: Long) = CachedPublicTournamentEntity(
        id = id,
        organisationId = organisationId,
        hostDojoId = hostDojoId,
        hostDojoName = hostDojoName,
        title = title,
        description = description,
        venue = venue,
        tournamentDateIso = tournamentDateIso,
        status = status,
        categoriesJson = json.encodeToString(
            ListSerializer(PublicTournamentCategoryDto.serializer()),
            categories.map {
                PublicTournamentCategoryDto(
                    id = it.id,
                    categoryType = it.categoryType,
                    kobudoEquipment = it.kobudoEquipment,
                    divisionName = it.divisionName,
                    ageGroup = it.ageGroup,
                    beltGroup = it.beltGroup,
                )
            },
        ),
        cachedAtEpochMs = nowMs,
    )

    private fun CachedPublicTournamentEntity.toDomain() = PublicTournament(
        id = id,
        organisationId = organisationId,
        hostDojoId = hostDojoId,
        hostDojoName = hostDojoName,
        title = title,
        description = description,
        venue = venue,
        tournamentDateIso = tournamentDateIso,
        status = status,
        categories = decodeCategories(categoriesJson),
    )

    private fun decodeStyles(raw: String): List<PublicKarateStyle> = runCatching {
        json.decodeFromString(ListSerializer(PublicKarateStyleDto.serializer()), raw)
            .map(::mapStyle)
    }.getOrDefault(emptyList())

    private fun decodeCategories(raw: String): List<PublicTournamentCategory> = runCatching {
        json.decodeFromString(ListSerializer(PublicTournamentCategoryDto.serializer()), raw)
            .map {
                PublicTournamentCategory(
                    id = it.id,
                    categoryType = it.categoryType,
                    kobudoEquipment = it.kobudoEquipment,
                    divisionName = it.divisionName,
                    ageGroup = it.ageGroup,
                    beltGroup = it.beltGroup,
                )
            }
    }.getOrDefault(emptyList())

    private companion object {
        const val PUBLIC_CACHE_TTL_MS = 15 * 60 * 1000L
        const val SYNC_KEY_HOME = "public_home"
        const val SYNC_KEY_CMS = "public_cms"
        const val SYNC_KEY_DOJOS = "public_dojos"
        const val SYNC_KEY_EVENTS = "public_events"
        const val SYNC_KEY_TOURNAMENTS = "public_tournaments"
        const val SYNC_KEY_ANNOUNCEMENTS = "public_announcements"
    }
}
