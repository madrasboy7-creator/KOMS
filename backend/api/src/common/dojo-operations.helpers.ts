import { BadRequestException, ConflictException, ForbiddenException, NotFoundException } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import {
  calculateAgeYears,
  computeAttendanceStats,
  formatPaiseAsInr,
  generateFeeReceiptNumber,
  paiseFromDecimalLike,
  toCsv,
} from './student-management.helpers';

export interface AttendanceBulkEntryInput {
  membershipId: string;
  status: 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED';
  notes?: string;
  clientMutationId?: string;
  clientMarkedAt?: string;
}

export interface ManualPaymentInput {
  amountReceivedInr: string;
  notes?: string;
  waiveRemaining?: boolean;
  paymentMethod?: 'CASH' | 'BANK_TRANSFER' | 'OTHER';
  paymentDate?: string;
  referenceNote?: string;
}

function toIsoDateOnly(d: Date | null | undefined): string | null {
  return d ? d.toISOString().slice(0, 10) : null;
}

function parseOptionalDate(iso: string | null | undefined): Date | null | undefined {
  if (iso === undefined) return undefined;
  if (iso === null || iso.trim() === '') return null;
  return new Date(`${iso.slice(0, 10)}T00:00:00.000Z`);
}

export async function createOrUpdateStudentBiodata(
  tx: Prisma.TransactionClient,
  params: {
    organisationId: string;
    dojoId: string;
    membershipId: string;
    userId: string;
    actorUserId: string;
    branchCode?: string | null;
    data: {
      dateOfBirth?: string | null;
      gender?: string | null;
      bloodGroup?: string | null;
      photoUrl?: string | null;
      photoMediaId?: string | null;
      fatherName?: string | null;
      motherName?: string | null;
      primaryWhatsapp?: string | null;
      alternatePhone?: string | null;
      residentialAddress?: string | null;
      branchCode?: string | null;
      assignedMasterUserId?: string | null;
      assignedSeniorUserId?: string | null;
      karateStyleId?: string | null;
      danKyuGrade?: string | null;
      previousGradingDate?: string | null;
      nextGradingEligibleDate?: string | null;
      trainingBatchId?: string | null;
      registrationDate?: string | null;
      emergencyContact?: string | null;
      medicalNotes?: string | null;
    };
  },
) {
  const { organisationId, dojoId, membershipId, userId, actorUserId, data } = params;
  if (data.trainingBatchId) {
    const batch = await tx.trainingBatch.findFirst({
      where: { id: data.trainingBatchId, dojoId },
      select: { id: true },
    });
    if (!batch) {
      throw new NotFoundException('Selected training batch does not belong to this dojo');
    }
  }

  return tx.studentProfile.upsert({
    where: { membershipId },
    create: {
      organisationId,
      dojoId,
      membershipId,
      userId,
      dateOfBirth: parseOptionalDate(data.dateOfBirth) ?? null,
      gender: data.gender ?? null,
      bloodGroup: data.bloodGroup ?? null,
      photoUrl: data.photoUrl ?? null,
      photoMediaId: data.photoMediaId ?? null,
      fatherName: data.fatherName ?? null,
      motherName: data.motherName ?? null,
      primaryWhatsapp: data.primaryWhatsapp ?? null,
      alternatePhone: data.alternatePhone ?? null,
      residentialAddress: data.residentialAddress ?? null,
      branchCode: data.branchCode ?? params.branchCode ?? null,
      assignedMasterUserId: data.assignedMasterUserId ?? null,
      assignedSeniorUserId: data.assignedSeniorUserId ?? null,
      karateStyleId: data.karateStyleId ?? null,
      danKyuGrade: data.danKyuGrade ?? null,
      previousGradingDate: parseOptionalDate(data.previousGradingDate) ?? null,
      nextGradingEligibleDate: parseOptionalDate(data.nextGradingEligibleDate) ?? null,
      trainingBatchId: data.trainingBatchId ?? null,
      registrationDate: parseOptionalDate(data.registrationDate) ?? new Date(),
      emergencyContact: data.emergencyContact ?? null,
      medicalNotes: data.medicalNotes ?? null,
      createdByUserId: actorUserId,
      updatedByUserId: actorUserId,
    },
    update: {
      ...(data.dateOfBirth !== undefined ? { dateOfBirth: parseOptionalDate(data.dateOfBirth) } : {}),
      ...(data.gender !== undefined ? { gender: data.gender } : {}),
      ...(data.bloodGroup !== undefined ? { bloodGroup: data.bloodGroup } : {}),
      ...(data.photoUrl !== undefined ? { photoUrl: data.photoUrl } : {}),
      ...(data.photoMediaId !== undefined ? { photoMediaId: data.photoMediaId } : {}),
      ...(data.fatherName !== undefined ? { fatherName: data.fatherName } : {}),
      ...(data.motherName !== undefined ? { motherName: data.motherName } : {}),
      ...(data.primaryWhatsapp !== undefined ? { primaryWhatsapp: data.primaryWhatsapp } : {}),
      ...(data.alternatePhone !== undefined ? { alternatePhone: data.alternatePhone } : {}),
      ...(data.residentialAddress !== undefined ? { residentialAddress: data.residentialAddress } : {}),
      ...(data.branchCode !== undefined ? { branchCode: data.branchCode } : {}),
      ...(data.assignedMasterUserId !== undefined ? { assignedMasterUserId: data.assignedMasterUserId } : {}),
      ...(data.assignedSeniorUserId !== undefined ? { assignedSeniorUserId: data.assignedSeniorUserId } : {}),
      ...(data.karateStyleId !== undefined ? { karateStyleId: data.karateStyleId } : {}),
      ...(data.danKyuGrade !== undefined ? { danKyuGrade: data.danKyuGrade } : {}),
      ...(data.previousGradingDate !== undefined
        ? { previousGradingDate: parseOptionalDate(data.previousGradingDate) }
        : {}),
      ...(data.nextGradingEligibleDate !== undefined
        ? { nextGradingEligibleDate: parseOptionalDate(data.nextGradingEligibleDate) }
        : {}),
      ...(data.trainingBatchId !== undefined ? { trainingBatchId: data.trainingBatchId } : {}),
      ...(data.registrationDate !== undefined
        ? { registrationDate: parseOptionalDate(data.registrationDate) }
        : {}),
      ...(data.emergencyContact !== undefined ? { emergencyContact: data.emergencyContact } : {}),
      ...(data.medicalNotes !== undefined ? { medicalNotes: data.medicalNotes } : {}),
      updatedByUserId: actorUserId,
    },
  });
}

