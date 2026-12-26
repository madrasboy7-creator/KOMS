package com.koms.app.data.repository

import com.koms.app.core.network.AttendanceDashboardDto
import com.koms.app.core.network.AttendanceSessionDetailDto
import com.koms.app.core.network.FeeReceiptDetailDto
import com.koms.app.core.network.MasterAttendanceReportResponseDto
import com.koms.app.core.network.MasterAttendanceSessionDto
import com.koms.app.core.network.MasterFeePaymentItemDto
import com.koms.app.core.network.MasterFeeTypeDto
import com.koms.app.core.network.MasterStudentDetailDto
import com.koms.app.core.network.MasterStudentSummaryDto
import com.koms.app.core.network.TrainingBatchDto
import com.koms.app.domain.model.AttendanceBatchSummary
import com.koms.app.domain.model.AttendanceBucketMetrics
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.AttendanceRosterEntry
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterAttendanceReportData
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterFeePaymentItem
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterStudentAchievementEntry
import com.koms.app.domain.model.MasterStudentCertificateEntry
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentDocument
import com.koms.app.domain.model.MasterStudentFeeEntry
import com.koms.app.domain.model.MasterStudentGradingEntry
import com.koms.app.domain.model.MasterStudentPaymentHistoryItem
import com.koms.app.domain.model.MasterStudentStatusHistoryItem
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.TrainingBatch

internal fun TrainingBatchDto.toDomain() = TrainingBatch(
    id = id,
    name = name,
    code = code,
    scheduleSummary = scheduleSummary,
    startTime = startTime,
    endTime = endTime,
    instructorName = instructorName,
    maxCapacity = maxCapacity,
    isActive = isActive,
    studentCount = studentCount,
    sessionCount = sessionCount,
)

internal fun MasterStudentSummaryDto.toDomain() = MasterStudentSummary(
    membershipId = membershipId,
    userId = userId,
    membershipNumber = membershipNumber,
    status = status,
    fullName = fullName,
    email = email,
    phone = phone,
    photoUrl = photoUrl,
    trainingBatchId = trainingBatchId,
    trainingBatchName = trainingBatchName,
    karateStyleName = karateStyleName,
    currentBeltName = currentBeltName,
    currentBeltColorHex = currentBeltColorHex,
    joinedAtIso = joinedAt,
)

internal fun MasterStudentDetailDto.toDomain() = MasterStudentDetail(
    membershipId = membershipId,
    userId = userId,
    membershipNumber = membershipNumber,
    status = status,
    fullName = fullName,
    email = email,
    phone = phone,
    dateOfBirth = dateOfBirth,
    ageYears = ageYears,
    dateOfJoining = dateOfJoining,
    registrationDate = registrationDate,
    gender = gender,
    bloodGroup = bloodGroup,
    photoUrl = photoUrl,
    fatherName = fatherName,
    motherName = motherName,
    guardianName = guardianName,
    primaryWhatsapp = primaryWhatsapp,
    alternatePhone = alternatePhone,
    residentialAddress = residentialAddress,
    previousExperience = previousExperience,
    dojoId = dojoId,
    dojoName = dojoName,
    dojoCode = dojoCode,
    branchCode = branchCode,
    assignedMasterUserId = assignedMasterUserId,
    assignedMasterName = assignedMasterName,
    assignedSeniorUserId = assignedSeniorUserId,
    assignedSeniorName = assignedSeniorName,
    karateStyleId = karateStyleId,
    karateStyleName = karateStyleName,
    currentBeltRankId = currentBeltRankId,
    currentBeltName = currentBeltName,
    currentBeltColorHex = currentBeltColorHex,
    danKyuGrade = danKyuGrade,
    previousGradingDate = previousGradingDate,
    nextGradingEligibleDate = nextGradingEligibleDate,
    trainingBatchId = trainingBatchId,
    trainingBatchName = trainingBatchName,
    trainingBatchSchedule = trainingBatchSchedule,
    emergencyContact = emergencyContact,
    medicalNotes = medicalNotes,
    joinedAtIso = joinedAt,
    totalAttendanceSessions = attendanceSummary.totalSessions,
    presentAttendanceCount = attendanceSummary.presentCount,
    exactPresentCount = attendanceSummary.exactPresentCount,
    lateCount = attendanceSummary.lateCount,
    absentCount = attendanceSummary.absentCount,
    excusedCount = attendanceSummary.excusedCount,
    eligibleAttendanceSessions = attendanceSummary.eligibleSessions,
    attendancePercentage = attendanceSummary.attendancePercentage,
    documents = documents.map {
        MasterStudentDocument(it.id, it.documentType, it.title, it.fileUrl, it.createdAt)
    },
    statusHistory = statusHistory.map {
        MasterStudentStatusHistoryItem(it.id, it.previousStatus, it.newStatus, it.reason, it.changedAt)
    },
    gradings = gradings.map {
        MasterStudentGradingEntry(it.id, it.gradingDate, it.fromBeltName, it.toBeltName, it.passed, it.remarks)
    },
    achievements = achievements.map {
        MasterStudentAchievementEntry(it.id, it.title, it.category, it.awardedAt)
    },
    certificates = certificates.map {
        MasterStudentCertificateEntry(it.id, it.certificateNumber, it.title, it.issuedDate)
    },
    fees = fees.map {
        MasterStudentFeeEntry(it.id, it.feeTypeName, it.billingPeriod, it.amountDueInr, it.amountReceivedInr, it.outstandingBalanceInr, it.status, it.dueDate)
    },
    paymentHistory = paymentHistory.map {
        MasterStudentPaymentHistoryItem(it.id, it.receiptId, it.receiptNumber, it.amountPaidInr, it.paymentMethod, it.paymentDate, it.referenceNote, it.remarks)
    },
)

