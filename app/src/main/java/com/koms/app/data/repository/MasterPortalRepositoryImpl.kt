package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.AssignJudgeSlotRequestDto
import com.koms.app.core.network.AssignSeniorRequestDto
import com.koms.app.core.network.AwardAchievementRequestDto
import com.koms.app.core.network.BulkMarkAttendanceRequestDto
import com.koms.app.core.network.CreateAttendanceSessionRequestDto
import com.koms.app.core.network.CreateFeeAssessmentRequestDto
import com.koms.app.core.network.CreateFeeTypeRequestDto
import com.koms.app.core.network.CreateMasterAnnouncementRequestDto
import com.koms.app.core.network.CreateMasterEventRequestDto
import com.koms.app.core.network.CreateMasterTournamentRequestDto
import com.koms.app.core.network.CreateTournamentCategoryRequestDto
import com.koms.app.core.network.IssueCertificateRequestDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.MarkAttendanceEntryRequestDto
import com.koms.app.core.network.MasterApplicationItemDto
import com.koms.app.core.network.MasterAttendanceSessionDto
import com.koms.app.core.network.MasterDashboardDto
import com.koms.app.core.network.MasterGradingOverviewDto
import com.koms.app.core.network.MasterStudentSummaryDto
import com.koms.app.core.network.PaginatedResponseDto
import com.koms.app.core.network.QrCheckInRequestDto
import com.koms.app.core.network.RecordGradingRequestDto
import com.koms.app.core.network.RecordManualPaymentRequestDto
import com.koms.app.core.network.RegisterTournamentParticipantRequestDto
import com.koms.app.core.network.RejectApplicationRequestDto
import com.koms.app.core.network.RequestCorrectionRequestDto
import com.koms.app.core.network.ReviewApplicationRequestDto
import com.koms.app.core.network.SubmitJudgeScoreRequestDto
import com.koms.app.core.network.UpdateDojoSettingsRequestDto
import com.koms.app.core.network.UpdateMasterEventRequestDto
import com.koms.app.core.network.UpdateMasterStudentRequestDto
import com.koms.app.core.network.UpdateSeniorPermissionsRequestDto
import com.koms.app.data.local.CachedMasterSnapshotEntity
import com.koms.app.data.local.MasterCacheDao
import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.AttendanceRosterEntry
import com.koms.app.domain.model.BeltDistributionItem
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.MasterAchievement
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterApplicationMembershipRef
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterAuditLogItem
import com.koms.app.domain.model.MasterBeltCatalogItem
import com.koms.app.domain.model.MasterCertificate
import com.koms.app.domain.model.MasterDashboardData
import com.koms.app.domain.model.MasterDashboardStats
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterDojoSummary
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.domain.model.MasterFeeSummary
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterFeesOverview
import com.koms.app.domain.model.MasterGradingOverview
import com.koms.app.domain.model.MasterGradingRecord
import com.koms.app.domain.model.MasterRecentActivity
import com.koms.app.domain.model.MasterReportsData
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.MasterStudentAchievementEntry
import com.koms.app.domain.model.MasterStudentCertificateEntry
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentFeeEntry
import com.koms.app.domain.model.MasterStudentGradingEntry
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PermissionCatalogItem
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.model.TournamentCalculatedResult
import com.koms.app.domain.model.TournamentCategoryDetail
import com.koms.app.domain.model.TournamentJudgeSlot
import com.koms.app.domain.model.TournamentParticipantDetail
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.MasterPortalRepository
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MasterPortalRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val masterCacheDao: MasterCacheDao,
    private val authRepository: AuthRepository,
    private val errorParser: ApiErrorParser,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : MasterPortalRepository {

    private fun requireAuthorisedMasterUserId(dojoId: String): String {
        val state = authRepository.sessionState.value
        if (state !is SessionState.Authenticated || state.session.portalRole != PortalRole.MASTER) {
            throw ApiException(ApiError(403, "Master portal authentication required"))
        }
        val session = state.session
        val hasAssignment = session.assignments.any {
            it.portalRole == PortalRole.MASTER && it.dojoId == dojoId
        } || session.dojoId == dojoId
        if (!hasAssignment) {
            throw ApiException(ApiError(403, "You are not authorised to access this dojo"))
        }
        return session.userId
    }

    override suspend fun loadDashboard(dojoId: String): Result<MasterDataResult<MasterDashboardData>> =
        withContext(dispatchers.io) {
            runCatching {
                val userId = requireAuthorisedMasterUserId(dojoId)
                masterCacheDao.clearOtherUsers(userId)
                val dto = apiService.getMasterDashboard(dojoId)
                val nowMs = System.currentTimeMillis()
                saveSnapshot("dashboard", userId, dojoId, MasterDashboardDto.serializer(), dto, nowMs)
                MasterDataResult(mapDashboard(dto), isFromCache = false, lastSyncedEpochMs = nowMs)
            }.recoverCatching { throwable ->
                val userId = requireAuthorisedMasterUserId(dojoId)
                val cached = loadSnapshot("dashboard", userId, dojoId, MasterDashboardDto.serializer())
                    ?: throw wrapError(throwable)
                MasterDataResult(mapDashboard(cached.first), isFromCache = true, lastSyncedEpochMs = cached.second)
            }
        }

    override suspend fun loadApplications(
        dojoId: String,
        status: String?,
        from: String?,
        to: String?,
        page: Int,
        limit: Int,
    ): Result<MasterDataResult<PaginatedList<MasterApplication>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(MasterApplicationItemDto.serializer())
        runCatching {
            val userId = requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterApplications(dojoId, status, from, to, page, limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1 && status == null && from == null && to == null) {
                saveSnapshot("applications", userId, dojoId, serializer, dto, nowMs)
            }
            MasterDataResult(
                PaginatedList(dto.items.map(::mapApplication), dto.page, dto.limit, dto.total, dto.hasMore),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireAuthorisedMasterUserId(dojoId)
            val cached = loadSnapshot("applications", userId, dojoId, serializer)
                ?: throw wrapError(throwable)
            val items = cached.first.items.map(::mapApplication).filter { app ->
                status == null || app.status == status
            }
            MasterDataResult(
                PaginatedList(items, 1, items.size.coerceAtLeast(1), items.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadApplicationDetail(dojoId: String, applicationId: String): Result<MasterApplication> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                mapApplication(apiService.getMasterApplicationDetail(dojoId, applicationId))
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun approveApplication(
        dojoId: String,
        applicationId: String,
        reviewNotes: String?,
    ): Result<ApplicationDecisionResult> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.approveMasterApplication(
                dojoId,
                applicationId,
                ReviewApplicationRequestDto(reviewNotes = reviewNotes?.takeIf { it.isNotBlank() }),
            )
            ApplicationDecisionResult(dto.applicationId, dto.status, dto.membershipId, dto.membershipNumber, dto.message)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun rejectApplication(
        dojoId: String,
        applicationId: String,
        reason: String,
    ): Result<ApplicationDecisionResult> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.rejectMasterApplication(
                dojoId,
                applicationId,
                RejectApplicationRequestDto(reason = reason),
            )
            ApplicationDecisionResult(dto.applicationId, dto.status, message = dto.message)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun requestCorrection(
        dojoId: String,
        applicationId: String,
        notes: String,
    ): Result<ApplicationDecisionResult> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.requestCorrectionMasterApplication(
                dojoId,
                applicationId,
                RequestCorrectionRequestDto(notes = notes),
            )
            ApplicationDecisionResult(dto.applicationId, dto.status, message = dto.message)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadStudents(
        dojoId: String,
        query: String?,
        status: String?,
        beltRankId: String?,
        page: Int,
        limit: Int,
    ): Result<MasterDataResult<PaginatedList<MasterStudentSummary>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(MasterStudentSummaryDto.serializer())
        runCatching {
            val userId = requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterStudents(dojoId, query, status, beltRankId, page, limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1 && query.isNullOrBlank() && status == null && beltRankId == null) {
                saveSnapshot("students", userId, dojoId, serializer, dto, nowMs)
            }
            MasterDataResult(
                PaginatedList(dto.items.map(::mapStudentSummary), dto.page, dto.limit, dto.total, dto.hasMore),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireAuthorisedMasterUserId(dojoId)
            val cached = loadSnapshot("students", userId, dojoId, serializer)
                ?: throw wrapError(throwable)
            val filtered = cached.first.items.map(::mapStudentSummary).filter { s ->
                val matchesQ = query.isNullOrBlank() ||
                    s.fullName.contains(query, ignoreCase = true) ||
                    s.membershipNumber.contains(query, ignoreCase = true)
                val matchesStatus = status == null || s.status == status
                matchesQ && matchesStatus
            }
            MasterDataResult(
                PaginatedList(filtered, 1, filtered.size.coerceAtLeast(1), filtered.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun loadStudentDetail(dojoId: String, membershipId: String): Result<MasterStudentDetail> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                mapStudentDetail(apiService.getMasterStudentDetail(dojoId, membershipId))
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun updateStudentMembership(
        dojoId: String,
        membershipId: String,
        membershipStatus: String?,
        reason: String?,
        phone: String?,
        email: String?,
    ): Result<MasterStudentDetail> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            mapStudentDetail(
                apiService.updateMasterStudent(
                    dojoId,
                    membershipId,
                    UpdateMasterStudentRequestDto(
                        membershipStatus = membershipStatus,
                        phone = phone?.trim()?.ifBlank { null },
                        email = email?.trim()?.lowercase()?.ifBlank { null },
                        reason = reason,
                    ),
                ),
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadSeniors(dojoId: String): Result<List<MasterSenior>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.getMasterSeniors(dojoId).map {
                MasterSenior(it.assignmentId, it.userId, it.fullName, it.email, it.phone, it.assignedAt, it.grantedPermissions)
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun assignSenior(dojoId: String, email: String): Result<MasterSenior> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.assignMasterSenior(dojoId, AssignSeniorRequestDto(email = email))
                MasterSenior(dto.assignmentId, dto.userId, dto.fullName, dto.email, null, "", dto.grantedPermissions)
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun revokeSenior(dojoId: String, seniorUserId: String): Result<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.revokeMasterSenior(dojoId, seniorUserId)
                Unit
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadPermissionCatalog(dojoId: String): Result<List<PermissionCatalogItem>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterPermissionCatalog(dojoId).map {
                    PermissionCatalogItem(it.id, it.code, it.name, it.description, it.scopeLevel)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun updateSeniorPermissions(
        dojoId: String,
        seniorUserId: String,
        permissionCodes: List<String>,
    ): Result<List<String>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.updateMasterSeniorPermissions(
                dojoId,
                seniorUserId,
                UpdateSeniorPermissionsRequestDto(permissionCodes),
            ).grantedPermissions
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceSessions(
        dojoId: String,
        page: Int,
        limit: Int,
    ): Result<MasterDataResult<PaginatedList<MasterAttendanceSession>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(MasterAttendanceSessionDto.serializer())
        runCatching {
            val userId = requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterAttendanceSessions(dojoId, page, limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1) {
                saveSnapshot("attendance_sessions", userId, dojoId, serializer, dto, nowMs)
            }
            MasterDataResult(
                PaginatedList(dto.items.map(::mapSession), dto.page, dto.limit, dto.total, dto.hasMore),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireAuthorisedMasterUserId(dojoId)
            val cached = loadSnapshot("attendance_sessions", userId, dojoId, serializer)
                ?: throw wrapError(throwable)
            val items = cached.first.items.map(::mapSession)
            MasterDataResult(
                PaginatedList(items, 1, items.size.coerceAtLeast(1), items.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun createAttendanceSession(
        dojoId: String,
        sessionTitle: String,
        sessionDate: String,
        startTime: String?,
        endTime: String?,
    ): Result<MasterAttendanceSession> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            mapSession(
                apiService.createMasterAttendanceSession(
                    dojoId,
                    CreateAttendanceSessionRequestDto(sessionTitle, sessionDate, startTime, endTime),
                ),
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceSessionDetail(
        dojoId: String,
        sessionId: String,
    ): Result<MasterAttendanceSessionDetail> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterAttendanceSessionDetail(dojoId, sessionId)
            MasterAttendanceSessionDetail(
                id = dto.id,
                sessionDate = dto.sessionDate,
                sessionTitle = dto.sessionTitle,
                startTime = dto.startTime,
                endTime = dto.endTime,
                roster = dto.roster.map {
                    AttendanceRosterEntry(it.membershipId, it.membershipNumber, it.studentName, it.status, it.notes, it.recordedAt)
                },
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun markAttendance(
        dojoId: String,
        sessionId: String,
        entries: List<Triple<String, String, String?>>,
    ): Result<MasterAttendanceSessionDetail> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.markMasterAttendance(
                dojoId,
                sessionId,
                BulkMarkAttendanceRequestDto(
                    entries.map { MarkAttendanceEntryRequestDto(it.first, it.second, it.third) },
                ),
            )
            MasterAttendanceSessionDetail(
                id = dto.id,
                sessionDate = dto.sessionDate,
                sessionTitle = dto.sessionTitle,
                startTime = dto.startTime,
                endTime = dto.endTime,
                roster = dto.roster.map {
                    AttendanceRosterEntry(it.membershipId, it.membershipNumber, it.studentName, it.status, it.notes, it.recordedAt)
                },
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun qrCheckIn(
        dojoId: String,
        sessionId: String,
        token: String,
    ): Result<QrCheckInOutcome> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.qrCheckInMasterAttendance(dojoId, sessionId, QrCheckInRequestDto(token))
            QrCheckInOutcome(dto.recordId, dto.membershipId, dto.membershipNumber, dto.studentName, dto.status, dto.recordedAt)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadGradings(dojoId: String): Result<MasterDataResult<MasterGradingOverview>> =
        withContext(dispatchers.io) {
            runCatching {
                val userId = requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.getMasterGradings(dojoId)
                val nowMs = System.currentTimeMillis()
                saveSnapshot("gradings", userId, dojoId, MasterGradingOverviewDto.serializer(), dto, nowMs)
                MasterDataResult(mapGradings(dto), isFromCache = false, lastSyncedEpochMs = nowMs)
            }.recoverCatching { throwable ->
                val userId = requireAuthorisedMasterUserId(dojoId)
                val cached = loadSnapshot("gradings", userId, dojoId, MasterGradingOverviewDto.serializer())
                    ?: throw wrapError(throwable)
                MasterDataResult(mapGradings(cached.first), isFromCache = true, lastSyncedEpochMs = cached.second)
            }
        }

    override suspend fun recordGrading(
        dojoId: String,
        membershipId: String,
        toBeltRankId: String,
        gradingDate: String,
        passed: Boolean,
        remarks: String?,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.recordMasterGrading(
                dojoId,
                RecordGradingRequestDto(membershipId, toBeltRankId, gradingDate, passed, remarks),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAchievements(dojoId: String): Result<List<MasterAchievement>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterAchievements(dojoId).map {
                    MasterAchievement(it.id, it.membershipId, it.studentName, it.membershipNumber, it.title, it.category, it.description, it.awardedAt, it.notes)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun awardAchievement(
        dojoId: String,
        membershipId: String,
        title: String,
        category: String?,
        description: String?,
        notes: String?,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.awardMasterAchievement(dojoId, AwardAchievementRequestDto(membershipId, title, category, description, notes))
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadCertificates(dojoId: String): Result<List<MasterCertificate>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterCertificates(dojoId).map {
                    MasterCertificate(it.id, it.membershipId, it.studentName, it.membershipNumber, it.certificateNumber, it.title, it.issuedFor, it.issuedDate)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun issueCertificate(
        dojoId: String,
        membershipId: String,
        title: String,
        issuedFor: String?,
        issuedDate: String,
    ): Result<String> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.issueMasterCertificate(
                dojoId,
                IssueCertificateRequestDto(membershipId, title, issuedFor, issuedDate),
            ).certificateNumber
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadFeeTypes(dojoId: String): Result<List<MasterFeeType>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterFeeTypes(dojoId).map {
                    MasterFeeType(it.id, it.name, it.code, it.defaultAmountInr, it.billingCycle)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createFeeType(
        dojoId: String,
        name: String,
        code: String,
        defaultAmountInr: String,
        billingCycle: String,
    ): Result<MasterFeeType> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.createMasterFeeType(
                dojoId,
                CreateFeeTypeRequestDto(name, code, defaultAmountInr, billingCycle),
            )
            MasterFeeType(dto.id, dto.name, dto.code, dto.defaultAmountInr, dto.billingCycle)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadFeeAssessments(dojoId: String, page: Int, limit: Int): Result<MasterFeesOverview> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.getMasterFeeAssessments(dojoId, page, limit)
                MasterFeesOverview(
                    summary = MasterFeeSummary(
                        dto.summary.currencyCode,
                        dto.summary.totalAssessedInr,
                        dto.summary.totalCollectedInr,
                        dto.summary.totalOutstandingInr,
                        dto.summary.pendingCount,
                    ),
                    assessments = PaginatedList(
                        dto.items.map {
                            MasterFeeAssessment(
                                it.id,
                                it.membershipId,
                                it.studentName,
                                it.membershipNumber,
                                it.feeTypeName,
                                it.billingPeriod,
                                it.amountDueInr,
                                it.amountReceivedInr,
                                it.outstandingBalanceInr,
                                it.status,
                                it.dueDate,
                                it.notes,
                            )
                        },
                        dto.page,
                        dto.limit,
                        dto.total,
                        dto.hasMore,
                    ),
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createFeeAssessment(
        dojoId: String,
        membershipId: String,
        feeTypeId: String,
        billingPeriod: String,
        billingPeriodStart: String,
        billingPeriodEnd: String,
        dueDate: String,
        amountDueInr: String,
        notes: String?,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterFeeAssessment(
                dojoId,
                CreateFeeAssessmentRequestDto(membershipId, feeTypeId, billingPeriod, billingPeriodStart, billingPeriodEnd, dueDate, amountDueInr, notes),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun recordManualFeePayment(
        dojoId: String,
        assessmentId: String,
        amountReceivedInr: String,
        notes: String?,
        waiveRemaining: Boolean,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.recordMasterFeePayment(
                dojoId,
                assessmentId,
                RecordManualPaymentRequestDto(amountReceivedInr, notes, waiveRemaining),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadFeeHistory(dojoId: String, assessmentId: String): Result<List<FeeHistoryEntry>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterFeeHistory(dojoId, assessmentId).map {
                    FeeHistoryEntry(it.id, it.previousStatus, it.newStatus, it.newAmountReceivedInr, it.deltaReceivedInr, it.reason, it.recordedAt)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadEvents(dojoId: String): Result<List<MasterEvent>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.getMasterEvents(dojoId).map {
                MasterEvent(it.id, it.title, it.description, it.eventType, it.location, it.startsAt, it.endsAt, it.isPublic, it.maxParticipants, it.registrationCount)
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun createEvent(
        dojoId: String,
        title: String,
        description: String?,
        eventType: String,
        location: String?,
        startsAt: String,
        endsAt: String,
        isPublic: Boolean,
        maxParticipants: Int?,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterEvent(
                dojoId,
                CreateMasterEventRequestDto(title, description, eventType, location, startsAt, endsAt, isPublic, maxParticipants),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun toggleEventVisibility(dojoId: String, eventId: String, isPublic: Boolean): Result<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.updateMasterEvent(dojoId, eventId, UpdateMasterEventRequestDto(isPublic = isPublic))
                Unit
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadEventRegistrations(
        dojoId: String,
        eventId: String,
    ): Result<List<MasterEventRegistration>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.getMasterEventRegistrations(dojoId, eventId).map {
                MasterEventRegistration(it.registrationId, it.membershipId, it.membershipNumber, it.studentName, it.status, it.registeredAt)
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadTournaments(dojoId: String): Result<List<MasterTournamentSummary>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterTournaments(dojoId).map {
                    MasterTournamentSummary(it.id, it.title, it.description, it.venue, it.tournamentDate, it.isPublic, it.status, it.categoryCount, it.participantCount)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createTournament(
        dojoId: String,
        title: String,
        description: String?,
        venue: String?,
        tournamentDate: String,
        isPublic: Boolean,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterTournament(
                dojoId,
                CreateMasterTournamentRequestDto(title, description, venue, tournamentDate, isPublic),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadTournamentDetail(dojoId: String, tournamentId: String): Result<MasterTournamentDetail> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.getMasterTournamentDetail(dojoId, tournamentId)
                MasterTournamentDetail(
                    id = dto.id,
                    title = dto.title,
                    description = dto.description,
                    venue = dto.venue,
                    tournamentDate = dto.tournamentDate,
                    isPublic = dto.isPublic,
                    status = dto.status,
                    categories = dto.categories.map { cat ->
                        TournamentCategoryDetail(
                            id = cat.id,
                            categoryType = cat.categoryType,
                            kobudoEquipment = cat.kobudoEquipment,
                            divisionName = cat.divisionName,
                            ageGroup = cat.ageGroup,
                            beltGroup = cat.beltGroup,
                            judges = cat.judges.map {
                                TournamentJudgeSlot(it.assignmentId, it.judgeUserId, it.judgeName, it.judgeSlot, it.isCurrentUser)
                            },
                            participants = cat.participants.map { p ->
                                TournamentParticipantDetail(
                                    participantId = p.participantId,
                                    membershipId = p.membershipId,
                                    studentName = p.studentName,
                                    membershipNumber = p.membershipNumber,
                                    scoresCount = p.scoresCount,
                                    scores = p.scores.map { it.judgeAssignmentId to it.rawScore },
                                    result = p.result?.let {
                                        TournamentCalculatedResult(it.judgeCount, it.droppedLowestScore, it.droppedHighestScore, it.finalScore)
                                    },
                                )
                            },
                        )
                    },
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun addTournamentCategory(
        dojoId: String,
        tournamentId: String,
        categoryType: String,
        kobudoEquipment: String?,
        divisionName: String,
        ageGroup: String?,
        beltGroup: String?,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.addMasterTournamentCategory(
                dojoId,
                tournamentId,
                CreateTournamentCategoryRequestDto(categoryType, kobudoEquipment, divisionName, ageGroup, beltGroup),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun registerTournamentParticipant(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        membershipId: String,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.registerMasterTournamentParticipant(
                dojoId,
                tournamentId,
                RegisterTournamentParticipantRequestDto(categoryId, membershipId),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun assignJudgeSlot(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        judgeUserId: String,
        judgeSlot: Int,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.assignMasterJudgeSlot(
                dojoId,
                tournamentId,
                AssignJudgeSlotRequestDto(categoryId, judgeUserId, judgeSlot),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun submitJudgeScore(
        dojoId: String,
        tournamentId: String,
        categoryId: String,
        participantId: String,
        rawScore: Double,
    ): Result<TournamentCalculatedResult?> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val res = apiService.submitMasterJudgeScore(
                dojoId,
                tournamentId,
                SubmitJudgeScoreRequestDto(categoryId, participantId, rawScore),
            )
            res.calculatedResult?.let {
                TournamentCalculatedResult(it.judgeCount, it.droppedLowestScore, it.droppedHighestScore, it.finalScore)
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadReports(dojoId: String, from: String?, to: String?): Result<MasterReportsData> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.getMasterReports(dojoId, from, to)
                MasterReportsData(
                    totalRegisteredStudents = dto.studentReport.totalRegistered,
                    activeStudents = dto.studentReport.active,
                    suspendedStudents = dto.studentReport.suspended,
                    inactiveStudents = dto.studentReport.inactive,
                    totalAttendanceRecords = dto.attendanceReport.totalRecords,
                    presentOrLateRecords = dto.attendanceReport.presentOrLate,
                    attendancePercentage = dto.attendanceReport.attendancePercentage,
                    totalGradings = dto.gradingReport.totalGradings,
                    passedGradings = dto.gradingReport.passed,
                    failedOrPendingGradings = dto.gradingReport.failedOrPending,
                    totalAssessedInr = dto.feeReport.totalAssessedInr,
                    totalCollectedInr = dto.feeReport.totalCollectedInr,
                    totalOutstandingInr = dto.feeReport.totalOutstandingInr,
                    totalDojoEvents = dto.eventTournamentReport.totalDojoEvents,
                    totalHostedTournaments = dto.eventTournamentReport.totalHostedTournaments,
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadAnnouncements(dojoId: String): Result<List<MasterAnnouncement>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterAnnouncements(dojoId).map {
                    MasterAnnouncement(it.id, it.title, it.body, it.isPublic, it.publishedAt, it.expiresAt, it.targetRole)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createAnnouncement(
        dojoId: String,
        title: String,
        body: String,
        isPublic: Boolean,
        targetRole: String?,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterAnnouncement(
                dojoId,
                CreateMasterAnnouncementRequestDto(title = title, body = body, isPublic = isPublic, targetRole = targetRole),
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadDojoSettings(dojoId: String): Result<MasterDojoSettings> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.getMasterDojoSettings(dojoId)
                MasterDojoSettings(
                    dto.dojoId,
                    dto.name,
                    dto.code,
                    dto.address,
                    dto.city,
                    dto.state,
                    dto.country,
                    dto.timezone,
                    dto.currencyCode,
                    dto.attendanceGraceMinutes,
                    dto.allowPublicRegistration,
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun updateDojoSettings(
        dojoId: String,
        address: String?,
        city: String?,
        state: String?,
        timezone: String?,
        attendanceGraceMinutes: Int?,
        allowPublicRegistration: Boolean?,
    ): Result<MasterDojoSettings> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.updateMasterDojoSettings(
                dojoId,
                UpdateDojoSettingsRequestDto(address, city, state, timezone, attendanceGraceMinutes, allowPublicRegistration),
            )
            MasterDojoSettings(
                dto.dojoId,
                dto.name,
                dto.code,
                dto.address,
                dto.city,
                dto.state,
                dto.country,
                dto.timezone,
                dto.currencyCode,
                dto.attendanceGraceMinutes,
                dto.allowPublicRegistration,
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAuditLogs(
        dojoId: String,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<MasterAuditLogItem>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterAuditLogs(dojoId, page, limit)
            PaginatedList(
                items = dto.items.map {
                    MasterAuditLogItem(
                        id = it.id,
                        actorUserId = it.actorUserId,
                        actorRole = it.actorRole,
                        action = it.action,
                        entityType = it.entityType,
                        entityId = it.entityId,
                        metadataText = it.metadata?.toString(),
                        createdAtIso = it.createdAt,
                    )
                },
                page = dto.page,
                limit = dto.limit,
                total = dto.total,
                hasMore = dto.hasMore,
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun clearMasterCache() = withContext(dispatchers.io) {
        masterCacheDao.clearAllMasterSnapshots()
    }

    private suspend fun <T> saveSnapshot(
        key: String,
        userId: String,
        dojoId: String,
        serializer: KSerializer<T>,
        value: T,
        nowMs: Long,
    ) {
        val raw = json.encodeToString(serializer, value)
        masterCacheDao.upsertSnapshot(
            CachedMasterSnapshotEntity(
                cacheKey = "${userId}_${dojoId}_$key",
                userId = userId,
                dojoId = dojoId,
                payloadJson = raw,
                cachedAtEpochMs = nowMs,
            ),
        )
    }

    private suspend fun <T> loadSnapshot(
        key: String,
        userId: String,
        dojoId: String,
        serializer: KSerializer<T>,
    ): Pair<T, Long>? {
        val entity = masterCacheDao.getSnapshot("${userId}_${dojoId}_$key", userId, dojoId) ?: return null
        val decoded = runCatching { json.decodeFromString(serializer, entity.payloadJson) }.getOrNull() ?: return null
        return decoded to entity.cachedAtEpochMs
    }

    private fun wrapError(throwable: Throwable): ApiException =
        throwable as? ApiException ?: ApiException(errorParser.parse(throwable), throwable)

    private fun mapDashboard(dto: MasterDashboardDto) = MasterDashboardData(
        dojo = MasterDojoSummary(
            dto.dojo.id,
            dto.dojo.organisationId,
            dto.dojo.organisationName,
            dto.dojo.name,
            dto.dojo.code,
            dto.dojo.city,
            dto.dojo.state,
            dto.dojo.country,
        ),
        statistics = MasterDashboardStats(
            dto.statistics.totalStudents,
            dto.statistics.activeStudents,
            dto.statistics.pendingApplications,
            dto.statistics.rejectedApplications,
            dto.statistics.totalSeniors,
            dto.statistics.todayAttendanceSessions,
            dto.statistics.attendancePercentage,
            dto.statistics.totalGradingRecords,
            dto.statistics.upcomingEvents,
            dto.statistics.pendingFeeAssessments,
            dto.statistics.outstandingFeeBalanceInr,
            dto.statistics.upcomingTournaments,
        ),
        recentActivities = dto.recentActivities.map {
            MasterRecentActivity(it.id, it.action, it.entityType, it.entityId, it.createdAt)
        },
    )

    private fun mapApplication(dto: MasterApplicationItemDto) = MasterApplication(
        id = dto.id,
        referenceCode = dto.referenceCode,
        dojoId = dto.dojoId,
        applicantUserId = dto.applicantUserId,
        applicantName = dto.applicantName,
        applicantEmail = dto.applicantEmail,
        applicantPhone = dto.applicantPhone,
        dateOfBirth = dto.dateOfBirth,
        guardianName = dto.guardianName,
        previousExperience = dto.previousExperience,
        status = dto.status,
        reviewNotes = dto.reviewNotes,
        reviewedAtIso = dto.reviewedAt,
        submittedAtIso = dto.submittedAt,
        membership = dto.membership?.let {
            MasterApplicationMembershipRef(it.id, it.membershipNumber, it.status)
        },
    )

    private fun mapStudentSummary(dto: MasterStudentSummaryDto) = MasterStudentSummary(
        dto.membershipId,
        dto.userId,
        dto.membershipNumber,
        dto.status,
        dto.fullName,
        dto.email,
        dto.phone,
        dto.karateStyleName,
        dto.currentBeltName,
        dto.currentBeltColorHex,
        dto.joinedAt,
    )

    private fun mapStudentDetail(dto: com.koms.app.core.network.MasterStudentDetailDto) = MasterStudentDetail(
        membershipId = dto.membershipId,
        userId = dto.userId,
        membershipNumber = dto.membershipNumber,
        status = dto.status,
        fullName = dto.fullName,
        email = dto.email,
        phone = dto.phone,
        dateOfBirth = dto.dateOfBirth,
        guardianName = dto.guardianName,
        previousExperience = dto.previousExperience,
        karateStyleName = dto.karateStyleName,
        currentBeltName = dto.currentBeltName,
        joinedAtIso = dto.joinedAt,
        totalAttendanceSessions = dto.attendanceSummary.totalSessions,
        presentAttendanceCount = dto.attendanceSummary.presentCount,
        attendancePercentage = dto.attendanceSummary.attendancePercentage,
        gradings = dto.gradings.map {
            MasterStudentGradingEntry(it.id, it.gradingDate, it.fromBeltName, it.toBeltName, it.passed, it.remarks)
        },
        achievements = dto.achievements.map {
            MasterStudentAchievementEntry(it.id, it.title, it.category, it.awardedAt)
        },
        certificates = dto.certificates.map {
            MasterStudentCertificateEntry(it.id, it.certificateNumber, it.title, it.issuedDate)
        },
        fees = dto.fees.map {
            MasterStudentFeeEntry(it.id, it.feeTypeName, it.billingPeriod, it.amountDueInr, it.amountReceivedInr, it.outstandingBalanceInr, it.status, it.dueDate)
        },
    )

    private fun mapSession(dto: MasterAttendanceSessionDto) = MasterAttendanceSession(
        dto.id,
        dto.sessionDate,
        dto.sessionTitle,
        dto.startTime,
        dto.endTime,
        dto.totalMarked,
        dto.presentCount,
    )

    private fun mapGradings(dto: MasterGradingOverviewDto) = MasterGradingOverview(
        beltDistribution = dto.beltDistribution.map { BeltDistributionItem(it.beltName, it.studentCount) },
        beltCatalog = dto.beltCatalog.map {
            MasterBeltCatalogItem(it.id, it.name, it.rankOrder, it.colorHex, it.isDan, it.karateStyleId, it.karateStyleName)
        },
        history = dto.history.map {
            MasterGradingRecord(it.id, it.membershipId, it.studentName, it.membershipNumber, it.fromBeltName, it.toBeltName, it.karateStyleName, it.gradingDate, it.passed, it.remarks)
        },
    )
}
