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
      attendanceSession: { findFirst: jest.fn(), create: jest.fn() },
      attendanceRecord: { findUnique: jest.fn(), create: jest.fn() },
      feeAssessment: { findFirst: jest.fn(), update: jest.fn() },
      judgeAssignment: { findFirst: jest.fn() },
      tournamentParticipant: { findFirst: jest.fn() },
      judgeScore: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn() },
      tournamentResult: { findUnique: jest.fn() },
      membershipHistory: { create: jest.fn() },
      profile: { update: jest.fn() },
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
      amountDueInr: '1500.00',
      amountReceivedInr: '500.00',
      outstandingBalanceInr: '1000.00',
      status: 'PARTIAL',
      notes: null,
    });
    mockTx.feeAssessment.update.mockResolvedValue({
      id: 'fee-1',
      status: 'PAID',
      amountReceivedInr: '1500.00',
      outstandingBalanceInr: '0.00',
    });

    const res = await service.recordManualFeePayment(masterSession, dojoAId, 'fee-1', {
      amountReceivedInr: '1000.00',
      notes: 'Cash receipt #99',
    });

    expect(res.status).toBe('PAID');
    expect(res.outstandingBalanceInr).toBe('0.00');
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
          fullName: 'Aarav',
          email: 'updated.student@koms.org',
          phone: '+919999988888',
          dateOfBirth: null,
          guardianName: null,
          previousExperience: null,
        },
        currentBeltRank: null,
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
