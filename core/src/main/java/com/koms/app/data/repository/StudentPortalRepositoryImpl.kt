package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.PaginatedResponseDto
import com.koms.app.core.network.StudentAchievementItemDto
import com.koms.app.core.network.StudentAnnouncementItemDto
import com.koms.app.core.network.StudentAttendanceResponseDto
import com.koms.app.core.network.StudentBeltRankDto
import com.koms.app.core.network.StudentCertificateItemDto
import com.koms.app.core.network.StudentDashboardDto
import com.koms.app.core.network.StudentEventRegistrationDto
import com.koms.app.core.network.StudentFeeReceiptDto
import com.koms.app.core.network.StudentFeesResponseDto
import com.koms.app.core.network.StudentGradingResponseDto
import com.koms.app.core.network.StudentNotificationItemDto
import com.koms.app.core.network.StudentNotificationsResponseDto
import com.koms.app.core.network.StudentProfileDto
import com.koms.app.core.network.StudentQrTokenDto
import com.koms.app.core.network.StudentTournamentParticipationDto
import com.koms.app.core.network.UpdateStudentProfileRequestDto
import com.koms.app.core.network.VerifyStudentQrRequestDto
import com.koms.app.data.local.CachedStudentSnapshotEntity
import com.koms.app.data.local.StudentCacheDao
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PortalRole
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
import com.koms.app.domain.model.StudentEventRegistration
import com.koms.app.domain.model.StudentFeeAssessment
import com.koms.app.domain.model.StudentFeeReceipt
import com.koms.app.domain.model.StudentFeeSummary
import com.koms.app.domain.model.StudentFeesData
import com.koms.app.domain.model.StudentGradingData
import com.koms.app.domain.model.StudentGradingRecord
import com.koms.app.domain.model.StudentMonthlyAttendance
import com.koms.app.domain.model.StudentNotification
import com.koms.app.domain.model.StudentNotificationsData
import com.koms.app.domain.model.StudentTournamentParticipation
import com.koms.app.domain.model.StudentTournamentResult
import com.koms.app.domain.model.StudentProfile
import com.koms.app.domain.model.StudentQrToken
import com.koms.app.domain.model.StudentQrVerificationResult
import com.koms.app.domain.model.StudentRecentActivity
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.StudentPortalRepository
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudentPortalRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val studentCacheDao: StudentCacheDao,
    private val authRepository: AuthRepository,
    private val errorParser: ApiErrorParser,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : StudentPortalRepository {

    private fun requireActiveStudentUserId(): String {
        val state = authRepository.sessionState.value
        if (state !is SessionState.Authenticated || state.session.portalRole != PortalRole.STUDENT) {
            throw ApiException(
                ApiError(
                    statusCode = 403,
                    message = "Active student portal session is required",
                ),
            )
        }
        return state.session.userId
    }

    override suspend fun loadDashboard(): Result<StudentDataResult<StudentDashboardData>> =
        withContext(dispatchers.io) {
            runCatching {
                val userId = requireActiveStudentUserId()
                studentCacheDao.clearOtherUsers(userId)
                val dto = apiService.getStudentDashboard()
                val nowMs = System.currentTimeMillis()
                // Never cache signed QR verification tokens in Room.
                val sanitizedForCache = dto.copy(
                    qrPreview = dto.qrPreview.copy(token = ""),
                )
                saveSnapshot(KEY_DASHBOARD, userId, StudentDashboardDto.serializer(), sanitizedForCache, nowMs)
                StudentDataResult(
                    data = mapDashboard(dto, includeQrToken = true),
                    isFromCache = false,
                    lastSyncedEpochMs = nowMs,
                )
            }.recoverCatching { throwable ->
                val userId = requireActiveStudentUserId()
                val cached = loadSnapshot(KEY_DASHBOARD, userId, StudentDashboardDto.serializer())
                    ?: throw wrapError(throwable)
                StudentDataResult(
                    data = mapDashboard(cached.first, includeQrToken = false),
                    isFromCache = true,
                    lastSyncedEpochMs = cached.second,
                )
            }
        }

    override suspend fun loadProfile(): Result<StudentDataResult<StudentProfile>> =
        withContext(dispatchers.io) {
            runCatching {
                val userId = requireActiveStudentUserId()
                val dto = apiService.getStudentProfile()
                val nowMs = System.currentTimeMillis()
                saveSnapshot(KEY_PROFILE, userId, StudentProfileDto.serializer(), dto, nowMs)
                StudentDataResult(
                    data = mapProfile(dto),
                    isFromCache = false,
                    lastSyncedEpochMs = nowMs,
                )
            }.recoverCatching { throwable ->
                val userId = requireActiveStudentUserId()
                val cached = loadSnapshot(KEY_PROFILE, userId, StudentProfileDto.serializer())
                    ?: throw wrapError(throwable)
                StudentDataResult(
                    data = mapProfile(cached.first),
                    isFromCache = true,
                    lastSyncedEpochMs = cached.second,
                )
            }
        }

    override suspend fun updateProfile(
        phone: String?,
        email: String?,
        primaryWhatsapp: String?,
        alternatePhone: String?,
        residentialAddress: String?,
    ): Result<StudentProfile> =
        withContext(dispatchers.io) {
            runCatching {
                val userId = requireActiveStudentUserId()
                val updated = apiService.updateStudentProfile(
                    UpdateStudentProfileRequestDto(
                        phone = phone?.trim()?.takeIf { it.isNotBlank() },
                        email = email?.trim()?.lowercase()?.takeIf { it.isNotBlank() },
                        primaryWhatsapp = primaryWhatsapp?.trim()?.takeIf { it.isNotBlank() },
                        alternatePhone = alternatePhone?.trim()?.takeIf { it.isNotBlank() },
                        residentialAddress = residentialAddress?.trim()?.takeIf { it.isNotBlank() },
                    ),
                )
                saveSnapshot(KEY_PROFILE, userId, StudentProfileDto.serializer(), updated, System.currentTimeMillis())
                mapProfile(updated)
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun fetchQrId(): Result<StudentQrToken> = withContext(dispatchers.io) {
        runCatching {
            requireActiveStudentUserId()
            mapQrToken(apiService.getStudentQrId())
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun verifyQrId(token: String): Result<StudentQrVerificationResult> =
        withContext(dispatchers.io) {
            runCatching {
                requireActiveStudentUserId()
                val dto = apiService.verifyStudentQrId(VerifyStudentQrRequestDto(token = token))
                StudentQrVerificationResult(
                    valid = dto.valid,
                    reason = dto.reason,
                    membershipNumber = dto.membershipNumber,
                    membershipStatus = dto.membershipStatus,
                    dojoName = dto.dojoName,
                    expiresAtEpochMs = dto.expiresAtEpochMs,
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadAttendance(
        status: AttendanceFilterStatus,
        month: String?,
        from: String?,
        to: String?,
        page: Int,
        limit: Int,
    ): Result<StudentDataResult<StudentAttendanceData>> = withContext(dispatchers.io) {
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentAttendance(
                status = status.apiValue,
                month = month?.takeIf { it.isNotBlank() },
                from = from?.takeIf { it.isNotBlank() },
                to = to?.takeIf { it.isNotBlank() },
                page = page,
                limit = limit,
            )
            val nowMs = System.currentTimeMillis()
            if (page == 1 && status == AttendanceFilterStatus.ALL && month.isNullOrBlank() && from.isNullOrBlank() && to.isNullOrBlank()) {
                saveSnapshot(KEY_ATTENDANCE, userId, StudentAttendanceResponseDto.serializer(), dto, nowMs)
            }
            StudentDataResult(
                data = mapAttendance(dto),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_ATTENDANCE, userId, StudentAttendanceResponseDto.serializer())
                ?: throw wrapError(throwable)
            val mapped = mapAttendance(cached.first)
            val filteredItems = mapped.records.items.filter { rec ->
                val matchesStatus = status == AttendanceFilterStatus.ALL || rec.status == status.apiValue
                val matchesMonth = month.isNullOrBlank() || rec.sessionDate.startsWith(month)
                val matchesFrom = from.isNullOrBlank() || rec.sessionDate >= from
                val matchesTo = to.isNullOrBlank() || rec.sessionDate <= to
                matchesStatus && matchesMonth && matchesFrom && matchesTo
            }
            StudentDataResult(
                data = mapped.copy(
                    records = PaginatedList(
                        items = filteredItems,
                        page = 1,
                        limit = filteredItems.size.coerceAtLeast(1),
                        total = filteredItems.size,
                        hasMore = false,
                    ),
                ),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadGradings(): Result<StudentDataResult<StudentGradingData>> =
        withContext(dispatchers.io) {
            runCatching {
                val userId = requireActiveStudentUserId()
                val dto = apiService.getStudentGradings()
                val nowMs = System.currentTimeMillis()
                saveSnapshot(KEY_GRADINGS, userId, StudentGradingResponseDto.serializer(), dto, nowMs)
                StudentDataResult(
                    data = mapGradings(dto),
                    isFromCache = false,
                    lastSyncedEpochMs = nowMs,
                )
            }.recoverCatching { throwable ->
                val userId = requireActiveStudentUserId()
                val cached = loadSnapshot(KEY_GRADINGS, userId, StudentGradingResponseDto.serializer())
                    ?: throw wrapError(throwable)
                StudentDataResult(
                    data = mapGradings(cached.first),
                    isFromCache = true,
                    lastSyncedEpochMs = cached.second,
                )
            }
        }

    override suspend fun loadAchievements(
        category: String?,
        page: Int,
        limit: Int,
    ): Result<StudentDataResult<PaginatedList<StudentAchievement>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(StudentAchievementItemDto.serializer())
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentAchievements(
                category = category?.takeIf { it.isNotBlank() },
                page = page,
                limit = limit,
            )
            val nowMs = System.currentTimeMillis()
            if (page == 1 && category.isNullOrBlank()) {
                saveSnapshot(KEY_ACHIEVEMENTS, userId, serializer, dto, nowMs)
            }
            StudentDataResult(
                data = PaginatedList(
                    items = dto.items.map(::mapAchievement),
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_ACHIEVEMENTS, userId, serializer)
                ?: throw wrapError(throwable)
            val filtered = cached.first.items.map(::mapAchievement).filter { item ->
                category.isNullOrBlank() || item.category.equals(category, ignoreCase = true)
            }
            StudentDataResult(
                data = PaginatedList(filtered, 1, filtered.size.coerceAtLeast(1), filtered.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadCertificates(
        page: Int,
        limit: Int,
    ): Result<StudentDataResult<PaginatedList<StudentCertificate>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(StudentCertificateItemDto.serializer())
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentCertificates(page = page, limit = limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1) {
                saveSnapshot(KEY_CERTIFICATES, userId, serializer, dto, nowMs)
            }
            StudentDataResult(
                data = PaginatedList(
                    items = dto.items.map(::mapCertificate),
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_CERTIFICATES, userId, serializer)
                ?: throw wrapError(throwable)
            val items = cached.first.items.map(::mapCertificate)
            StudentDataResult(
                data = PaginatedList(items, 1, items.size.coerceAtLeast(1), items.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadCertificateDetail(
        certificateId: String,
    ): Result<StudentDataResult<StudentCertificate>> = withContext(dispatchers.io) {
        runCatching {
            requireActiveStudentUserId()
            val dto = apiService.getStudentCertificateDetail(certificateId)
            StudentDataResult(
                data = mapCertificate(dto),
                isFromCache = false,
                lastSyncedEpochMs = System.currentTimeMillis(),
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val serializer = PaginatedResponseDto.serializer(StudentCertificateItemDto.serializer())
            val cached = loadSnapshot(KEY_CERTIFICATES, userId, serializer)
            val matched = cached?.first?.items?.firstOrNull { it.id == certificateId }
                ?: throw wrapError(throwable)
            StudentDataResult(
                data = mapCertificate(matched),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun fetchCertificateFile(certificateId: String): Result<StudentCertificateFile> =
        withContext(dispatchers.io) {
            runCatching {
                requireActiveStudentUserId()
                val dto = apiService.getStudentCertificateFile(certificateId)
                StudentCertificateFile(
                    certificateId = dto.certificateId,
                    certificateNumber = dto.certificateNumber,
                    fileName = dto.fileName,
                    mimeType = dto.mimeType,
                    downloadUrl = dto.downloadUrl,
                    expiresInSeconds = dto.expiresInSeconds,
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadFees(
        page: Int,
        limit: Int,
    ): Result<StudentDataResult<StudentFeesData>> = withContext(dispatchers.io) {
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentFees(page = page, limit = limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1) {
                saveSnapshot(KEY_FEES, userId, StudentFeesResponseDto.serializer(), dto, nowMs)
            }
            StudentDataResult(
                data = mapFees(dto),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_FEES, userId, StudentFeesResponseDto.serializer())
                ?: throw wrapError(throwable)
            StudentDataResult(
                data = mapFees(cached.first),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadFeeReceipts(
        page: Int,
        limit: Int,
    ): Result<PaginatedList<StudentFeeReceipt>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(StudentFeeReceiptDto.serializer())
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentFeeReceipts(page = page, limit = limit)
            if (page == 1) {
                saveSnapshot(KEY_FEE_RECEIPTS, userId, serializer, dto, System.currentTimeMillis())
            }
            PaginatedList(
                items = dto.items.map(::mapFeeReceipt),
                page = dto.page,
                limit = dto.limit,
                total = dto.total,
                hasMore = dto.hasMore,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_FEE_RECEIPTS, userId, serializer)
                ?: throw wrapError(throwable)
            val items = cached.first.items.map(::mapFeeReceipt)
            PaginatedList(items, 1, items.size.coerceAtLeast(1), items.size, false)
        }
    }

    override suspend fun loadFeeReceiptDetail(receiptId: String): Result<StudentFeeReceipt> =
        withContext(dispatchers.io) {
            runCatching {
                requireActiveStudentUserId()
                mapFeeReceipt(apiService.getStudentFeeReceiptDetail(receiptId))
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadAnnouncements(
        page: Int,
        limit: Int,
    ): Result<StudentDataResult<PaginatedList<StudentAnnouncement>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(StudentAnnouncementItemDto.serializer())
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentAnnouncements(page = page, limit = limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1) {
                saveSnapshot(KEY_ANNOUNCEMENTS, userId, serializer, dto, nowMs)
            }
            StudentDataResult(
                data = PaginatedList(
                    items = dto.items.map(::mapAnnouncement),
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_ANNOUNCEMENTS, userId, serializer)
                ?: throw wrapError(throwable)
            val items = cached.first.items.map(::mapAnnouncement)
            StudentDataResult(
                data = PaginatedList(items, 1, items.size.coerceAtLeast(1), items.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadAnnouncementDetail(
        announcementId: String,
    ): Result<StudentDataResult<StudentAnnouncement>> = withContext(dispatchers.io) {
        runCatching {
            requireActiveStudentUserId()
            val dto = apiService.getStudentAnnouncementDetail(announcementId)
            StudentDataResult(
                data = mapAnnouncement(dto),
                isFromCache = false,
                lastSyncedEpochMs = System.currentTimeMillis(),
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val serializer = PaginatedResponseDto.serializer(StudentAnnouncementItemDto.serializer())
            val cached = loadSnapshot(KEY_ANNOUNCEMENTS, userId, serializer)
            val matched = cached?.first?.items?.firstOrNull { it.id == announcementId }
                ?: throw wrapError(throwable)
            StudentDataResult(
                data = mapAnnouncement(matched),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadNotifications(
        unreadOnly: Boolean,
        page: Int,
        limit: Int,
    ): Result<StudentDataResult<StudentNotificationsData>> = withContext(dispatchers.io) {
        runCatching {
            val userId = requireActiveStudentUserId()
            val dto = apiService.getStudentNotifications(
                unreadOnly = unreadOnly,
                page = page,
                limit = limit,
            )
            val nowMs = System.currentTimeMillis()
            if (page == 1 && !unreadOnly) {
                saveSnapshot(KEY_NOTIFICATIONS, userId, StudentNotificationsResponseDto.serializer(), dto, nowMs)
            }
            StudentDataResult(
                data = mapNotifications(dto),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireActiveStudentUserId()
            val cached = loadSnapshot(KEY_NOTIFICATIONS, userId, StudentNotificationsResponseDto.serializer())
                ?: throw wrapError(throwable)
            val mapped = mapNotifications(cached.first)
            val filtered = if (unreadOnly) {
                mapped.notifications.items.filter { !it.isRead }
            } else {
                mapped.notifications.items
            }
            StudentDataResult(
                data = mapped.copy(
                    notifications = PaginatedList(
                        items = filtered,
                        page = 1,
                        limit = filtered.size.coerceAtLeast(1),
                        total = filtered.size,
                        hasMore = false,
                    ),
                ),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun markNotificationRead(notificationId: String): Result<StudentNotification> =
        withContext(dispatchers.io) {
            runCatching {
                requireActiveStudentUserId()
                mapNotification(apiService.markStudentNotificationRead(notificationId))
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun markAllNotificationsRead(): Result<Int> = withContext(dispatchers.io) {
        runCatching {
            requireActiveStudentUserId()
            apiService.markAllStudentNotificationsRead().updatedCount
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadTournaments(): Result<List<StudentTournamentParticipation>> =
        withContext(dispatchers.io) {
            runCatching {
                requireActiveStudentUserId()
                apiService.getStudentTournaments().map { dto: StudentTournamentParticipationDto ->
                    StudentTournamentParticipation(
                        participantId = dto.participantId,
                        tournamentId = dto.tournamentId,
                        tournamentTitle = dto.tournamentTitle,
                        venue = dto.venue,
                        tournamentDate = dto.tournamentDate,
                        tournamentStatus = dto.tournamentStatus,
                        categoryId = dto.categoryId,
                        categoryType = dto.categoryType,
                        kobudoEquipment = dto.kobudoEquipment,
                        divisionName = dto.divisionName,
                        seedNumber = dto.seedNumber,
                        participationStatus = dto.participationStatus,
                        scoresSubmittedCount = dto.scoresSubmittedCount,
                        result = dto.result?.let {
                            StudentTournamentResult(
                                judgeCount = it.judgeCount,
                                droppedLowestScore = it.droppedLowestScore,
                                droppedHighestScore = it.droppedHighestScore,
                                finalScore = it.finalScore,
                                placementRank = it.placementRank,
                            )
                        },
                    )
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadEvents(): Result<List<StudentEventRegistration>> =
        withContext(dispatchers.io) {
            runCatching {
                requireActiveStudentUserId()
                apiService.getStudentEvents().map { dto: StudentEventRegistrationDto ->
                    StudentEventRegistration(
                        registrationId = dto.registrationId,
                        eventId = dto.eventId,
                        title = dto.title,
                        eventType = dto.eventType,
                        location = dto.location,
                        startsAtIso = dto.startsAt,
                        endsAtIso = dto.endsAt,
                        status = dto.status,
                        registeredAtIso = dto.registeredAt,
                    )
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun clearStudentCache() = withContext(dispatchers.io) {
        studentCacheDao.clearAllStudentSnapshots()
    }

    private suspend fun <T> saveSnapshot(
        key: String,
        userId: String,
        serializer: KSerializer<T>,
        value: T,
        nowMs: Long,
    ) {
        val raw = json.encodeToString(serializer, value)
        studentCacheDao.upsertSnapshot(
            CachedStudentSnapshotEntity(
                cacheKey = "${userId}_$key",
                userId = userId,
                payloadJson = raw,
                cachedAtEpochMs = nowMs,
            ),
        )
    }

    private suspend fun <T> loadSnapshot(
        key: String,
        userId: String,
        serializer: KSerializer<T>,
    ): Pair<T, Long>? {
        val entity = studentCacheDao.getSnapshot("${userId}_$key", userId) ?: return null
        val decoded = runCatching { json.decodeFromString(serializer, entity.payloadJson) }.getOrNull()
            ?: return null
        return decoded to entity.cachedAtEpochMs
    }

    private fun wrapError(throwable: Throwable): ApiException =
        throwable as? ApiException ?: ApiException(errorParser.parse(throwable), throwable)

    private fun mapBeltRank(dto: StudentBeltRankDto) = StudentBeltRank(
        id = dto.id,
        name = dto.name,
        rankOrder = dto.rankOrder,
        colorHex = dto.colorHex,
        isDan = dto.isDan,
        karateStyleId = dto.karateStyleId,
        karateStyleName = dto.karateStyleName,
        karateStyleCode = dto.karateStyleCode,
    )

    private fun mapProfile(dto: StudentProfileDto) = StudentProfile(
        userId = dto.userId,
        membershipId = dto.membershipId,
        membershipNumber = dto.membershipNumber,
        membershipStatus = dto.membershipStatus,
        fullName = dto.fullName,
        email = dto.email,
        phone = dto.phone,
        dateOfBirth = dto.dateOfBirth,
        ageYears = dto.ageYears,
        dateOfJoining = dto.dateOfJoining,
        registrationDate = dto.registrationDate,
        gender = dto.gender,
        bloodGroup = dto.bloodGroup,
        photoUrl = dto.photoUrl,
        fatherName = dto.fatherName,
        motherName = dto.motherName,
        primaryWhatsapp = dto.primaryWhatsapp,
        alternatePhone = dto.alternatePhone,
        residentialAddress = dto.residentialAddress,
        branchCode = dto.branchCode,
        assignedMasterName = dto.assignedMasterName,
        assignedSeniorName = dto.assignedSeniorName,
        danKyuGrade = dto.danKyuGrade,
        previousGradingDate = dto.previousGradingDate,
        nextGradingEligibleDate = dto.nextGradingEligibleDate,
        trainingBatchName = dto.trainingBatchName,
        trainingBatchSchedule = dto.trainingBatchSchedule,
        guardianName = dto.guardianName,
        previousExperience = dto.previousExperience,
        organisationId = dto.organisationId,
        organisationName = dto.organisationName,
        dojoId = dto.dojoId,
        dojoName = dto.dojoName,
        dojoCode = dto.dojoCode,
        dojoLocation = dto.dojoLocation,
        joinedAtIso = dto.joinedAt,
        karateStyleName = dto.karateStyleName,
        currentBeltRank = dto.currentBeltRank?.let(::mapBeltRank),
    )

    private fun mapQrToken(dto: StudentQrTokenDto) = StudentQrToken(
        token = dto.token,
        membershipId = dto.membershipId,
        membershipNumber = dto.membershipNumber,
        membershipStatus = dto.membershipStatus,
        fullName = dto.fullName,
        organisationName = dto.organisationName,
        dojoName = dto.dojoName,
        karateStyleName = dto.karateStyleName,
        currentBeltName = dto.currentBeltName,
        currentBeltColorHex = dto.currentBeltColorHex,
        issuedAtEpochMs = dto.issuedAtEpochMs,
        expiresAtEpochMs = dto.expiresAtEpochMs,
        ttlSeconds = dto.ttlSeconds,
    )

    private fun mapDashboard(dto: StudentDashboardDto, includeQrToken: Boolean) = StudentDashboardData(
        profile = mapProfile(dto.profile),
        qrPreview = if (includeQrToken && dto.qrPreview.token.isNotBlank()) mapQrToken(dto.qrPreview) else null,
        attendancePercentage = dto.attendancePercentage,
        totalAttendanceSessions = dto.totalAttendanceSessions,
        achievementsCount = dto.achievementsCount,
        certificatesCount = dto.certificatesCount,
        pendingFeesCount = dto.pendingFeesCount,
        totalOutstandingInr = dto.totalOutstandingInr,
        unreadNotificationsCount = dto.unreadNotificationsCount,
        recentActivities = dto.recentActivities.map {
            StudentRecentActivity(
                id = it.id,
                activityType = it.activityType,
                title = it.title,
                subtitle = it.subtitle,
                occurredAtIso = it.occurredAt,
            )
        },
    )

    private fun mapAttendance(dto: StudentAttendanceResponseDto) = StudentAttendanceData(
        summary = StudentAttendanceSummary(
            totalSessions = dto.summary.totalSessions,
            presentCount = dto.summary.presentCount,
            absentCount = dto.summary.absentCount,
            lateCount = dto.summary.lateCount,
            excusedCount = dto.summary.excusedCount,
            attendancePercentage = dto.summary.attendancePercentage,
            latestAttendanceDate = dto.summary.latestAttendanceDate,
            monthlyBreakdown = dto.summary.monthlyBreakdown.map {
                StudentMonthlyAttendance(
                    month = it.month,
                    presentCount = it.presentCount,
                    lateCount = it.lateCount,
                    absentCount = it.absentCount,
                    excusedCount = it.excusedCount,
                    totalCount = it.totalCount,
                    attendancePercentage = it.attendancePercentage,
                )
            },
        ),
        records = PaginatedList(
            items = dto.items.map {
                StudentAttendanceRecord(
                    id = it.id,
                    sessionId = it.sessionId,
                    sessionDate = it.sessionDate,
                    sessionTitle = it.sessionTitle,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    dojoName = it.dojoName,
                    status = it.status,
                    notes = it.notes,
                    recordedAtIso = it.recordedAt,
                )
            },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        ),
    )

    private fun mapGradings(dto: StudentGradingResponseDto) = StudentGradingData(
        karateStyleName = dto.karateStyleName,
        currentBeltRank = dto.currentBeltRank?.let(::mapBeltRank),
        latestGradingDate = dto.latestGradingDate,
        beltCatalog = dto.beltCatalog.map(::mapBeltRank),
        history = dto.history.map {
            StudentGradingRecord(
                id = it.id,
                gradingDate = it.gradingDate,
                passed = it.passed,
                remarks = it.remarks,
                dojoName = it.dojoName,
                fromBeltName = it.fromBeltName,
                fromBeltColorHex = it.fromBeltColorHex,
                toBeltName = it.toBeltName,
                toBeltColorHex = it.toBeltColorHex,
                toBeltIsDan = it.toBeltIsDan,
                karateStyleName = it.karateStyleName,
            )
        },
    )

    private fun mapAchievement(dto: StudentAchievementItemDto) = StudentAchievement(
        id = dto.id,
        achievementId = dto.achievementId,
        title = dto.title,
        description = dto.description,
        category = dto.category,
        dojoName = dto.dojoName,
        awardedAtIso = dto.awardedAt,
        notes = dto.notes,
    )

    private fun mapCertificate(dto: StudentCertificateItemDto) = StudentCertificate(
        id = dto.id,
        certificateNumber = dto.certificateNumber,
        title = dto.title,
        issuedFor = dto.issuedFor,
        issuedDate = dto.issuedDate,
        dojoName = dto.dojoName,
        organisationName = dto.organisationName,
        hasDownloadableFile = dto.hasDownloadableFile,
    )

    private fun mapFees(dto: StudentFeesResponseDto) = StudentFeesData(
        summary = StudentFeeSummary(
            currencyCode = dto.summary.currencyCode,
            totalAssessedInr = dto.summary.totalAssessedInr,
            totalPaidInr = dto.summary.totalPaidInr,
            totalOutstandingInr = dto.summary.totalOutstandingInr,
            pendingCount = dto.summary.pendingCount,
            latestPaymentDateIso = dto.summary.latestPaymentDate,
        ),
        assessments = PaginatedList(
            items = dto.items.map {
                StudentFeeAssessment(
                    id = it.id,
                    feeTypeName = it.feeTypeName,
                    feeTypeCode = it.feeTypeCode,
                    billingCycle = it.billingCycle,
                    billingPeriod = it.billingPeriod,
                    billingPeriodStart = it.billingPeriodStart,
                    billingPeriodEnd = it.billingPeriodEnd,
                    currencyCode = it.currencyCode,
                    amountDueInr = it.amountDueInr,
                    amountReceivedInr = it.amountReceivedInr,
                    outstandingBalanceInr = it.outstandingBalanceInr,
                    status = it.status,
                    dueDate = it.dueDate,
                    isOverdue = it.isOverdue,
                    notes = it.notes,
                    updatedAtIso = it.updatedAt,
                )
            },
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        ),
    )

    private fun mapFeeReceipt(dto: StudentFeeReceiptDto) = StudentFeeReceipt(
        receiptId = dto.receiptId,
        receiptNumber = dto.receiptNumber,
        historyId = dto.historyId,
        assessmentId = dto.assessmentId,
        feeTypeName = dto.feeTypeName,
        billingPeriod = dto.billingPeriod,
        currencyCode = dto.currencyCode,
        amountPaidInr = dto.amountPaidInr,
        cumulativePaidInr = dto.cumulativePaidInr,
        balanceAfterInr = dto.balanceAfterInr,
        paymentMethod = dto.paymentMethod,
        paymentDate = dto.paymentDate,
        status = dto.status,
        issuedByName = dto.issuedByName,
        notes = dto.notes,
        issuedAtIso = dto.issuedAt,
    )

    private fun mapAnnouncement(dto: StudentAnnouncementItemDto) = StudentAnnouncement(
        id = dto.id,
        organisationId = dto.organisationId,
        dojoId = dto.dojoId,
        dojoName = dto.dojoName,
        scope = dto.scope,
        isPublic = dto.isPublic,
        title = dto.title,
        body = dto.body,
        publishedAtIso = dto.publishedAt,
        expiresAtIso = dto.expiresAt,
    )

    private fun mapNotification(dto: StudentNotificationItemDto) = StudentNotification(
        id = dto.id,
        organisationId = dto.organisationId,
        dojoId = dto.dojoId,
        dojoName = dto.dojoName,
        title = dto.title,
        body = dto.body,
        notificationType = dto.notificationType,
        referenceType = dto.referenceType,
        referenceId = dto.referenceId,
        isRead = dto.isRead,
        readAtIso = dto.readAt,
        createdAtIso = dto.createdAt,
    )

    private fun mapNotifications(dto: StudentNotificationsResponseDto) = StudentNotificationsData(
        unreadCount = dto.unreadCount,
        notifications = PaginatedList(
            items = dto.items.map(::mapNotification),
            page = dto.page,
            limit = dto.limit,
            total = dto.total,
            hasMore = dto.hasMore,
        ),
    )

    private companion object {
        const val KEY_DASHBOARD = "dashboard"
        const val KEY_PROFILE = "profile"
        const val KEY_ATTENDANCE = "attendance"
        const val KEY_GRADINGS = "gradings"
        const val KEY_ACHIEVEMENTS = "achievements"
        const val KEY_CERTIFICATES = "certificates"
        const val KEY_FEES = "fees"
        const val KEY_FEE_RECEIPTS = "fee_receipts"
        const val KEY_ANNOUNCEMENTS = "announcements"
        const val KEY_NOTIFICATIONS = "notifications"
    }
}
