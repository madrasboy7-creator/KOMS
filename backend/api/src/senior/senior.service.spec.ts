import { ForbiddenException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { createHmac } from 'node:crypto';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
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
      userRoleAssignment: { findFirst: jest.fn().mockResolvedValue({ id: 'assign-s1' }) },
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
      studentApplication: { count: jest.fn().mockResolvedValue(2), findFirst: jest.fn(), update: jest.fn() },
      membership: { count: jest.fn().mockResolvedValue(15), findFirst: jest.fn(), create: jest.fn() },
      attendanceSession: { count: jest.fn().mockResolvedValue(1), findFirst: jest.fn() },
      attendanceRecord: { findUnique: jest.fn(), create: jest.fn() },
      feeAssessment: { count: jest.fn().mockResolvedValue(4), findFirst: jest.fn(), update: jest.fn() },
      feeRecordHistory: { create: jest.fn() },
      judgeAssignment: { findFirst: jest.fn() },
      tournamentParticipant: { findFirst: jest.fn() },
      judgeScore: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn() },
      tournamentResult: { findUnique: jest.fn() },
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

  it('enforces zero automatic privileges on dashboard and rejects ungranted modules immediately', async () => {
    const dashboard = await service.getDashboard(seniorSession);
    expect(dashboard.grantedPermissions).toEqual([]);

    await expect(service.listStudents(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
    await expect(service.listApplications(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
    await expect(service.listFeeAssessments(seniorSession, { page: 1, limit: 20 })).rejects.toThrow(ForbiddenException);
  });

  it('rejects access to an unassigned dojo even if requested via dojoId scope', async () => {
    await expect(service.getDashboard(seniorSession, dojoBId)).rejects.toThrow(ForbiddenException);
  });

  it('allows QR check-in only when ATTENDANCE_MARK is explicitly granted and blocks cross-dojo tokens', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: 'ATTENDANCE_MARK' } }]);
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

  it('requires BOTH TOURNAMENT_SCORE permission and explicit judge assignment slot to submit a score', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: 'TOURNAMENT_SCORE' } }]);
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
  });

  it('records manual INR payment cleanly when FEE_RECORD permission is granted and logs SENIOR audit', async () => {
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([{ permission: { code: 'FEE_RECORD' } }]);
    mockTx.feeAssessment.findFirst.mockResolvedValue({
      id: 'fee-1',
      dojoId: dojoAId,
      amountDueInr: '2000.00',
      amountReceivedInr: '500.00',
      outstandingBalanceInr: '1500.00',
      status: 'PARTIAL',
      notes: null,
    });
    mockTx.feeAssessment.update.mockResolvedValue({
      id: 'fee-1',
      status: 'PARTIAL',
      amountReceivedInr: '1250.00',
      outstandingBalanceInr: '750.00',
    });

    const updated = await service.recordManualFeePayment(seniorSession, 'fee-1', {
      amountReceivedInr: '750.00',
      notes: 'Manual installment #2',
    });
    expect(updated.outstandingBalanceInr).toBe('750.00');
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ actorRole: 'SENIOR', action: 'SENIOR_FEE_PAYMENT_RECORDED' }),
      }),
    );
  });
});