export async function applyIdempotentBulkAttendance(
  tx: Prisma.TransactionClient,
  params: {
    organisationId: string;
    dojoId: string;
    sessionId: string;
    actorUserId: string;
    entries: AttendanceBulkEntryInput[];
    allowEditExisting?: boolean;
  },
) {
  const { organisationId, dojoId, sessionId, actorUserId, entries, allowEditExisting = true } = params;
  let processedCount = 0;
  let deduplicatedCount = 0;
  let skippedStaleCount = 0;

  for (const entry of entries) {
    if (entry.clientMutationId) {
      const duplicateByMutation = await tx.attendanceRecord.findUnique({
        where: { clientMutationId: entry.clientMutationId },
        select: { id: true, sessionId: true, membershipId: true },
      });
      if (duplicateByMutation) {
        deduplicatedCount += 1;
        continue;
      }
    }

    const membership = await tx.membership.findFirst({
      where: { id: entry.membershipId, dojoId, status: 'ACTIVE' },
      select: { id: true },
    });
    if (!membership) {
      throw new NotFoundException(`Active membership ${entry.membershipId} not found in this dojo`);
    }

    const existing = await tx.attendanceRecord.findUnique({
      where: { sessionId_membershipId: { sessionId, membershipId: entry.membershipId } },
    });

    const clientMarkedAt = entry.clientMarkedAt ? new Date(entry.clientMarkedAt) : null;

    if (existing) {
      if (!allowEditExisting && existing.status !== entry.status) {
        throw new ForbiddenException('Missing required Senior permission: ATTENDANCE_EDIT');
      }
      if (
        clientMarkedAt &&
        !Number.isNaN(clientMarkedAt.getTime()) &&
        existing.updatedAt.getTime() > clientMarkedAt.getTime()
      ) {
        skippedStaleCount += 1;
        continue;
      }
      await tx.attendanceRecord.update({
        where: { id: existing.id },
        data: {
          status: entry.status,
          notes: entry.notes ?? null,
          updatedByUserId: actorUserId,
          ...(entry.clientMutationId ? { clientMutationId: entry.clientMutationId } : {}),
          ...(clientMarkedAt ? { clientMarkedAt } : {}),
        },
      });
    } else {
      await tx.attendanceRecord.create({
        data: {
          organisationId,
          dojoId,
          sessionId,
          membershipId: entry.membershipId,
          status: entry.status,
          notes: entry.notes ?? null,
          markedByUserId: actorUserId,
          ...(entry.clientMutationId ? { clientMutationId: entry.clientMutationId } : {}),
          ...(clientMarkedAt ? { clientMarkedAt } : {}),
        },
      });
    }
    processedCount += 1;
  }

  return {
    processedCount,
    deduplicatedCount,
    skippedStaleCount,
  };
}