internal fun MasterAttendanceSessionDto.toDomain() = MasterAttendanceSession(
    id = id,
    sessionDate = sessionDate,
    sessionTitle = sessionTitle,
    startTime = startTime,
    endTime = endTime,
    trainingBatchId = trainingBatchId,
    trainingBatchName = trainingBatchName,
    totalMarked = totalMarked,
    presentCount = presentCount,
    absentCount = absentCount,
    leaveCount = leaveCount,
    lateCount = lateCount,
)

internal fun AttendanceSessionDetailDto.toDomain(
    pendingMap: Map<String, Pair<String, String?>> = emptyMap(),
) = MasterAttendanceSessionDetail(
    id = id,
    sessionDate = sessionDate,
    sessionTitle = sessionTitle,
    startTime = startTime,
    endTime = endTime,
    trainingBatchId = trainingBatchId,
    trainingBatchName = trainingBatchName,
    roster = roster.map {
        val pending = pendingMap[it.membershipId]
        AttendanceRosterEntry(
            membershipId = it.membershipId,
            membershipNumber = it.membershipNumber,
            studentName = it.studentName,
            trainingBatchId = it.trainingBatchId,
            trainingBatchName = it.trainingBatchName,
            status = pending?.first ?: it.status,
            notes = pending?.second ?: it.notes,
            recordedAtIso = it.recordedAt,
            updatedAtIso = it.updatedAt,
            isPendingOfflineSync = pending != null,
        )
    },
    queuedOfflineCount = pendingMap.size,
)

internal fun AttendanceDashboardDto.toDomain() = AttendanceDashboardData(
    date = date,
    totalStudents = totalStudents,
    presentToday = presentToday,
    absentToday = absentToday,
    leaveToday = leaveToday,
    lateToday = lateToday,
    eligibleRecordsToday = eligibleRecordsToday,
    attendancePercentage = attendancePercentage,
    sessionsCount = sessionsCount,
    batchesSummary = batchesSummary.map {
        AttendanceBatchSummary(it.sessionId, it.sessionTitle, it.batchId, it.batchName, it.presentCount, it.absentCount, it.lateCount, it.leaveCount, it.attendancePercentage)
    },
)

internal fun MasterAttendanceReportResponseDto.toDomain() = MasterAttendanceReportData(
    period = period,
    overall = AttendanceBucketMetrics("Overall", null, overall.totalSessions, overall.presentCount, overall.lateCount, overall.absentCount, overall.excusedCount, overall.eligibleSessions, overall.attendancePercentage),
    periodBreakdown = periodBreakdown.map {
        AttendanceBucketMetrics(it.label, null, it.totalSessions, it.presentCount, it.lateCount, it.absentCount, it.excusedCount, it.eligibleSessions, it.attendancePercentage)
    },
    batchBreakdown = batchBreakdown.map {
        AttendanceBucketMetrics(it.batchName, it.batchId, it.totalSessions, it.presentCount, it.lateCount, it.absentCount, it.excusedCount, it.eligibleSessions, it.attendancePercentage)
    },
    studentBreakdown = studentBreakdown.map {
        AttendanceBucketMetrics(it.studentName, it.membershipNumber, it.totalSessions, it.presentCount, it.lateCount, it.absentCount, it.excusedCount, it.eligibleSessions, it.attendancePercentage)
    },
    csvContent = csvContent,
)

internal fun MasterFeeTypeDto.toDomain() = MasterFeeType(
    id = id,
    name = name,
    code = code,
    feeCategory = feeCategory,
    description = description,
    defaultAmountInr = defaultAmountInr,
    billingCycle = billingCycle,
    isActive = isActive,
)

internal fun MasterFeePaymentItemDto.toDomain() = MasterFeePaymentItem(
    id = id,
    assessmentId = assessmentId,
    membershipId = membershipId,
    studentName = studentName,
    membershipNumber = membershipNumber,
    feeTypeName = feeTypeName,
    billingPeriod = billingPeriod,
    amountPaidInr = amountPaidInr,
    paymentMethod = paymentMethod,
    paymentDate = paymentDate,
    referenceNote = referenceNote,
    remarks = remarks,
    isWaiver = isWaiver,
    recordedByName = recordedByName,
    receiptId = receiptId,
    receiptNumber = receiptNumber,
    recordedAtIso = recordedAt,
)

internal fun FeeReceiptDetailDto.toDomain() = FeeReceiptDetail(
    id = id,
    receiptNumber = receiptNumber,
    currencyCode = currencyCode,
    amountPaidInr = amountPaidInr,
    balanceAfterInr = balanceAfterInr,
    totalAmountInr = totalAmountInr,
    assessmentStatus = assessmentStatus,
    paymentMethod = paymentMethod,
    paymentDate = paymentDate,
    billingPeriod = billingPeriod,
    feeTypeName = feeTypeName,
    studentName = studentName,
    membershipNumber = membershipNumber,
    studentPhone = studentPhone,
    dojoName = dojoName,
    dojoCode = dojoCode,
    dojoAddress = dojoAddress,
    issuedByName = issuedByName,
    referenceNote = referenceNote,
    remarks = remarks,
    isWaiver = isWaiver,
    issuedAtIso = issuedAt,
)
