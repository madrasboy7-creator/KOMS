import { ConflictException, ForbiddenException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { createHmac } from 'node:crypto';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { SENIOR_PERMISSIONS } from './senior.permissions';
import { SeniorService } from './senior.service';

describe('SeniorService', () => {
  const dojoAId = '33333333-3333-4333-8333-333333333333';
  const dojoBId = '99999999-9999-4999-8999-999999999999';
  const orgId = '22222222-2222-4222-8222-222222222222';

  const seniorSession: AuthUserSession = {
    userId: '22222222-1111-4111-8111-111111111111',
    fullName: 'Senpai Vikram',
    email: 'senior@koms.org',
    phone: '+919876540000',
    portalRole: PortalRole.SENIOR,
    organisationId: orgId,
    organisationName: 'KOMS India',
    dojoId: dojoAId,
    dojoName: 'Chennai Honbu',
    permissions: [],
    assignments: [
      {
        assignmentId: 'assign-s1',
        portalRole: PortalRole.SENIOR,
        organisationId: orgId,
        organisationName: 'KOMS India',
        dojoId: dojoAId,
        dojoName: 'Chennai Honbu',
        hierarchyRank: 3,
      },
    ],
  };

  let mockTx: Record<string, any>;
  let service: SeniorService;

  beforeEach(() => {
    mockTx = {
      userRoleAssignment: { findFirst: jest.fn().mockResolvedValue({ id: 'assign-s1' }), create: jest.fn() },
      seniorPermissionGrant: { findMany: jest.fn().mockResolvedValue([]) },
      auditLog: { create: jest.fn() },
      dojo: {
        findUnique: jest.fn().mockResolvedValue({
          id: dojoAId,
          organisationId: orgId,
          name: 'Chennai Honbu',
          code: 'CHN-01',
          address: '12 Honbu Rd',
          city: 'Chennai',
          state: 'TN',
          country: 'India',
          organisation: { name: 'KOMS India' },
          settings: null,
        }),
      },
      trainingBatch: { findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]) },
      studentProfile: { upsert: jest.fn().mockResolvedValue({ id: 'sp-1' }) },
      profile: { update: jest.fn() },
      feePayment: { create: jest.fn().mockResolvedValue({ id: 'pay-s1', paymentDate: new Date('2026-12-26T00:00:00Z') }), findMany: jest.fn().mockResolvedValue([]), count: jest.fn().mockResolvedValue(0) },
      feeReceipt: { create: jest.fn().mockResolvedValue({ id: 'rcpt-s1', receiptNumber: 'RCPT-CHN01-20261226-PAYS1' }), findFirst: jest.fn() },
      studentApplication: { count: jest.fn().mockResolvedValue(2), findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]), update: jest.fn() },
      membership: { count: jest.fn().mockResolvedValue(15), findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]), create: jest.fn(), update: jest.fn() },
      attendanceSession: { count: jest.fn().mockResolvedValue(1), findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]), create: jest.fn() },
      attendanceRecord: { findUnique: jest.fn(), create: jest.fn(), upsert: jest.fn() },
      feeType: { findMany: jest.fn().mockResolvedValue([]) },
      feeAssessment: { count: jest.fn().mockResolvedValue(4), findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]), update: jest.fn() },
      feeRecordHistory: { create: jest.fn() },
      beltRank: { findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]) },
      gradingRecord: { findMany: jest.fn().mockResolvedValue([]), create: jest.fn() },
      event: { findMany: jest.fn().mockResolvedValue([]), findFirst: jest.fn(), create: jest.fn(), update: jest.fn() },
      eventRegistration: { findMany: jest.fn().mockResolvedValue([]) },
      tournament: { findMany: jest.fn().mockResolvedValue([]), findFirst: jest.fn() },
      judgeAssignment: { findFirst: jest.fn() },
      tournamentParticipant: { findFirst: jest.fn() },
      judgeScore: { findUnique: jest.fn(), create: jest.fn() },
      tournamentResult: { findUnique: jest.fn() },
      announcement: { findMany: jest.fn().mockResolvedValue([]), create: jest.fn() },
      announcementTarget: { create: jest.fn() },
      role: { findUnique: jest.fn() },
      notification: { create: jest.fn() },
    };

    const mockPrismaService = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) =>
        fn(mockTx as any),
      ) as unknown as PrismaService['withIdentityContext'],
    };

    const mockConfigService = {
      get: jest.fn((key: string) => (key === 'QR_SIGNING_SECRET' ? 'qr-secret' : undefined)),
    } as unknown as ConfigService;

    service = new SeniorService(mockPrismaService as unknown as PrismaService, mockConfigService);
  });

  it('enforces zero automatic privileges across ALL 13 permissions until explicitly granted', async () => {
    const dashboard = await service.getDashboard(seniorSession);
    expect(dashboard.grantedPermissions).toEqual([]);

    await expect(service.listApplications(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
    await expect(service.approveApplication(seniorSession, 'app-1', {})).rejects.toThrow(ForbiddenException);
    await expect(service.listStudents(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
    await expect(service.listAttendanceSessions(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
    await expect(service.createAttendanceSession(seniorSession, { sessionTitle: 'Kata', sessionDate: '2026-12-18' })).rejects.toThrow(ForbiddenException);
    await expect(service.listFeeAssessments(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
    await expect(service.recordManualFeePayment(seniorSession, 'fee-1', { amountReceivedInr: '100.00' })).rejects.toThrow(ForbiddenException);
    await expect(service.listGradings(seniorSession)).rejects.toThrow(ForbiddenException);
    await expect(service.recordGrading(seniorSession, { membershipId: 'm1', toBeltRankId: 'b1', gradingDate: '2026-12-18', passed: true })).rejects.toThrow(ForbiddenException);
    await expect(service.listEvents(seniorSession)).rejects.toThrow(ForbiddenException);
    await expect(service.listTournaments(seniorSession)).rejects.toThrow(ForbiddenException);
    await expect(service.listAnnouncements(seniorSession)).rejects.toThrow(ForbiddenException);
    await expect(service.getDojoSettings(seniorSession)).rejects.toThrow(ForbiddenException);
  });

  it('rejects access to an unassigned dojo even if requested via dojoId scope', async () => {
    await expect(service.getDashboard(seniorSession, dojoBId)).rejects.toThrow(ForbiddenException);
  });

  it('reflects immediate permission revocation on subsequent requests without restart', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: SENIOR_PERMISSIONS.STUDENT_VIEW } }]);
    const allowed = await service.listStudents(seniorSession, { page: 1, limit: 20 });
    expect(allowed.items).toEqual([]);

    // Master revokes STUDENT_VIEW
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([]);
    await expect(service.listStudents(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
  });

  it('allows QR check-in only when ATTENDANCE_MARK is explicitly granted and blocks cross-dojo tokens', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: SENIOR_PERMISSIONS.ATTENDANCE_MARK } }]);
    mockTx.attendanceSession.findFirst.mockResolvedValue({ id: 'ses-1', dojoId: dojoAId });
    mockTx.membership.findFirst.mockResolvedValue({
      id: 'mem-1',
      dojoId: dojoAId,
      membershipNumber: 'KOMS-001',
      status: 'ACTIVE',
      user: { fullName: 'Karthik' },
    });
    mockTx.attendanceRecord.findUnique.mockResolvedValue(null);
    mockTx.attendanceRecord.create.mockResolvedValue({
      id: 'rec-1',
      status: 'PRESENT',
      recordedAt: new Date('2026-12-18T05:00:00Z'),
    });

    const payload = Buffer.from(
      JSON.stringify({
        typ: 'KOMS_QR_V1',
        mid: 'mem-1',
        uid: 'stu-1',
        did: dojoAId,
        oid: orgId,
        num: 'KOMS-001',
        iat: Math.floor(Date.now() / 1000),
        exp: Math.floor(Date.now() / 1000) + 600,
      }),
    ).toString('base64url');
    const sig = createHmac('sha256', 'qr-secret').update(payload).digest('base64url');

    const ok = await service.qrCheckIn(seniorSession, 'ses-1', { token: `${payload}.${sig}` });
    expect(ok.status).toBe('PRESENT');
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ actorRole: 'SENIOR', action: 'SENIOR_QR_CHECKIN_RECORDED' }),
      }),
    );

    const otherPayload = Buffer.from(
      JSON.stringify({
        typ: 'KOMS_QR_V1',
        mid: 'mem-2',
        uid: 'stu-2',
        did: dojoBId,
        oid: orgId,
        num: 'KOMS-002',
        iat: Math.floor(Date.now() / 1000),
        exp: Math.floor(Date.now() / 1000) + 600,
      }),
    ).toString('base64url');
    const otherSig = createHmac('sha256', 'qr-secret').update(otherPayload).digest('base64url');

    await expect(
      service.qrCheckIn(seniorSession, 'ses-1', { token: `${otherPayload}.${otherSig}` }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('supports STUDENT_APPROVE rejection and blocks double-approval/rejection conflicts', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: SENIOR_PERMISSIONS.STUDENT_APPROVE } }]);
    mockTx.studentApplication.findFirst.mockResolvedValue({
      id: 'app-1',
      dojoId: dojoAId,
      applicantUserId: 'stu-pending-1',
      status: 'PENDING',
    });

    const rejected = await service.rejectApplication(seniorSession, 'app-1', { reason: 'Incomplete medical release' });
    expect(rejected.status).toBe('REJECTED');
    expect(mockTx.notification.create).toHaveBeenCalled();
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ actorRole: 'SENIOR', action: 'SENIOR_APPLICATION_REJECTED' }),
      }),
    );

    mockTx.studentApplication.findFirst.mockResolvedValue({ id: 'app-1', dojoId: dojoAId, status: 'APPROVED', membership: { id: 'm1' } });
    await expect(service.approveApplication(seniorSession, 'app-1', {})).rejects.toThrow(ConflictException);
  });

  it('supports EVENT_MANAGE event creation and visibility updates with audit logs', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: SENIOR_PERMISSIONS.EVENT_MANAGE } }]);
    mockTx.event.create.mockResolvedValue({
      id: 'ev-1',
      title: 'Kata Clinic',
      description: null,
      eventType: 'SEMINAR',
      location: 'Honbu Mat A',
      startsAt: new Date('2026-12-25T09:00:00Z'),
      endsAt: new Date('2026-12-25T12:00:00Z'),
      isPublic: true,
      maxParticipants: 40,
    });

    const created = await service.createEvent(seniorSession, {
      title: 'Kata Clinic',
      eventType: 'SEMINAR',
      location: 'Honbu Mat A',
      startsAt: '2026-12-25T09:00:00Z',
      endsAt: '2026-12-25T12:00:00Z',
      isPublic: true,
      maxParticipants: 40,
    });
    expect(created.id).toBe('ev-1');
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ actorRole: 'SENIOR', action: 'SENIOR_EVENT_CREATED' }),
      }),
    );
  });

  it('enforces TOURNAMENT_SCORE + explicit judge slot + rejects duplicate judge submissions', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: SENIOR_PERMISSIONS.TOURNAMENT_SCORE } }]);
    mockTx.judgeAssignment.findFirst.mockResolvedValue(null);

    await expect(
      service.submitJudgeScore(seniorSession, 'tourn-1', {
        categoryId: 'cat-1',
        participantId: 'part-1',
        rawScore: 9.2,
      }),
    ).rejects.toThrow(ForbiddenException);

    mockTx.judgeAssignment.findFirst.mockResolvedValue({ id: 'ja-1', judgeSlot: 3 });
    mockTx.tournamentParticipant.findFirst.mockResolvedValue({ id: 'part-1' });
    mockTx.judgeScore.findUnique.mockResolvedValue(null);
    mockTx.judgeScore.create.mockResolvedValue({ id: 'js-1', rawScore: '9.20' });
    mockTx.tournamentResult.findUnique.mockResolvedValue(null);

    const scored = await service.submitJudgeScore(seniorSession, 'tourn-1', {
      categoryId: 'cat-1',
      participantId: 'part-1',
      rawScore: 9.2,
    });
    expect(scored.rawScore).toBe('9.20');

    // Duplicate score by same assigned judge rejected with 409 Conflict
    mockTx.judgeScore.findUnique.mockResolvedValue({ id: 'js-1' });
    await expect(
      service.submitJudgeScore(seniorSession, 'tourn-1', {
        categoryId: 'cat-1',
        participantId: 'part-1',
        rawScore: 9.4,
      }),
    ).rejects.toThrow(ConflictException);
  });

  it('allows GRADING_VIEW, GRADING_RECORD, ANNOUNCEMENT_PUBLISH, and DOJO_SETTINGS_VIEW when granted', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([
      { permission: { code: SENIOR_PERMISSIONS.GRADING_VIEW } },
      { permission: { code: SENIOR_PERMISSIONS.GRADING_RECORD } },
      { permission: { code: SENIOR_PERMISSIONS.ANNOUNCEMENT_PUBLISH } },
      { permission: { code: SENIOR_PERMISSIONS.DOJO_SETTINGS_VIEW } },
    ]);

    const gradings = await service.listGradings(seniorSession);
    expect(gradings.history).toEqual([]);

    mockTx.membership.findFirst.mockResolvedValue({ id: 'm1', currentBeltRankId: 'b0' });
    mockTx.beltRank.findFirst.mockResolvedValue({ id: 'b1' });
    mockTx.gradingRecord.create.mockResolvedValue({ id: 'g1', passed: true });
    const recorded = await service.recordGrading(seniorSession, {
      membershipId: 'm1',
      toBeltRankId: 'b1',
      gradingDate: '2026-12-18',
      passed: true,
    });
    expect(recorded.passed).toBe(true);

    mockTx.announcement.create.mockResolvedValue({ id: 'ann-1', title: 'Exam Schedule' });
    const ann = await service.createAnnouncement(seniorSession, { title: 'Exam Schedule', body: 'Sunday 8 AM', isPublic: false, targetRole: 'STUDENT' });
    expect(ann.id).toBe('ann-1');

    const settings = await service.getDojoSettings(seniorSession);
    expect(settings.currencyCode).toBe('INR');
  });

  it('records manual INR payment cleanly when FEE_RECORD permission is granted and logs SENIOR audit', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: SENIOR_PERMISSIONS.FEE_RECORD } }]);
    mockTx.feeAssessment.findFirst.mockResolvedValue({
      id: 'fee-1',
      dojoId: dojoAId,
      membershipId: 'mem-1',
      billingPeriod: '2026-12',
      amountDueInr: '2000.00',
      amountReceivedInr: '500.00',
      outstandingBalanceInr: '1500.00',
      status: 'PARTIAL',
      notes: null,
      feeType: { name: 'Monthly Tuition', code: 'TUITION' },
      membership: { membershipNumber: 'KOMS-001', user: { fullName: 'Karthik' } },
    });
    mockTx.feeAssessment.update.mockResolvedValue({
      id: 'fee-1',
      status: 'PARTIAL',
      amountDueInr: '2000.00',
      amountReceivedInr: '1250.00',
      outstandingBalanceInr: '750.00',
    });

    const updated = await service.recordManualFeePayment(seniorSession, 'fee-1', {
      amountReceivedInr: '750.00',
      paymentMethod: 'CASH',
      notes: 'Manual installment #2',
    });
    expect(updated.outstandingBalanceInr).toBe('750.00');
    expect(mockTx.feePayment.create).toHaveBeenCalledTimes(1);
    expect(mockTx.feeReceipt.create).toHaveBeenCalledTimes(1);
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ actorRole: 'SENIOR', action: 'SENIOR_FEE_PAYMENT_RECORDED' }),
      }),
    );
  });

  it('prevents overwriting existing attendance records without explicit ATTENDANCE_EDIT permission', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([
      { permission: { code: SENIOR_PERMISSIONS.ATTENDANCE_MARK } },
    ]);
    mockTx.attendanceSession.findFirst.mockResolvedValue({ id: 'ses-1', dojoId: dojoAId });
    mockTx.membership.findFirst.mockResolvedValue({ id: 'mem-1' });
    mockTx.attendanceRecord.findUnique.mockResolvedValue({
      id: 'rec-1',
      status: 'ABSENT',
      updatedAt: new Date('2026-12-26T00:00:00Z'),
    });

    await expect(
      service.markAttendance(seniorSession, 'ses-1', {
        entries: [{ membershipId: 'mem-1', status: 'PRESENT' }],
      }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('enforces zero default privileges on STUDENT_EDIT, FEE_CONFIG, and REPORT_VIEW until granted', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([]);
    await expect(
      service.updateStudentProfile(seniorSession, 'mem-1', { bloodGroup: 'B+' }),
    ).rejects.toThrow(ForbiddenException);
    await expect(
      service.createFeeType(seniorSession, { name: 'Tournament', code: 'TOURN', defaultAmountInr: '500.00', billingCycle: 'ONE_TIME' }),
    ).rejects.toThrow(ForbiddenException);
    await expect(
      service.getAttendanceReport(seniorSession, { period: 'MONTHLY' }),
    ).rejects.toThrow(ForbiddenException);
  });
});