export async function buildDojoAttendanceDashboard(
  tx: Prisma.TransactionClient,
  dojoId: string,
  targetDateIso?: string,
  batchId?: string,
) {
  const dateStr = (targetDateIso ?? new Date().toISOString()).slice(0, 10);
  const sessionDate = new Date(`${dateStr}T00:00:00.000Z`);

  const [totalStudents, sessions] = await Promise.all([
    tx.membership.count({
      where: {
        dojoId,
        status: 'ACTIVE',
        ...(batchId ? { studentProfile: { trainingBatchId: batchId } } : {}),
      },
    }),
    tx.attendanceSession.findMany({
      where: {
        dojoId,
        sessionDate,
        ...(batchId ? { trainingBatchId: batchId } : {}),
      },
      include: {
        trainingBatch: { select: { id: true, name: true, code: true } },
        records: { select: { status: true } },
      },
      orderBy: { createdAt: 'desc' },
    }),
  ]);

  const allRecords = sessions.flatMap((s) => s.records);
  const stats = computeAttendanceStats(allRecords);

  return {
    date: dateStr,
    totalStudents,
    presentToday: stats.presentCount,
    absentToday: stats.absentCount,
    leaveToday: stats.excusedCount,
    lateToday: stats.lateCount,
    eligibleRecordsToday: stats.eligibleSessions,
    attendancePercentage: stats.attendancePercentage,
    sessionsCount: sessions.length,
    batchesSummary: sessions.map((s) => {
      const batchStats = computeAttendanceStats(s.records);
      return {
        sessionId: s.id,
        sessionTitle: s.sessionTitle,
        batchId: s.trainingBatch?.id ?? null,
        batchName: s.trainingBatch?.name ?? 'General Session',
        presentCount: batchStats.presentCount,
        absentCount: batchStats.absentCount,
        lateCount: batchStats.lateCount,
        leaveCount: batchStats.excusedCount,
        attendancePercentage: batchStats.attendancePercentage,
      };
    }),
  };
}

