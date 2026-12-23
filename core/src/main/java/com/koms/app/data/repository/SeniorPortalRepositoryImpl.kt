package com.koms.app.data.repository

import com.koms.app.core.common.DispatcherProvider
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.BulkMarkAttendanceRequestDto
import com.koms.app.core.network.CreateAttendanceSessionRequestDto
import com.koms.app.core.network.CreateFeeAssessmentRequestDto
import com.koms.app.core.network.CreateMasterAnnouncementRequestDto
import com.koms.app.core.network.CreateMasterEventRequestDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.MarkAttendanceEntryRequestDto
import com.koms.app.core.network.MasterApplicationItemDto
import com.koms.app.core.network.MasterAttendanceSessionDto
import com.koms.app.core.network.MasterStudentSummaryDto
import com.koms.app.core.network.QrCheckInRequestDto
import com.koms.app.core.network.RecordGradingRequestDto
import com.koms.app.core.network.RecordManualPaymentRequestDto
import com.koms.app.core.network.RejectApplicationRequestDto
import com.koms.app.core.network.RequestCorrectionRequestDto
import com.koms.app.core.network.ReviewApplicationRequestDto
import com.koms.app.core.network.SubmitJudgeScoreRequestDto
import com.koms.app.core.network.UpdateMasterEventRequestDto
import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.AttendanceRosterEntry
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterApplicationMembershipRef
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterBeltCatalogItem
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterDojoSummary
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.domain.model.MasterFeeSummary
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterGradingRecord
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.SeniorDashboardData
import com.koms.app.domain.model.SeniorDashboardStats
import com.koms.app.domain.model.SeniorFeesOverview
import com.koms.app.domain.model.SeniorGradingsOverview
import com.koms.app.domain.model.SeniorIdentity
import com.koms.app.domain.model.SeniorStudentDetail
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.model.TournamentCalculatedResult
import com.koms.app.domain.model.TournamentCategoryDetail
import com.koms.app.domain.model.TournamentJudgeSlot
import com.koms.app.domain.model.TournamentParticipantDetail
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.SeniorPortalRepository
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeniorPortalRepositoryImpl @Inject constructor(
    private val apiService: KomsApiService,
    private val authRepository: AuthRepository,
    private val errorParser: ApiErrorParser,
    private val dispatchers: DispatcherProvider,
) : SeniorPortalRepository {

    private fun requireSeniorDojoScope(dojoId: String?) {
        val state = authRepository.sessionState.value
        if (state !is SessionState.Authenticated || state.session.portalRole != PortalRole.SENIOR) {
            throw ApiException(ApiError(403, "Senior Instructor portal authentication required"))
        }
        if (!dojoId.isNullOrBlank()) {
            val session = state.session
            val hasAssignment = session.assignments.any {
                it.portalRole == PortalRole.SENIOR && it.dojoId == dojoId
            } || session.dojoId == dojoId
            if (!hasAssignment) {
                throw ApiException(ApiError(403, "You are not assigned as Senior to this dojo"))
            }
        }
    }

    override suspend fun loadDashboard(dojoId: String?): Result<SeniorDashboardData> =
        withContext(dispatchers.io) {
            runCatching {
                requireSeniorDojoScope(dojoId)
                val dto = apiService.getSeniorDashboard(dojoId)
                SeniorDashboardData(
                    senior = SeniorIdentity(dto.senior.userId, dto.senior.fullName, dto.senior.email),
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
                    grantedPermissions = dto.grantedPermissions.toSet(),
                    statistics = SeniorDashboardStats(
                        dto.statistics.pendingApplications,
                        dto.statistics.activeStudents,
                        dto.statistics.todayAttendanceSessions,
                        dto.statistics.pendingFeeAssessments,
                    ),
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadApplications(
        dojoId: String?,
        status: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<MasterApplication>> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorApplications(dojoId, status, page, limit)
            PaginatedList(
                items = dto.items.map(::mapApplication),
                page = dto.page,
                limit = dto.limit,
                total = dto.total,
                hasMore = dto.hasMore,
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun approveApplication(
        dojoId: String?,
        applicationId: String,
        reviewNotes: String?,
    ): Result<ApplicationDecisionResult> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val res = apiService.approveSeniorApplication(applicationId, ReviewApplicationRequestDto(reviewNotes), dojoId)
            ApplicationDecisionResult(res.applicationId, res.status, res.membershipId, res.membershipNumber, res.message)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun requestCorrection(
        dojoId: String?,
        applicationId: String,
        notes: String,
    ): Result<ApplicationDecisionResult> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val res = apiService.requestCorrectionSeniorApplication(applicationId, RequestCorrectionRequestDto(notes), dojoId)
            ApplicationDecisionResult(res.applicationId, res.status, message = res.message)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun rejectApplication(
        dojoId: String?,
        applicationId: String,
        reason: String,
    ): Result<ApplicationDecisionResult> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val res = apiService.rejectSeniorApplication(applicationId, RejectApplicationRequestDto(reason), dojoId)
            ApplicationDecisionResult(res.applicationId, res.status, message = res.message)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadStudents(
        dojoId: String?,
        query: String?,
        status: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<MasterStudentSummary>> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorStudents(dojoId, query?.takeIf { it.isNotBlank() }, status, page, limit)
            PaginatedList(
                items = dto.items.map(::mapStudentSummary),
                page = dto.page,
                limit = dto.limit,
                total = dto.total,
                hasMore = dto.hasMore,
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadStudentDetail(
        dojoId: String?,
        membershipId: String,
    ): Result<SeniorStudentDetail> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorStudentDetail(membershipId, dojoId)
            SeniorStudentDetail(
                membershipId = dto.membershipId,
                userId = dto.userId,
                membershipNumber = dto.membershipNumber,
                status = dto.status,
                fullName = dto.fullName,
                email = dto.email,
                phone = dto.phone,
                karateStyleName = dto.karateStyleName,
                currentBeltName = dto.currentBeltName,
                joinedAtIso = dto.joinedAt,
                totalAttendanceSessions = dto.attendanceSummary.totalSessions,
                presentAttendanceCount = dto.attendanceSummary.presentCount,
                attendancePercentage = dto.attendanceSummary.attendancePercentage,
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceSessions(
        dojoId: String?,
        page: Int,
        limit: Int,
    ): Result<PaginatedList<MasterAttendanceSession>> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorAttendanceSessions(dojoId, page, limit)
            PaginatedList(
                items = dto.items.map(::mapSession),
                page = dto.page,
                limit = dto.limit,
                total = dto.total,
                hasMore = dto.hasMore,
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun createAttendanceSession(
        dojoId: String?,
        sessionTitle: String,
        sessionDate: String,
        startTime: String?,
        endTime: String?,
    ): Result<MasterAttendanceSession> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.createSeniorAttendanceSession(
                CreateAttendanceSessionRequestDto(sessionTitle, sessionDate, startTime, endTime),
                dojoId,
            )
            mapSession(dto)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAttendanceSessionDetail(
        dojoId: String?,
        sessionId: String,
    ): Result<MasterAttendanceSessionDetail> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorAttendanceSessionDetail(sessionId, dojoId)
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
        dojoId: String?,
        sessionId: String,
        entries: List<Pair<String, String>>,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            apiService.markSeniorAttendance(
                sessionId,
                BulkMarkAttendanceRequestDto(entries.map { (mId, st) -> MarkAttendanceEntryRequestDto(mId, st) }),
                dojoId,
            )
            Unit
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun submitQrCheckIn(
        dojoId: String?,
        sessionId: String,
        token: String,
    ): Result<QrCheckInOutcome> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.seniorQrCheckIn(sessionId, QrCheckInRequestDto(token), dojoId)
            QrCheckInOutcome(dto.recordId, dto.membershipId, dto.membershipNumber, dto.studentName, dto.status, dto.recordedAt)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadFeeAssessments(
        dojoId: String?,
        page: Int,
        limit: Int,
    ): Result<SeniorFeesOverview> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorFeeAssessments(dojoId, page, limit)
            SeniorFeesOverview(
                summary = MasterFeeSummary(
                    dto.summary.currencyCode,
                    dto.summary.totalAssessedInr,
                    dto.summary.totalCollectedInr,
                    dto.summary.totalOutstandingInr,
                    dto.summary.pendingCount,
                ),
                feeTypes = dto.feeTypes.map {
                    MasterFeeType(it.id, it.name, it.code, it.defaultAmountInr, it.billingCycle)
                },
                assessments = PaginatedList(
                    items = dto.items.map {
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
                    page = dto.page,
                    limit = dto.limit,
                    total = dto.total,
                    hasMore = dto.hasMore,
                ),
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun createFeeAssessment(
        dojoId: String?,
        membershipId: String,
        feeTypeId: String,
        billingPeriod: String,
        billingPeriodStart: String,
        billingPeriodEnd: String,
        dueDate: String,
        amountDueInr: String,
        notes: String?,
    ): Result<String> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.createSeniorFeeAssessment(
                CreateFeeAssessmentRequestDto(
                    membershipId,
                    feeTypeId,
                    billingPeriod,
                    billingPeriodStart,
                    billingPeriodEnd,
                    dueDate,
                    amountDueInr,
                    notes,
                ),
                dojoId,
            )
            dto.id
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun recordManualFeePayment(
        dojoId: String?,
        assessmentId: String,
        amountReceivedInr: String,
        notes: String?,
        waiveRemaining: Boolean,
    ): Result<String> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.recordSeniorFeePayment(
                assessmentId,
                RecordManualPaymentRequestDto(amountReceivedInr, notes, waiveRemaining),
                dojoId,
            )
            dto.status
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadGradings(dojoId: String?): Result<SeniorGradingsOverview> =
        withContext(dispatchers.io) {
            runCatching {
                requireSeniorDojoScope(dojoId)
                val dto = apiService.getSeniorGradings(dojoId)
                SeniorGradingsOverview(
                    beltCatalog = dto.beltCatalog.map {
                        MasterBeltCatalogItem(
                            it.id,
                            it.name,
                            it.rankOrder,
                            it.colorHex,
                            it.isDan,
                            it.karateStyleId,
                            it.karateStyleName,
                        )
                    },
                    history = dto.history.map {
                        MasterGradingRecord(
                            it.id,
                            it.membershipId,
                            it.studentName,
                            it.membershipNumber,
                            it.fromBeltName,
                            it.toBeltName,
                            it.karateStyleName,
                            it.gradingDate,
                            it.passed,
                            it.remarks,
                        )
                    },
                )
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun recordGrading(
        dojoId: String?,
        membershipId: String,
        toBeltRankId: String,
        gradingDate: String,
        passed: Boolean,
        remarks: String?,
    ): Result<Boolean> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            apiService.recordSeniorGrading(
                RecordGradingRequestDto(membershipId, toBeltRankId, gradingDate, passed, remarks),
                dojoId,
            ).passed
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadEvents(dojoId: String?): Result<List<MasterEvent>> =
        withContext(dispatchers.io) {
            runCatching {
                requireSeniorDojoScope(dojoId)
                apiService.getSeniorEvents(dojoId).map {
                    MasterEvent(
                        it.id,
                        it.title,
                        it.description,
                        it.eventType,
                        it.location,
                        it.startsAt,
                        it.endsAt,
                        it.isPublic,
                        it.maxParticipants,
                        it.registrationCount,
                    )
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadEventRegistrations(
        dojoId: String?,
        eventId: String,
    ): Result<List<MasterEventRegistration>> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            apiService.getSeniorEventRegistrations(eventId, dojoId).map {
                MasterEventRegistration(
                    it.registrationId,
                    it.membershipId,
                    it.membershipNumber,
                    it.studentName,
                    it.status,
                    it.registeredAt,
                )
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun createEvent(
        dojoId: String?,
        title: String,
        description: String?,
        eventType: String,
        location: String?,
        startsAt: String,
        endsAt: String,
        isPublic: Boolean,
        maxParticipants: Int?,
    ): Result<MasterEvent> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.createSeniorEvent(
                CreateMasterEventRequestDto(title, description, eventType, location, startsAt, endsAt, isPublic, maxParticipants),
                dojoId,
            )
            MasterEvent(dto.id, dto.title, dto.description, dto.eventType, dto.location, dto.startsAt, dto.endsAt, dto.isPublic, dto.maxParticipants, dto.registrationCount)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun toggleEventVisibility(
        dojoId: String?,
        eventId: String,
        isPublic: Boolean,
    ): Result<MasterEvent> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.updateSeniorEvent(eventId, UpdateMasterEventRequestDto(isPublic = isPublic), dojoId)
            MasterEvent(dto.id, dto.title, dto.description, dto.eventType, dto.location, dto.startsAt, dto.endsAt, dto.isPublic, dto.maxParticipants, dto.registrationCount)
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadTournaments(dojoId: String?): Result<List<MasterTournamentSummary>> =
        withContext(dispatchers.io) {
            runCatching {
                requireSeniorDojoScope(dojoId)
                apiService.getSeniorTournaments(dojoId).map {
                    MasterTournamentSummary(
                        it.id,
                        it.title,
                        it.description,
                        it.venue,
                        it.tournamentDate,
                        it.isPublic,
                        it.status,
                        it.categoryCount,
                        it.participantCount,
                    )
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun loadTournamentDetail(
        dojoId: String?,
        tournamentId: String,
    ): Result<MasterTournamentDetail> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val dto = apiService.getSeniorTournamentDetail(tournamentId, dojoId)
            MasterTournamentDetail(
                id = dto.id,
                title = dto.title,
                description = dto.description,
                venue = dto.venue,
                tournamentDate = dto.tournamentDate,
                isPublic = dto.isPublic,
                status = dto.status,
                categories = dto.categories.map { c ->
                    TournamentCategoryDetail(
                        id = c.id,
                        categoryType = c.categoryType,
                        kobudoEquipment = c.kobudoEquipment,
                        divisionName = c.divisionName,
                        ageGroup = c.ageGroup,
                        beltGroup = c.beltGroup,
                        judges = c.judges.map { j ->
                            TournamentJudgeSlot(j.assignmentId, j.judgeUserId, j.judgeName, j.judgeSlot, j.isCurrentUser)
                        },
                        participants = c.participants.map { p ->
                            TournamentParticipantDetail(
                                participantId = p.participantId,
                                membershipId = p.membershipId,
                                studentName = p.studentName,
                                membershipNumber = p.membershipNumber,
                                scoresCount = p.scoresCount,
                                scores = p.scores.map { s -> s.judgeAssignmentId to s.rawScore },
                                result = p.result?.let { r ->
                                    TournamentCalculatedResult(r.judgeCount, r.droppedLowestScore, r.droppedHighestScore, r.finalScore)
                                },
                            )
                        },
                    )
                },
            )
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun submitJudgeScore(
        dojoId: String?,
        tournamentId: String,
        categoryId: String,
        participantId: String,
        rawScore: Double,
    ): Result<TournamentCalculatedResult?> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            val res = apiService.submitSeniorJudgeScore(
                tournamentId,
                SubmitJudgeScoreRequestDto(categoryId, participantId, rawScore),
                dojoId,
            )
            res.calculatedResult?.let {
                TournamentCalculatedResult(it.judgeCount, it.droppedLowestScore, it.droppedHighestScore, it.finalScore)
            }
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadAnnouncements(dojoId: String?): Result<List<MasterAnnouncement>> =
        withContext(dispatchers.io) {
            runCatching {
                requireSeniorDojoScope(dojoId)
                apiService.getSeniorAnnouncements(dojoId).map {
                    MasterAnnouncement(it.id, it.title, it.body, it.isPublic, it.publishedAt, it.expiresAt, it.targetRole)
                }
            }.recoverCatching { throw wrapError(it) }
        }

    override suspend fun createAnnouncement(
        dojoId: String?,
        title: String,
        body: String,
        isPublic: Boolean,
        targetRole: String?,
    ): Result<String> = withContext(dispatchers.io) {
        runCatching {
            requireSeniorDojoScope(dojoId)
            apiService.createSeniorAnnouncement(
                CreateMasterAnnouncementRequestDto(title, body, isPublic, targetRole),
                dojoId,
            ).id
        }.recoverCatching { throw wrapError(it) }
    }

    override suspend fun loadDojoSettings(dojoId: String?): Result<MasterDojoSettings> =
        withContext(dispatchers.io) {
            runCatching {
                requireSeniorDojoScope(dojoId)
                val dto = apiService.getSeniorDojoSettings(dojoId)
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

    private fun wrapError(throwable: Throwable): ApiException =
        throwable as? ApiException ?: ApiException(errorParser.parse(throwable), throwable)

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

    private fun mapSession(dto: MasterAttendanceSessionDto) = MasterAttendanceSession(
        dto.id,
        dto.sessionDate,
        dto.sessionTitle,
        dto.startTime,
        dto.endTime,
        dto.totalMarked,
        dto.presentCount,
    )
}
