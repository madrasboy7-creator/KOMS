package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.AddStudentDocumentRequestDto
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.AssignJudgeSlotRequestDto
import com.koms.app.core.network.AssignSeniorRequestDto
import com.koms.app.core.network.AttendanceSessionDetailDto
import com.koms.app.core.network.AwardAchievementRequestDto
import com.koms.app.core.network.BulkMarkAttendanceRequestDto
import com.koms.app.core.network.CreateAttendanceSessionRequestDto
import com.koms.app.core.network.CreateFeeAssessmentRequestDto
import com.koms.app.core.network.CreateFeeTypeRequestDto
import com.koms.app.core.network.CreateMasterAnnouncementRequestDto
import com.koms.app.core.network.CreateMasterEventRequestDto
import com.koms.app.core.network.CreateMasterStudentRequestDto
import com.koms.app.core.network.CreateMasterTournamentRequestDto
import com.koms.app.core.network.CreateTournamentCategoryRequestDto
import com.koms.app.core.network.CreateTrainingBatchRequestDto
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
import com.koms.app.core.network.UpdateFeeTypeRequestDto
import com.koms.app.core.network.UpdateMasterEventRequestDto
import com.koms.app.core.network.UpdateMasterStudentRequestDto
import com.koms.app.core.network.UpdateSeniorPermissionsRequestDto
import com.koms.app.core.network.UpdateStudentStatusRequestDto
import com.koms.app.core.network.UpdateTrainingBatchRequestDto
import com.koms.app.data.local.CachedMasterSnapshotEntity
import com.koms.app.data.local.MasterCacheDao
import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.AttendanceRosterEntry
import com.koms.app.domain.model.AttendanceSessionHistoryEntry
import com.koms.app.domain.model.BeltDistributionItem
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterAchievement
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterApplicationMembershipRef
import com.koms.app.domain.model.MasterAttendanceReportData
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
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.domain.model.StudentFormDojoRef
import com.koms.app.domain.model.StudentFormStaffRef
import com.koms.app.domain.model.StudentFormStyleRef
import com.koms.app.domain.model.TournamentCalculatedResult
import com.koms.app.domain.model.TournamentCategoryDetail
import com.koms.app.domain.model.TournamentJudgeSlot
import com.koms.app.domain.model.TournamentParticipantDetail
import com.koms.app.domain.model.TrainingBatch
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.MasterPortalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MasterPortalRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val masterCacheDao: MasterCacheDao,
    private val offlineAttendanceQueue: OfflineAttendanceQueueCoordinator,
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

    override suspend fun loadTrainingBatches(dojoId: String): Result<List<TrainingBatch>> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterBatches(dojoId).map { it.toDomain() }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createTrainingBatch(
        dojoId: String,
        name: String,
        code: String,
        scheduleSummary: String?,
        startTime: String?,
        endTime: String?,
        instructorName: String?,
        maxCapacity: Int?,
    ): Result<TrainingBatch> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterBatch(
                dojoId,
                CreateTrainingBatchRequestDto(name, code, scheduleSummary, startTime, endTime, instructorName, maxCapacity),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun updateTrainingBatch(
        dojoId: String,
        batchId: String,
        name: String?,
        scheduleSummary: String?,
        startTime: String?,
        endTime: String?,
        instructorName: String?,
        maxCapacity: Int?,
        isActive: Boolean?,
    ): Result<TrainingBatch> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.updateMasterBatch(
                dojoId,
                batchId,
                UpdateTrainingBatchRequestDto(name, scheduleSummary, startTime, endTime, instructorName, maxCapacity, isActive),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadStudentFormMetadata(dojoId: String): Result<MasterStudentFormMetadata> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                val dto = apiService.getMasterStudentFormMetadata(dojoId)
                MasterStudentFormMetadata(
                    dojo = dto.dojo?.let { StudentFormDojoRef(it.id, it.name, it.code, it.branchIdentifier) },
                    batches = dto.batches.map { it.toDomain() },
                    karateStyles = dto.karateStyles.map { StudentFormStyleRef(it.id, it.name, it.code) },
                    beltRanks = dto.beltRanks.map {
                        MasterBeltCatalogItem(it.id, it.name, it.rankOrder, it.colorHex, it.isDan, it.karateStyleId, it.karateStyleName)
                    },
                    masters = dto.masters.map { StudentFormStaffRef(it.userId, it.fullName) },
                    seniors = dto.seniors.map { StudentFormStaffRef(it.userId, it.fullName) },
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadStudents(
        dojoId: String,
        query: String?,
        status: String?,
        beltRankId: String?,
        batchId: String?,
        page: Int,
        limit: Int,
    ): Result<MasterDataResult<PaginatedList<MasterStudentSummary>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(MasterStudentSummaryDto.serializer())
        runCatching {
            val userId = requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterStudents(dojoId, query, status, beltRankId, batchId, page, limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1 && query.isNullOrBlank() && status == null && beltRankId == null && batchId == null) {
                saveSnapshot("students", userId, dojoId, serializer, dto, nowMs)
            }
            MasterDataResult(
                PaginatedList(dto.items.map { it.toDomain() }, dto.page, dto.limit, dto.total, dto.hasMore),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireAuthorisedMasterUserId(dojoId)
            val cached = loadSnapshot("students", userId, dojoId, serializer)
                ?: throw wrapError(throwable)
            val filtered = cached.first.items.map { it.toDomain() }.filter { s ->
                val matchesQ = query.isNullOrBlank() ||
                    s.fullName.contains(query, ignoreCase = true) ||
                    s.membershipNumber.contains(query, ignoreCase = true) ||
                    (s.phone?.contains(query, ignoreCase = true) == true)
                val matchesStatus = status == null || s.status == status
                val matchesBatch = batchId == null || s.trainingBatchId == batchId
                matchesQ && matchesStatus && matchesBatch
            }
            MasterDataResult(
                PaginatedList(filtered, 1, filtered.size.coerceAtLeast(1), filtered.size, false),
                isFromCache = true,
                lastSyncedEpochMs = cached.second,
            )
        }
    }

    override suspend fun createStudent(
        dojoId: String,
        input: StudentBiodataInput,
    ): Result<MasterStudentCreatedResult> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val req = CreateMasterStudentRequestDto(
                fullName = input.fullName.orEmpty().trim(),
                email = input.email.orEmpty().trim().lowercase(),
                primaryWhatsapp = (input.primaryWhatsapp ?: input.phone).orEmpty().trim(),
                alternatePhone = input.alternatePhone?.trim()?.ifBlank { null },
                dateOfBirth = input.dateOfBirth?.trim()?.ifBlank { null },
                dateOfJoining = input.dateOfJoining?.trim()?.ifBlank { null },
                gender = input.gender?.trim()?.ifBlank { null },
                bloodGroup = input.bloodGroup?.trim()?.ifBlank { null },
                photoUrl = input.photoUrl?.trim()?.ifBlank { null },
                photoMediaId = input.photoMediaId?.trim()?.ifBlank { null },
                fatherName = input.fatherName?.trim()?.ifBlank { null },
                motherName = input.motherName?.trim()?.ifBlank { null },
                residentialAddress = input.residentialAddress?.trim()?.ifBlank { null },
                branchCode = input.branchCode?.trim()?.ifBlank { null },
                assignedMasterUserId = input.assignedMasterUserId?.trim()?.ifBlank { null },
                assignedSeniorUserId = input.assignedSeniorUserId?.trim()?.ifBlank { null },
                karateStyleId = input.karateStyleId?.trim()?.ifBlank { null },
                currentBeltRankId = input.currentBeltRankId?.trim()?.ifBlank { null },
                danKyuGrade = input.danKyuGrade?.trim()?.ifBlank { null },
                previousGradingDate = input.previousGradingDate?.trim()?.ifBlank { null },
                nextGradingEligibleDate = input.nextGradingEligibleDate?.trim()?.ifBlank { null },
                trainingBatchId = input.trainingBatchId?.trim()?.ifBlank { null },
                registrationDate = input.registrationDate?.trim()?.ifBlank { null },
                emergencyContact = input.emergencyContact?.trim()?.ifBlank { null },
                medicalNotes = input.medicalNotes?.trim()?.ifBlank { null },
            )
            val res = apiService.createMasterStudent(dojoId, req)
            MasterStudentCreatedResult(res.membershipId, res.membershipNumber, res.temporaryPassword, res.provisioningMode)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadStudentDetail(dojoId: String, membershipId: String): Result<MasterStudentDetail> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterStudentDetail(dojoId, membershipId).toDomain()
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
            apiService.updateMasterStudent(
                dojoId,
                membershipId,
                UpdateMasterStudentRequestDto(
                    membershipStatus = membershipStatus,
                    phone = phone?.trim()?.ifBlank { null },
                    email = email?.trim()?.lowercase()?.ifBlank { null },
                    reason = reason,
                ),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun updateStudentFullProfile(
        dojoId: String,
        membershipId: String,
        input: StudentBiodataInput,
    ): Result<MasterStudentDetail> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.updateMasterStudent(
                dojoId,
                membershipId,
                UpdateMasterStudentRequestDto(
                    membershipStatus = input.membershipStatus,
                    fullName = input.fullName?.trim()?.ifBlank { null },
                    phone = input.phone?.trim()?.ifBlank { null },
                    email = input.email?.trim()?.lowercase()?.ifBlank { null },
                    reason = input.reason?.trim()?.ifBlank { null },
                    dateOfBirth = input.dateOfBirth?.trim()?.ifBlank { null },
                    dateOfJoining = input.dateOfJoining?.trim()?.ifBlank { null },
                    gender = input.gender?.trim()?.ifBlank { null },
                    bloodGroup = input.bloodGroup?.trim()?.ifBlank { null },
                    photoUrl = input.photoUrl?.trim()?.ifBlank { null },
                    photoMediaId = input.photoMediaId?.trim()?.ifBlank { null },
                    fatherName = input.fatherName?.trim()?.ifBlank { null },
                    motherName = input.motherName?.trim()?.ifBlank { null },
                    primaryWhatsapp = input.primaryWhatsapp?.trim()?.ifBlank { null },
                    alternatePhone = input.alternatePhone?.trim()?.ifBlank { null },
                    residentialAddress = input.residentialAddress?.trim()?.ifBlank { null },
                    branchCode = input.branchCode?.trim()?.ifBlank { null },
                    assignedMasterUserId = input.assignedMasterUserId?.trim()?.ifBlank { null },
                    assignedSeniorUserId = input.assignedSeniorUserId?.trim()?.ifBlank { null },
                    karateStyleId = input.karateStyleId?.trim()?.ifBlank { null },
                    currentBeltRankId = input.currentBeltRankId?.trim()?.ifBlank { null },
                    danKyuGrade = input.danKyuGrade?.trim()?.ifBlank { null },
                    previousGradingDate = input.previousGradingDate?.trim()?.ifBlank { null },
                    nextGradingEligibleDate = input.nextGradingEligibleDate?.trim()?.ifBlank { null },
                    trainingBatchId = input.trainingBatchId?.trim()?.ifBlank { null },
                    registrationDate = input.registrationDate?.trim()?.ifBlank { null },
                    emergencyContact = input.emergencyContact?.trim()?.ifBlank { null },
                    medicalNotes = input.medicalNotes?.trim()?.ifBlank { null },
                ),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun updateStudentStatus(
        dojoId: String,
        membershipId: String,
        status: String,
        reason: String?,
    ): Result<MasterStudentDetail> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.updateMasterStudentStatus(
                dojoId,
                membershipId,
                UpdateStudentStatusRequestDto(status, reason?.trim()?.ifBlank { null }),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun addStudentDocument(
        dojoId: String,
        membershipId: String,
        documentType: String,
        title: String,
        mediaObjectId: String?,
        fileUrl: String,
    ): Result<MasterStudentDocument> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.addMasterStudentDocument(
                dojoId,
                membershipId,
                AddStudentDocumentRequestDto(documentType, title, mediaObjectId, fileUrl),
            )
            MasterStudentDocument(dto.id, dto.documentType, dto.title, dto.fileUrl, dto.createdAt)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun deleteStudentDocument(
        dojoId: String,
        membershipId: String,
        documentId: String,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.deleteMasterStudentDocument(dojoId, membershipId, documentId)
            Unit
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

    override suspend fun loadAttendanceDashboard(
        dojoId: String,
        date: String?,
        batchId: String?,
    ): Result<AttendanceDashboardData> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.getMasterAttendanceDashboard(dojoId, date, batchId).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceReport(
        dojoId: String,
        period: String,
        from: String?,
        to: String?,
        batchId: String?,
        membershipId: String?,
    ): Result<MasterAttendanceReportData> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.getMasterAttendanceReport(dojoId, period, from, to, batchId, membershipId).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceSessions(
        dojoId: String,
        date: String?,
        from: String?,
        to: String?,
        batchId: String?,
        page: Int,
        limit: Int,
    ): Result<MasterDataResult<PaginatedList<MasterAttendanceSession>>> = withContext(dispatchers.io) {
        val serializer = PaginatedResponseDto.serializer(MasterAttendanceSessionDto.serializer())
        runCatching {
            val userId = requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterAttendanceSessions(dojoId, date, from, to, batchId, page, limit)
            val nowMs = System.currentTimeMillis()
            if (page == 1 && date == null && from == null && to == null && batchId == null) {
                saveSnapshot("attendance_sessions", userId, dojoId, serializer, dto, nowMs)
            }
            MasterDataResult(
                PaginatedList(dto.items.map { it.toDomain() }, dto.page, dto.limit, dto.total, dto.hasMore),
                isFromCache = false,
                lastSyncedEpochMs = nowMs,
            )
        }.recoverCatching { throwable ->
            val userId = requireAuthorisedMasterUserId(dojoId)
            val cached = loadSnapshot("attendance_sessions", userId, dojoId, serializer)
                ?: throw wrapError(throwable)
            val items = cached.first.items.map { it.toDomain() }.filter {
                (batchId == null || it.trainingBatchId == batchId) &&
                    (date == null || it.sessionDate == date)
            }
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
        trainingBatchId: String?,
    ): Result<MasterAttendanceSession> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterAttendanceSession(
                dojoId,
                CreateAttendanceSessionRequestDto(sessionTitle, sessionDate, startTime, endTime, trainingBatchId),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceSessionDetail(
        dojoId: String,
        sessionId: String,
    ): Result<MasterAttendanceSessionDetail> = withContext(dispatchers.io) {
        runCatching {
            val userId = requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterAttendanceSessionDetail(dojoId, sessionId)
            saveSnapshot("att_detail_$sessionId", userId, dojoId, AttendanceSessionDetailDto.serializer(), dto, System.currentTimeMillis())
            val pending = offlineAttendanceQueue.pendingMapForSession(userId, dojoId, sessionId)
            dto.toDomain(pending)
        }.recoverCatching { throwable ->
            val userId = requireAuthorisedMasterUserId(dojoId)
            val cached = loadSnapshot("att_detail_$sessionId", userId, dojoId, AttendanceSessionDetailDto.serializer())
                ?: throw wrapError(throwable)
            val pending = offlineAttendanceQueue.pendingMapForSession(userId, dojoId, sessionId)
            cached.first.toDomain(pending)
        }
    }

    override suspend fun loadAttendanceSessionHistory(
        dojoId: String,
        sessionId: String,
    ): Result<List<AttendanceSessionHistoryEntry>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.getMasterAttendanceSessionHistory(dojoId, sessionId).map {
                AttendanceSessionHistoryEntry(it.id, it.studentName, it.membershipNumber, it.previousStatus, it.newStatus, it.changedByName, it.notes, it.changedAt)
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun markAttendance(
        dojoId: String,
        sessionId: String,
        entries: List<Triple<String, String, String?>>,
    ): Result<MasterAttendanceSessionDetail> = withContext(dispatchers.io) {
        val userId = runCatching { requireAuthorisedMasterUserId(dojoId) }
            .getOrElse { return@withContext Result.failure(wrapError(it)) }
        val requestEntries = offlineAttendanceQueue.buildRequestEntries(entries)
        runCatching {
            val dto = apiService.markMasterAttendance(
                dojoId,
                sessionId,
                BulkMarkAttendanceRequestDto(requestEntries),
            )
            saveSnapshot("att_detail_$sessionId", userId, dojoId, AttendanceSessionDetailDto.serializer(), dto, System.currentTimeMillis())
            val pending = offlineAttendanceQueue.pendingMapForSession(userId, dojoId, sessionId)
            dto.toDomain(pending)
        }.recoverCatching { throwable ->
            if (!offlineAttendanceQueue.shouldQueueOffline(throwable)) {
                throw wrapError(throwable)
            }
            val cached = loadSnapshot("att_detail_$sessionId", userId, dojoId, AttendanceSessionDetailDto.serializer())
            val nameMap = cached?.first?.roster?.associate { it.membershipId to it.studentName }.orEmpty()
            offlineAttendanceQueue.queueEntries(
                userId = userId,
                portalRole = PortalRole.MASTER.name,
                dojoId = dojoId,
                sessionId = sessionId,
                studentNamesByMembershipId = nameMap,
                requestEntries = requestEntries,
            )
            val pending = offlineAttendanceQueue.pendingMapForSession(userId, dojoId, sessionId)
            cached?.first?.toDomain(pending) ?: MasterAttendanceSessionDetail(
                id = sessionId,
                sessionDate = "",
                sessionTitle = "Offline Session Queue",
                startTime = null,
                endTime = null,
                roster = entries.map { (mId, st, notes) ->
                    AttendanceRosterEntry(
                        membershipId = mId,
                        membershipNumber = "",
                        studentName = nameMap[mId] ?: mId,
                        status = st,
                        notes = notes,
                        recordedAtIso = null,
                        isPendingOfflineSync = true,
                    )
                },
                queuedOfflineCount = pending.size,
            )
        }
    }

    override fun observePendingAttendanceForDojo(dojoId: String): Flow<Int> {
        val state = authRepository.sessionState.value as? SessionState.Authenticated ?: return flowOf(0)
        return offlineAttendanceQueue.observePendingCountForDojo(state.session.userId, dojoId)
    }

    override suspend fun retryPendingAttendanceSync() {
        offlineAttendanceQueue.triggerSyncNow()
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
                apiService.getMasterFeeTypes(dojoId).map { it.toDomain() }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createFeeType(
        dojoId: String,
        name: String,
        code: String,
        defaultAmountInr: String,
        billingCycle: String,
        feeCategory: String,
        description: String?,
    ): Result<MasterFeeType> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.createMasterFeeType(
                dojoId,
                CreateFeeTypeRequestDto(name, code, defaultAmountInr, billingCycle, feeCategory, description),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun updateFeeType(
        dojoId: String,
        feeTypeId: String,
        name: String?,
        defaultAmountInr: String?,
        billingCycle: String?,
        feeCategory: String?,
        description: String?,
        isActive: Boolean?,
    ): Result<MasterFeeType> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            apiService.updateMasterFeeType(
                dojoId,
                feeTypeId,
                UpdateFeeTypeRequestDto(name, defaultAmountInr, billingCycle, feeCategory, description, isActive),
            ).toDomain()
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadFeeAssessments(
        dojoId: String,
        status: String?,
        billingPeriod: String?,
        membershipId: String?,
        page: Int,
        limit: Int,
    ): Result<MasterFeesOverview> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterFeeAssessments(dojoId, status, billingPeriod, membershipId, page, limit)
            MasterFeesOverview(
                summary = MasterFeeSummary(
                    currencyCode = dto.summary.currencyCode,
                    totalAssessedInr = dto.summary.totalAssessedInr,
                    totalExpectedInr = dto.summary.totalExpectedInr.takeIf { it != "0.00" } ?: dto.summary.totalAssessedInr,
                    totalCollectedInr = dto.summary.totalCollectedInr,
                    totalOutstandingInr = dto.summary.totalOutstandingInr,
                    pendingCount = dto.summary.pendingCount,
                    partialCount = dto.summary.partialCount,
                    partialCollectedInr = dto.summary.partialCollectedInr,
                    waivedCount = dto.summary.waivedCount,
                    waivedAmountInr = dto.summary.waivedAmountInr,
                    monthlyCollectionInr = dto.summary.monthlyCollectionInr,
                ),
                assessments = PaginatedList(
                    dto.items.map {
                        MasterFeeAssessment(
                            it.id,
                            it.membershipId,
                            it.studentName,
                            it.membershipNumber,
                            it.feeTypeName,
                            it.feeCategory,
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
        paymentMethod: String,
        paymentDate: String?,
        referenceNote: String?,
    ): Result<MasterFeePaymentOutcome> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.recordMasterFeePayment(
                dojoId,
                assessmentId,
                RecordManualPaymentRequestDto(amountReceivedInr, notes, waiveRemaining, paymentMethod, paymentDate, referenceNote),
            )
            MasterFeePaymentOutcome(
                assessmentId = dto.id,
                status = dto.status,
                amountDueInr = dto.amountDueInr,
                amountReceivedInr = dto.amountReceivedInr,
                outstandingBalanceInr = dto.outstandingBalanceInr,
                paymentId = dto.paymentId,
                receiptId = dto.receiptId,
                receiptNumber = dto.receiptNumber,
                paymentMethod = dto.paymentMethod,
                paymentDate = dto.paymentDate,
                deltaPaidInr = dto.deltaPaidInr,
            )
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

    override suspend fun loadFeePayments(
        dojoId: String,
        membershipId: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<MasterFeePaymentItem>> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterFeePayments(dojoId, membershipId, page, limit)
            PaginatedList(dto.items.map { it.toDomain() }, dto.page, dto.limit, dto.total, dto.hasMore)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadFeeReceipt(dojoId: String, receiptId: String): Result<FeeReceiptDetail> =
        withContext(dispatchers.io) {
            runCatching {
                requireAuthorisedMasterUserId(dojoId)
                apiService.getMasterFeeReceipt(dojoId, receiptId).toDomain()
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadMonthlyFeeReport(
        dojoId: String,
        month: String?,
        from: String?,
        to: String?,
    ): Result<MonthlyFeeReportData> = withContext(dispatchers.io) {
        runCatching {
            requireAuthorisedMasterUserId(dojoId)
            val dto = apiService.getMasterMonthlyFeeReport(dojoId, month, from, to)
            MonthlyFeeReportData(
                currencyCode = dto.currencyCode,
                totalExpectedInr = dto.summary.totalExpectedInr,
                totalCollectedInr = dto.summary.totalCollectedInr,
                totalOutstandingInr = dto.summary.totalOutstandingInr,
                paymentCount = dto.summary.paymentCount,
                paidCount = dto.summary.paidCount,
                pendingCount = dto.summary.pendingCount,
                partialCount = dto.summary.partialCount,
                waivedCount = dto.summary.waivedCount,
                monthlyCollections = dto.monthlyCollections.map { it.month to it.collectedInr },
                methodBreakdown = dto.methodBreakdown.map { it.paymentMethod to it.collectedInr },
                csvContent = dto.csvContent,
            )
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