export async function buildDojoAttendanceReport(
  tx: Prisma.TransactionClient,
  dojoId: string,
  query: {
    period: 'DAILY' | 'WEEKLY' | 'MONTHLY';
    from?: string;
    to?: string;
    batchId?: string;
    membershipId?: string;
  },
) {
  const fromDate = query.from ? new Date(`${query.from.slice(0, 10)}T00:00:00.000Z`) : undefined;
  const toDate = query.to ? new Date(`${query.to.slice(0, 10)}T23:59:59.999Z`) : undefined;

  const records = await tx.attendanceRecord.findMany({
    where: {
      dojoId,
      ...(query.membershipId ? { membershipId: query.membershipId } : {}),
      ...(fromDate || toDate || query.batchId
        ? {
            session: {
              ...(query.batchId ? { trainingBatchId: query.batchId } : {}),
              ...(fromDate || toDate
                ? {
                    sessionDate: {
                      ...(fromDate ? { gte: fromDate } : {}),
                      ...(toDate ? { lte: toDate } : {}),
                    },
                  }
                : {}),
            },
          }
        : {}),
    },
    include: {
      session: {
        select: {
          id: true,
          sessionDate: true,
          sessionTitle: true,
          trainingBatchId: true,
          trainingBatch: { select: { id: true, name: true } },
        },
      },
      membership: {
        select: {
          id: true,
          membershipNumber: true,
          user: { select: { fullName: true } },
        },
      },
    },
    orderBy: [{ session: { sessionDate: 'desc' } }, { recordedAt: 'desc' }],
  });

  const overall = computeAttendanceStats(records);

  const periodBuckets = new Map<string, Array<{ status: string }>>();
  const batchBuckets = new Map<string, { batchName: string; records: Array<{ status: string }> }>();
  const studentBuckets = new Map<
    string,
    { membershipId: string; membershipNumber: string; studentName: string; records: Array<{ status: string }> }
  >();

  for (const r of records) {
    const iso = r.session.sessionDate.toISOString().slice(0, 10);
    let bucketKey = iso.slice(0, 7);
    if (query.period === 'DAILY') {
      bucketKey = iso;
    } else if (query.period === 'WEEKLY') {
      const dt = new Date(`${iso}T00:00:00.000Z`);
      const day = dt.getUTCDay() || 7;
      dt.setUTCDate(dt.getUTCDate() + 1 - day);
      bucketKey = `Week of ${dt.toISOString().slice(0, 10)}`;
    }
    const pArr = periodBuckets.get(bucketKey) ?? [];
    pArr.push({ status: r.status });
    periodBuckets.set(bucketKey, pArr);

    const bKey = r.session.trainingBatch?.id ?? 'GENERAL';
    const bEntry = batchBuckets.get(bKey) ?? {
      batchName: r.session.trainingBatch?.name ?? 'General / Unassigned Batch',
      records: [],
    };
    bEntry.records.push({ status: r.status });
    batchBuckets.set(bKey, bEntry);

    const sEntry = studentBuckets.get(r.membership.id) ?? {
      membershipId: r.membership.id,
      membershipNumber: r.membership.membershipNumber,
      studentName: r.membership.user.fullName,
      records: [],
    };
    sEntry.records.push({ status: r.status });
    studentBuckets.set(r.membership.id, sEntry);
  }

  const periodBreakdown = Array.from(periodBuckets.entries())
    .sort(([a], [b]) => b.localeCompare(a))
    .map(([label, recs]) => ({ label, ...computeAttendanceStats(recs) }));

  const batchBreakdown = Array.from(batchBuckets.entries()).map(([batchId, entry]) => ({
    batchId: batchId === 'GENERAL' ? null : batchId,
    batchName: entry.batchName,
    ...computeAttendanceStats(entry.records),
  }));

  const studentBreakdown = Array.from(studentBuckets.values()).map((s) => ({
    membershipId: s.membershipId,
    membershipNumber: s.membershipNumber,
    studentName: s.studentName,
    ...computeAttendanceStats(s.records),
  }));

  const csvContent = toCsv(
    ['Date', 'Session', 'Batch', 'Student ID', 'Student Name', 'Status', 'Notes'],
    records.map((r) => [
      r.session.sessionDate.toISOString().slice(0, 10),
      r.session.sessionTitle,
      r.session.trainingBatch?.name ?? 'General',
      r.membership.membershipNumber,
      r.membership.user.fullName,
      r.status,
      r.notes ?? '',
    ]),
  );

  return {
    period: query.period,
    overall,
    periodBreakdown,
    batchBreakdown,
    studentBreakdown,
    csvContent,
  };
}

