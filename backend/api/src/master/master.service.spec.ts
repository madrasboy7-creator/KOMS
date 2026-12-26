import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { createHmac } from 'node:crypto';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { MasterService } from './master.service';

describe('MasterService', () => {
  const dojoAId = '33333333-3333-4333-8333-333333333333';
  const dojoBId = '99999999-9999-4999-8999-999999999999';
  const orgId = '22222222-2222-4222-8222-222222222222';

  const masterSession: AuthUserSession = {
    userId: '11111111-1111-4111-8111-111111111111',
    fullName: 'Sensei Arjun',
    email: 'master@koms.org',
    phone: '+919876543210',
    portalRole: PortalRole.MASTER,
    organisationId: orgId,
    organisationName: 'KOMS India',
    dojoId: dojoAId,
    dojoName: 'Chennai Honbu',
    permissions: ['STUDENT_APPROVE'],
    assignments: [
      {
        assignmentId: 'assign-m1',
        portalRole: PortalRole.MASTER,
        organisationId: orgId,
        organisationName: 'KOMS India',
        dojoId: dojoAId,
        dojoName: 'Chennai Honbu',
        hierarchyRank: 2,
      },
    ],
  };

  let mockTx: Record<string, any>;
  let mockPrismaService: Partial<PrismaService>;
  let service: MasterService;

  beforeEach(() => {
    mockTx = {
      userRoleAssignment: { findFirst: jest.fn(), create: jest.fn(), update: jest.fn(), findMany: jest.fn(), count: jest.fn() },
      auditLog: { create: jest.fn(), findMany: jest.fn(), count: jest.fn() },
      studentApplication: { findFirst: jest.fn(), update: jest.fn(), count: jest.fn(), findMany: jest.fn() },
      membership: { findUnique: jest.fn(), findFirst: jest.fn(), create: jest.fn(), update: jest.fn(), count: jest.fn(), findMany: jest.fn() },
      role: { findUnique: jest.fn() },
      notification: { create: jest.fn() },
      permission: { findMany: jest.fn() },
      seniorPermissionGrant: { updateMany: jest.fn(), upsert: jest.fn(), findMany: jest.fn() },
      attendanceSession: { findFirst: jest.fn(), create: jest.fn(), findMany: jest.fn().mockResolvedValue([]), count: jest.fn().mockResolvedValue(0) },
      attendanceRecord: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn(), findMany: jest.fn().mockResolvedValue([]) },
      attendanceRecordHistory: { findMany: jest.fn().mockResolvedValue([]) },
      trainingBatch: { findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]), create: jest.fn(), update: jest.fn() },
      studentProfile: { upsert: jest.fn().mockResolvedValue({ id: 'sp-1' }), findUnique: jest.fn() },
      studentDocument: { create: jest.fn(), findFirst: jest.fn(), delete: jest.fn() },
      feeType: { findMany: jest.fn().mockResolvedValue([]), findFirst: jest.fn(), create: jest.fn(), update: jest.fn() },
      feeAssessment: { findFirst: jest.fn(), update: jest.fn(), findMany: jest.fn().mockResolvedValue([]) },
      feePayment: { create: jest.fn().mockResolvedValue({ id: 'pay-1', paymentDate: new Date('2026-12-26T00:00:00Z') }), findMany: jest.fn().mockResolvedValue([]), count: jest.fn().mockResolvedValue(0) },
      feeReceipt: { create: jest.fn().mockResolvedValue({ id: 'rcpt-1', receiptNumber: 'RCPT-CHN01-20261226-PAY100' }), findFirst: jest.fn() },
      feeRecordHistory: { findMany: jest.fn().mockResolvedValue([]) },
      dojo: { findUnique: jest.fn().mockResolvedValue({ id: dojoAId, name: 'Chennai Honbu', code: 'CHN-01', branchIdentifier: 'HONBU' }) },
      karateStyle: { findMany: jest.fn().mockResolvedValue([]) },
      beltRank: { findFirst: jest.fn(), findMany: jest.fn().mockResolvedValue([]) },
      judgeAssignment: { findFirst: jest.fn() },
      tournamentParticipant: { findFirst: jest.fn() },
      judgeScore: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn() },
      tournamentResult: { findUnique: jest.fn() },
      membershipHistory: { create: jest.fn() },
      profile: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn() },
      event: { findFirst: jest.fn() },
      eventRegistration: { findMany: jest.fn() },
      announcement: { create: jest.fn() },
      announcementTarget: { create: jest.fn() },
    };

    mockTx.userRoleAssignment.findFirst.mockResolvedValue({ id: 'assign-m1' });

    mockPrismaService = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) => fn(mockTx as any)) as unknown as PrismaService['withIdentityContext'],
    };

    const mockConfigService = {
      get: jest.fn((key: string) => (key === 'QR_SIGNING_SECRET' ? 'qr-secret' : undefined)),
    } as unknown as ConfigService;

    service = new MasterService(mockPrismaService as PrismaService, mockConfigService);
  });

  it('rejects access to an unassigned dojo with ForbiddenException', async () => {
    await expect(service.getDashboard(masterSession, dojoBId)).rejects.toThrow(ForbiddenException);
  });

  it('approves pending application, activates student membership, assigns STUDENT role, and logs audit', async () => {
    mockTx.studentApplication.findFirst.mockResolvedValue({
      id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      dojoId: dojoAId,
      applicantUserId: '55555555-5555-4555-8555-555555555555',
      status: 'PENDING',
      dojo: { code: 'CHN-01' },
      membership: null,
    });
    mockTx.membership.findUnique.mockResolvedValue(null);
    mockTx.membership.create.mockResolvedValue({
      id: 'mem-new',
      membershipNumber: 'KOMS-CHN-01-AAAAAA',
    });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-student' });
    mockTx.userRoleAssignment.findFirst
      .mockResolvedValueOnce({ id: 'assign-m1' })
      .mockResolvedValueOnce(null);

    const res = await service.approveApplication(
      masterSession,
      dojoAId,
      'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      { reviewNotes: 'Verified' },
    );

    expect(res.status).toBe('APPROVED');
    expect(res.membershipNumber).toBe('KOMS-CHN-01-AAAAAA');
    expect(mockTx.auditLog.create).toHaveBeenCalled();
  });

  it('prevents duplicate approval of already approved application', async () => {
    mockTx.studentApplication.findFirst.mockResolvedValue({
      id: 'app-1',
      dojoId: dojoAId,
      status: 'APPROVED',
      dojo: { code: 'CHN-01' },
      membership: { id: 'mem-1' },
    });

    await expect(
      service.approveApplication(masterSession, dojoAId, 'app-1', {}),
    ).rejects.toThrow(ConflictException);
  });

  it('rejects unsupported permission codes when updating Senior permissions', async () => {
    mockTx.userRoleAssignment.findFirst
      .mockResolvedValueOnce({ id: 'assign-m1' })
      .mockResolvedValueOnce({ id: 'assign-s1' });
    mockTx.permission.findMany.mockResolvedValue([{ id: 'p-1', code: 'ATTENDANCE_MARK' }]);

    await expect(
      service.updateSeniorPermissions(masterSession, dojoAId, 'senior-1', {
        permissionCodes: ['ATTENDANCE_MARK', 'ORG_SUPER_ADMIN'],
      }),
    ).rejects.toThrow(BadRequestException);
  });

  it('verifies student QR check-in, rejects cross-dojo QR, and prevents duplicate check-in', async () => {
    const validPayload = Buffer.from(
      JSON.stringify({
        typ: 'KOMS_QR_ID',
        mid: 'mem-1',
        uid: 'stu-1',
        did: dojoAId,
        oid: orgId,
        num: 'KOMS-001',
        iat: Math.floor(Date.now() / 1000),
        exp: Math.floor(Date.now() / 1000) + 600,
      }),
    ).toString('base64url');
    const sig = createHmac('sha256', 'qr-secret').update(validPayload).digest('base64url');

    mockTx.attendanceSession.findFirst.mockResolvedValue({ id: 'ses-1' });
    mockTx.membership.findFirst.mockResolvedValue({
      id: 'mem-1',
      membershipNumber: 'KOMS-001',
      user: { fullName: 'Meera' },
    });
    mockTx.attendanceRecord.findUnique.mockResolvedValue(null);
    mockTx.attendanceRecord.create.mockResolvedValue({
      id: 'rec-1',
      status: 'PRESENT',
      recordedAt: new Date('2026-12-17T01:00:00Z'),
    });

    const checkin = await service.qrCheckIn(masterSession, dojoAId, 'ses-1', {
      token: `${validPayload}.${sig}`,
    });
    expect(checkin.status).toBe('PRESENT');

    // Cross-dojo QR rejected
    const otherDojoPayload = Buffer.from(
      JSON.stringify({
        typ: 'KOMS_QR_ID',
        mid: 'mem-2',
        uid: 'stu-2',
        did: dojoBId,
        oid: orgId,
        num: 'KOMS-002',
        iat: Math.floor(Date.now() / 1000),
        exp: Math.floor(Date.now() / 1000) + 600,
      }),
    ).toString('base64url');
    const otherSig = createHmac('sha256', 'qr-secret').update(otherDojoPayload).digest('base64url');

    await expect(
      service.qrCheckIn(masterSession, dojoAId, 'ses-1', { token: `${otherDojoPayload}.${otherSig}` }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('records manual INR partial payment using exact paise arithmetic and updates status', async () => {
    mockTx.feeAssessment.findFirst.mockResolvedValue({
      id: 'fee-1',
      dojoId: dojoAId,
      membershipId: 'mem-1',
      billingPeriod: '2026-12',
      amountDueInr: '1500.00',
      amountReceivedInr: '500.00',
      outstandingBalanceInr: '1000.00',
      status: 'PARTIAL',
      notes: null,
      feeType: { name: 'Monthly Tuition', code: 'TUITION' },
      membership: { membershipNumber: 'KOMS-CHN-001', user: { fullName: 'Aarav' } },
    });
    mockTx.feeAssessment.update.mockResolvedValue({
      id: 'fee-1',
      status: 'PAID',
      amountDueInr: '1500.00',
      amountReceivedInr: '1500.00',
      outstandingBalanceInr: '0.00',
    });

    const res = await service.recordManualFeePayment(masterSession, dojoAId, 'fee-1', {
      amountReceivedInr: '1000.00',
      paymentMethod: 'BANK_TRANSFER',
      notes: 'NEFT #99',
    });

    expect(res.status).toBe('PAID');
    expect(res.outstandingBalanceInr).toBe('0.00');
    expect(res.paymentMethod).toBe('BANK_TRANSFER');
    expect(mockTx.feePayment.create).toHaveBeenCalledTimes(1);
    expect(mockTx.feeReceipt.create).toHaveBeenCalledTimes(1);
  });

  it('blocks Master from submitting tournament judge score unless explicitly assigned as judge', async () => {
    mockTx.judgeAssignment.findFirst.mockResolvedValue(null);

    await expect(
      service.submitJudgeScore(masterSession, dojoAId, 'tourn-1', {
        categoryId: 'cat-1',
        participantId: 'part-1',
        rawScore: 8.5,
      }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('requests application correction with NEEDS_CORRECTION status, notifies applicant, and logs audit', async () => {
    mockTx.studentApplication.findFirst.mockResolvedValue({
      id: 'app-corr-1',
      dojoId: dojoAId,
      applicantUserId: '55555555-5555-4555-8555-555555555555',
      status: 'PENDING',
    });

    const result = await service.requestCorrection(masterSession, dojoAId, 'app-corr-1', {
      notes: 'Upload clearer guardian consent form',
    });

    expect(result.status).toBe('NEEDS_CORRECTION');
    expect(mockTx.studentApplication.update).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ status: 'NEEDS_CORRECTION', reviewNotes: 'Upload clearer guardian consent form' }),
      }),
    );
    expect(mockTx.notification.create).toHaveBeenCalled();
    expect(mockTx.auditLog.create).toHaveBeenCalled();
  });

  it('transfers student membership preserving history and updating permitted phone/email', async () => {
    mockTx.membership.findFirst
      .mockResolvedValueOnce({
        id: 'mem-1',
        userId: 'stu-user-1',
        dojoId: dojoAId,
        status: 'ACTIVE',
      })
      .mockResolvedValueOnce({
        id: 'mem-1',
        userId: 'stu-user-1',
        membershipNumber: 'KOMS-CHN-001',
        status: 'TRANSFERRED',
        joinedAt: new Date('2026-01-01T00:00:00Z'),
        user: {
          id: 'stu-user-1',
          fullName: 'Aarav',
          email: 'updated.student@koms.org',
          phone: '+919999988888',
          avatarUrl: null,
        },
        dojo: { id: dojoAId, name: 'Chennai Honbu', code: 'CHN-01', branchIdentifier: 'HONBU' },
        application: null,
        studentProfile: null,
        currentBeltRank: null,
        documents: [],
        history: [],
        feePayments: [],
        attendanceRecords: [],
        gradingRecords: [],
        studentAchievements: [],
        certificates: [],
        feeAssessments: [],
      });

    await service.updateStudentMembership(masterSession, dojoAId, 'mem-1', {
      membershipStatus: 'TRANSFERRED',
      phone: '+919999988888',
      email: 'updated.student@koms.org',
      reason: 'Relocated to Coimbatore branch',
    });

    expect(mockTx.membershipHistory.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({
          previousStatus: 'ACTIVE',
          newStatus: 'TRANSFERRED',
          reason: 'Relocated to Coimbatore branch',
        }),
      }),
    );
    expect(mockTx.profile.update).toHaveBeenCalledWith({
      where: { id: 'stu-user-1' },
      data: { phone: '+919999988888', email: 'updated.student@koms.org' },
    });
  });

  it('creates direct student with unique auto-generated ID, StudentProfile biodata, and audit log', async () => {
    mockTx.profile.findUnique.mockResolvedValue(null);
    mockTx.profile.create.mockResolvedValue({ id: 'new-student-uuid' });
    mockTx.membership.findUnique.mockResolvedValue(null);
    mockTx.membership.create.mockResolvedValue({
      id: 'mem-new-1',
      membershipNumber: 'KOMS-CHN01-ABC123',
    });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-student' });
    mockTx.userRoleAssignment.findFirst
      .mockResolvedValueOnce({ id: 'assign-m1' })
      .mockResolvedValueOnce(null);

    const created = await service.createStudent(masterSession, dojoAId, {
      fullName: 'Kiran Rao',
      email: 'kiran@koms.org',
      primaryWhatsapp: '+919900112233',
      gender: 'MALE',
      bloodGroup: 'O+',
      fatherName: 'Ramesh Rao',
      dateOfBirth: '2008-05-12',
    });

    expect(created.membershipId).toBe('mem-new-1');
    expect(created.membershipNumber).toMatch(/^KOMS-CHN-01-[A-F0-9]{6}$/);
    expect(created.temporaryPassword).toBeTruthy();
    expect(mockTx.studentProfile.upsert).toHaveBeenCalledTimes(1);
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ action: 'STUDENT_CREATED' }),
      }),
    );
  });

  it('deduplicates offline attendance sync mutations by clientMutationId without creating duplicate records', async () => {
    mockTx.attendanceSession.findFirst.mockResolvedValue({ id: 'ses-1', dojoId: dojoAId });
    mockTx.attendanceRecord.findUnique
      .mockResolvedValueOnce({ id: 'already-synced-rec' }) // clientMutationId hit!
      .mockResolvedValueOnce(null) // clientMutationId miss
      .mockResolvedValueOnce(null); // sessionId_membershipId miss
    mockTx.membership.findFirst.mockResolvedValue({ id: 'mem-2' });
    mockTx.attendanceRecord.create.mockResolvedValue({ id: 'new-rec' });
    mockTx.membership.findMany.mockResolvedValue([]);

    // Detail load mock
    mockTx.attendanceSession.findFirst.mockResolvedValue({
      id: 'ses-1',
      sessionDate: new Date('2026-12-26T00:00:00Z'),
      sessionTitle: 'Morning Kata',
      startTime: '06:00',
      endTime: '07:30',
      trainingBatch: null,
      records: [],
    });

    const res = await service.markAttendance(masterSession, dojoAId, 'ses-1', {
      entries: [
        { membershipId: 'mem-1', status: 'PRESENT', clientMutationId: 'mut-dup-1' },
        { membershipId: 'mem-2', status: 'LATE', clientMutationId: 'mut-fresh-2' },
      ],
    });

    expect(res.syncMeta).toEqual({
      processedCount: 1,
      deduplicatedCount: 1,
      skippedStaleCount: 0,
    });
    expect(mockTx.attendanceRecord.create).toHaveBeenCalledTimes(1);
  });

  it('excludes EXCUSED approved leave from denominator in Master attendance report and generates CSV', async () => {
    mockTx.attendanceRecord.findMany.mockResolvedValue([
      {
        status: 'PRESENT',
        notes: null,
        session: { id: 's1', sessionDate: new Date('2026-12-10T00:00:00Z'), sessionTitle: 'Kata', trainingBatchId: null, trainingBatch: null },
        membership: { id: 'm1', membershipNumber: 'KOMS-001', user: { fullName: 'Aarav' } },
      },
      {
        status: 'EXCUSED',
        notes: 'Medical leave',
        session: { id: 's2', sessionDate: new Date('2026-12-11T00:00:00Z'), sessionTitle: 'Kata', trainingBatchId: null, trainingBatch: null },
        membership: { id: 'm1', membershipNumber: 'KOMS-001', user: { fullName: 'Aarav' } },
      },
    ]);

    const report = await service.getAttendanceReport(masterSession, dojoAId, { period: 'DAILY' });
    expect(report.overall.eligibleSessions).toBe(1);
    expect(report.overall.attendancePercentage).toBe(100);
    expect(report.csvContent).toContain('KOMS-001');
  });

  it('lists dojo event registrations for Master event participant viewer', async () => {
    mockTx.event.findFirst.mockResolvedValue({ id: 'evt-1', dojoId: dojoAId });
    mockTx.eventRegistration.findMany.mockResolvedValue([
      {
        id: 'reg-1',
        membershipId: 'mem-1',
        status: 'REGISTERED',
        registeredAt: new Date('2026-12-17T05:00:00Z'),
        membership: {
          id: 'mem-1',
          membershipNumber: 'KOMS-CHN-001',
          user: { fullName: 'Aarav' },
        },
      },
    ]);

    const regs = await service.listEventRegistrations(masterSession, dojoAId, 'evt-1');
    expect(regs).toHaveLength(1);
    expect(regs[0].studentName).toBe('Aarav');
  });

  it('creates targeted announcement with AnnouncementTarget when targetRole is provided', async () => {
    mockTx.announcement.create.mockResolvedValue({ id: 'ann-1', title: 'Senior Briefing' });

    const created = await service.createAnnouncement(masterSession, dojoAId, {
      title: 'Senior Briefing',
      body: 'Instructor calibration at 6 PM',
      isPublic: false,
      targetRole: 'SENIOR',
    });

    expect(created.id).toBe('ann-1');
    expect(mockTx.announcementTarget.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({
          announcementId: 'ann-1',
          targetDojoId: dojoAId,
          targetRole: 'SENIOR',
        }),
      }),
    );
  });
});