export async function executeManualFeePaymentTransaction(
  tx: Prisma.TransactionClient,
  params: {
    organisationId: string;
    dojoId: string;
    dojoCode: string;
    dojoName: string;
    assessmentId: string;
    actorUserId: string;
    actorName: string;
    dto: ManualPaymentInput;
  },
) {
  const { organisationId, dojoId, dojoCode, dojoName, assessmentId, actorUserId, actorName, dto } = params;
  const existing = await tx.feeAssessment.findFirst({
    where: { id: assessmentId, dojoId },
    include: {
      feeType: { select: { name: true, code: true } },
      membership: { include: { user: { select: { fullName: true } } } },
    },
  });
  if (!existing) {
    throw new NotFoundException('Fee assessment not found in this dojo');
  }
  if (existing.status === 'PAID' || existing.status === 'WAIVED') {
    throw new ConflictException(`Assessment is already ${existing.status}`);
  }

  const duePaise = paiseFromDecimalLike(existing.amountDueInr);
  const currentReceivedPaise = paiseFromDecimalLike(existing.amountReceivedInr);
  const paymentDeltaPaise = paiseFromDecimalLike(dto.amountReceivedInr);

  if (paymentDeltaPaise < 0) {
    throw new BadRequestException('Invalid INR payment amount');
  }
  if (paymentDeltaPaise === 0 && !dto.waiveRemaining) {
    throw new BadRequestException('Payment amount must be greater than zero');
  }

  const nextReceivedPaise = currentReceivedPaise + paymentDeltaPaise;
  if (nextReceivedPaise > duePaise) {
    throw new BadRequestException('Total received cannot exceed assessed INR amount due');
  }

  let nextStatus: 'PAID' | 'PARTIAL' | 'PENDING' | 'WAIVED';
  let nextBalancePaise: number;
  if (dto.waiveRemaining) {
    nextStatus = 'WAIVED';
    nextBalancePaise = 0;
  } else if (nextReceivedPaise === duePaise) {
    nextStatus = 'PAID';
    nextBalancePaise = 0;
  } else if (nextReceivedPaise > 0) {
    nextStatus = 'PARTIAL';
    nextBalancePaise = duePaise - nextReceivedPaise;
  } else {
    nextStatus = 'PENDING';
    nextBalancePaise = duePaise;
  }

  const paymentMethod = dto.paymentMethod ?? 'CASH';
  const paymentDate = dto.paymentDate ? new Date(`${dto.paymentDate.slice(0, 10)}T00:00:00.000Z`) : new Date();
  const amountPaidStr = formatPaiseAsInr(paymentDeltaPaise);
  const nextReceivedStr = formatPaiseAsInr(nextReceivedPaise);
  const nextBalanceStr = formatPaiseAsInr(nextBalancePaise);

  const updated = await tx.feeAssessment.update({
    where: { id: existing.id },
    data: {
      amountReceivedInr: new Prisma.Decimal(nextReceivedStr),
      outstandingBalanceInr: new Prisma.Decimal(nextBalanceStr),
      status: nextStatus,
      recordedByUserId: actorUserId,
      notes: dto.notes ?? existing.notes,
    },
  });

  const payment = await tx.feePayment.create({
    data: {
      organisationId,
      dojoId,
      feeAssessmentId: existing.id,
      membershipId: existing.membershipId,
      amountPaidInr: new Prisma.Decimal(amountPaidStr),
      paymentMethod,
      paymentDate,
      referenceNote: dto.referenceNote ?? null,
      remarks: dto.notes ?? null,
      isWaiver: Boolean(dto.waiveRemaining),
      recordedByUserId: actorUserId,
    },
  });

  const receiptNumber = generateFeeReceiptNumber(dojoCode, payment.id);
  const receipt = await tx.feeReceipt.create({
    data: {
      organisationId,
      dojoId,
      feePaymentId: payment.id,
      feeAssessmentId: existing.id,
      membershipId: existing.membershipId,
      receiptNumber,
      currencyCode: 'INR',
      amountPaidInr: new Prisma.Decimal(amountPaidStr),
      balanceAfterInr: new Prisma.Decimal(nextBalanceStr),
      paymentMethod,
      paymentDate,
      issuedByUserId: actorUserId,
      snapshot: {
        studentName: existing.membership.user.fullName,
        membershipNumber: existing.membership.membershipNumber,
        dojoName,
        dojoCode,
        feeTypeName: existing.feeType.name,
        billingPeriod: existing.billingPeriod,
        totalAmountInr: formatPaiseAsInr(duePaise),
        cumulativePaidInr: nextReceivedStr,
        balanceAfterInr: nextBalanceStr,
        statusAfter: nextStatus,
        paymentMethod,
        referenceNote: dto.referenceNote ?? null,
        remarks: dto.notes ?? null,
        recordedByName: actorName,
      },
    },
  });

  return {
    id: updated.id,
    status: updated.status,
    amountDueInr: Number(updated.amountDueInr).toFixed(2),
    amountReceivedInr: Number(updated.amountReceivedInr).toFixed(2),
    outstandingBalanceInr: Number(updated.outstandingBalanceInr).toFixed(2),
    paymentId: payment.id,
    receiptId: receipt.id,
    receiptNumber: receipt.receiptNumber,
    paymentMethod,
    paymentDate: toIsoDateOnly(payment.paymentDate)!,
    deltaPaidInr: amountPaidStr,
  };
}

export function buildFullStudentDetailPayload(m: {
  id: string;
  userId: string;
  membershipNumber: string;
  status: string;
  joinedAt: Date;
  user: { id: string; fullName: string; email: string; phone: string | null; avatarUrl?: string | null };
  dojo?: { id: string; name: string; code: string; branchIdentifier?: string | null } | null;
  application?: {
    dateOfBirth: Date | null;
    guardianName: string | null;
    previousExperience: string | null;
    gender?: string | null;
    bloodGroup?: string | null;
    fatherName?: string | null;
    motherName?: string | null;
    whatsappNumber?: string | null;
    alternateNumber?: string | null;
    address?: string | null;
    profilePhotoUrl?: string | null;
  } | null;
  studentProfile?: {
    dateOfBirth: Date | null;
    gender: string | null;
    bloodGroup: string | null;
    photoUrl: string | null;
    fatherName: string | null;
    motherName: string | null;
    primaryWhatsapp: string | null;
    alternatePhone: string | null;
    residentialAddress: string | null;
    branchCode: string | null;
    assignedMasterUserId: string | null;
    assignedSeniorUserId: string | null;
    assignedMaster?: { fullName: string } | null;
    assignedSenior?: { fullName: string } | null;
    karateStyleId: string | null;
    karateStyle?: { id: string; name: string } | null;
    danKyuGrade: string | null;
    previousGradingDate: Date | null;
    nextGradingEligibleDate: Date | null;
    trainingBatchId: string | null;
    trainingBatch?: { id: string; name: string; code: string; scheduleSummary: string | null } | null;
    registrationDate: Date | null;
    emergencyContact: string | null;
    medicalNotes: string | null;
  } | null;
  currentBeltRank: {
    id: string;
    name: string;
    isDan?: boolean;
    colorHex?: string | null;
    karateStyle: { id: string; name: string };
  } | null;
  attendanceRecords: Array<{ status: string }>;
  documents?: Array<{
    id: string;
    documentType: string;
    title: string;
    fileUrl: string;
    createdAt: Date;
  }>;
  history?: Array<{
    id: string;
    previousStatus: string | null;
    newStatus: string;
    reason: string | null;
    changedAt: Date;
  }>;
  gradingRecords: Array<{
    id: string;
    gradingDate: Date;
    fromBeltRank: { name: string } | null;
    toBeltRank: { name: string };
    passed: boolean;
    remarks: string | null;
  }>;
  studentAchievements: Array<{
    id: string;
    achievement: { title: string; category: string | null };
    awardedAt: Date;
  }>;
  certificates: Array<{
    id: string;
    certificateNumber: string;
    title: string;
    issuedDate: Date;
  }>;
  feeAssessments: Array<{
    id: string;
    feeType: { name: string };
    billingPeriod: string;
    amountDueInr: unknown;
    amountReceivedInr: unknown;
    outstandingBalanceInr: unknown;
    status: string;
    dueDate: Date;
  }>;
  feePayments?: Array<{
    id: string;
    amountPaidInr: unknown;
    paymentMethod: string;
    paymentDate: Date;
    referenceNote: string | null;
    remarks: string | null;
    receipt?: { id: string; receiptNumber: string } | null;
  }>;
}) {
  const sp = m.studentProfile;
  const app = m.application;
  const dob = sp?.dateOfBirth ?? app?.dateOfBirth ?? null;
  const ageYears = calculateAgeYears(dob);
  const attStats = computeAttendanceStats(m.attendanceRecords);

  return {
    membershipId: m.id,
    userId: m.userId,
    membershipNumber: m.membershipNumber,
    status: m.status,
    fullName: m.user.fullName,
    email: m.user.email,
    phone: m.user.phone,
    dateOfBirth: toIsoDateOnly(dob),
    ageYears,
    dateOfJoining: toIsoDateOnly(m.joinedAt),
    registrationDate: toIsoDateOnly(sp?.registrationDate ?? m.joinedAt),
    gender: sp?.gender ?? app?.gender ?? null,
    bloodGroup: sp?.bloodGroup ?? app?.bloodGroup ?? null,
    photoUrl: sp?.photoUrl ?? app?.profilePhotoUrl ?? m.user.avatarUrl ?? null,
    fatherName: sp?.fatherName ?? app?.fatherName ?? app?.guardianName ?? null,
    motherName: sp?.motherName ?? app?.motherName ?? null,
    guardianName: app?.guardianName ?? sp?.fatherName ?? null,
    primaryWhatsapp: sp?.primaryWhatsapp ?? app?.whatsappNumber ?? m.user.phone ?? null,
    alternatePhone: sp?.alternatePhone ?? app?.alternateNumber ?? null,
    residentialAddress: sp?.residentialAddress ?? app?.address ?? null,
    previousExperience: app?.previousExperience ?? null,
    dojoId: m.dojo?.id ?? null,
    dojoName: m.dojo?.name ?? null,
    dojoCode: m.dojo?.code ?? null,
    branchCode: sp?.branchCode ?? m.dojo?.branchIdentifier ?? m.dojo?.code ?? null,
    assignedMasterUserId: sp?.assignedMasterUserId ?? null,
    assignedMasterName: sp?.assignedMaster?.fullName ?? null,
    assignedSeniorUserId: sp?.assignedSeniorUserId ?? null,
    assignedSeniorName: sp?.assignedSenior?.fullName ?? null,
    karateStyleId: sp?.karateStyleId ?? m.currentBeltRank?.karateStyle.id ?? null,
    karateStyleName: sp?.karateStyle?.name ?? m.currentBeltRank?.karateStyle.name ?? null,
    currentBeltRankId: m.currentBeltRank?.id ?? null,
    currentBeltName: m.currentBeltRank?.name ?? null,
    currentBeltColorHex: m.currentBeltRank?.colorHex ?? null,
    danKyuGrade: sp?.danKyuGrade ?? (m.currentBeltRank ? `${m.currentBeltRank.isDan ? 'Dan' : 'Kyu'} — ${m.currentBeltRank.name}` : null),
    previousGradingDate: toIsoDateOnly(sp?.previousGradingDate),
    nextGradingEligibleDate: toIsoDateOnly(sp?.nextGradingEligibleDate),
    trainingBatchId: sp?.trainingBatchId ?? null,
    trainingBatchName: sp?.trainingBatch?.name ?? null,
    trainingBatchSchedule: sp?.trainingBatch?.scheduleSummary ?? null,
    emergencyContact: sp?.emergencyContact ?? null,
    medicalNotes: sp?.medicalNotes ?? null,
    joinedAt: m.joinedAt.toISOString(),
    attendanceSummary: {
      totalSessions: attStats.totalSessions,
      presentCount: attStats.presentCount + attStats.lateCount,
      exactPresentCount: attStats.presentCount,
      lateCount: attStats.lateCount,
      absentCount: attStats.absentCount,
      excusedCount: attStats.excusedCount,
      eligibleSessions: attStats.eligibleSessions,
      attendancePercentage: attStats.attendancePercentage,
    },
    documents: (m.documents ?? []).map((d) => ({
      id: d.id,
      documentType: d.documentType,
      title: d.title,
      fileUrl: d.fileUrl,
      createdAt: d.createdAt.toISOString(),
    })),
    statusHistory: (m.history ?? []).map((h) => ({
      id: h.id,
      previousStatus: h.previousStatus,
      newStatus: h.newStatus,
      reason: h.reason,
      changedAt: h.changedAt.toISOString(),
    })),
    gradings: m.gradingRecords.map((g) => ({
      id: g.id,
      gradingDate: g.gradingDate.toISOString().slice(0, 10),
      fromBeltName: g.fromBeltRank?.name ?? null,
      toBeltName: g.toBeltRank.name,
      passed: g.passed,
      remarks: g.remarks,
    })),
    achievements: m.studentAchievements.map((sa) => ({
      id: sa.id,
      title: sa.achievement.title,
      category: sa.achievement.category,
      awardedAt: sa.awardedAt.toISOString(),
    })),
    certificates: m.certificates.map((c) => ({
      id: c.id,
      certificateNumber: c.certificateNumber,
      title: c.title,
      issuedDate: c.issuedDate.toISOString().slice(0, 10),
    })),
    fees: m.feeAssessments.map((f) => ({
      id: f.id,
      feeTypeName: f.feeType.name,
      billingPeriod: f.billingPeriod,
      amountDueInr: Number(f.amountDueInr).toFixed(2),
      amountReceivedInr: Number(f.amountReceivedInr).toFixed(2),
      outstandingBalanceInr: Number(f.outstandingBalanceInr).toFixed(2),
      status: f.status,
      dueDate: f.dueDate.toISOString().slice(0, 10),
    })),
    paymentHistory: (m.feePayments ?? []).map((p) => ({
      id: p.id,
      receiptId: p.receipt?.id ?? null,
      receiptNumber: p.receipt?.receiptNumber ?? null,
      amountPaidInr: Number(p.amountPaidInr).toFixed(2),
      paymentMethod: p.paymentMethod,
      paymentDate: toIsoDateOnly(p.paymentDate)!,
      referenceNote: p.referenceNote,
      remarks: p.remarks,
    })),
  };
}
