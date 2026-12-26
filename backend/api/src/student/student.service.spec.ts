import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  NotFoundException,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { StudentService } from './student.service';

describe('StudentService', () => {
  const studentSession: AuthUserSession = {
    userId: '11111111-1111-4111-8111-111111111111',
    fullName: 'Aarav Kumar',
    email: 'aarav@koms.org',
    phone: '+919876543210',
    portalRole: PortalRole.STUDENT,
    organisationId: '22222222-2222-4222-8222-222222222222',
    organisationName: 'KOMS India',
    dojoId: '33333333-3333-4333-8333-333333333333',
    dojoName: 'Chennai Honbu',
    permissions: [],
    assignments: [],
  };

  let mockTx: Record<string, any>;
  let mockPrismaService: Partial<PrismaService>;
  let service: StudentService;

  beforeEach(() => {
    mockTx = {
      membership: { findFirst: jest.fn(), findUnique: jest.fn() },
      profile: { update: jest.fn() },
      attendanceRecord: { findMany: jest.fn() },
      gradingRecord: { findMany: jest.fn(), findFirst: jest.fn() },
      beltRank: { findMany: jest.fn() },
      studentAchievement: { count: jest.fn(), findMany: jest.fn() },
      certificate: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      feeAssessment: { findMany: jest.fn() },
      feeReceipt: { count: jest.fn().mockResolvedValue(0), findMany: jest.fn().mockResolvedValue([]), findFirst: jest.fn() },
      studentProfile: { findUnique: jest.fn().mockResolvedValue(null), update: jest.fn(), create: jest.fn() },
      announcement: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      notification: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn(), update: jest.fn(), updateMany: jest.fn() },
      auditLog: { create: jest.fn() },
      dojo: { findUnique: jest.fn() },
      feeRecordHistory: { count: jest.fn(), findMany: jest.fn() },
      tournamentParticipant: { findMany: jest.fn() },
      eventRegistration: { findMany: jest.fn() },
      deviceToken: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn(), updateMany: jest.fn() },
    };

    mockTx.membership.findFirst.mockResolvedValue({
      id: '44444444-4444-4444-8444-444444444444',
      dojoId: studentSession.dojoId,
      organisationId: studentSession.organisationId,
    });

    mockPrismaService = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) => fn(mockTx as any)) as unknown as PrismaService['withIdentityContext'],
    };

    const mockConfigService = {
      get: jest.fn((key: string) => {
        if (key === 'QR_SIGNING_SECRET') return 'qr-test-secret';
        if (key === 'SUPABASE_URL') return 'https://example.supabase.co';
        return undefined;
      }),
    } as unknown as ConfigService;

    service = new StudentService(mockPrismaService as PrismaService, mockConfigService);
  });

  function stubMembershipProfile() {
    mockTx.membership.findUnique.mockResolvedValue({
      id: '44444444-4444-4444-8444-444444444444',
      membershipNumber: 'KOMS-CHN-0042',
      status: 'ACTIVE',
      joinedAt: new Date('2026-01-10T00:00:00.000Z'),
      user: {
        id: studentSession.userId,
        fullName: studentSession.fullName,
        email: studentSession.email,
        phone: studentSession.phone,
      },
      dojo: {
        id: studentSession.dojoId,
        name: 'Chennai Honbu',
        code: 'CHN-01',
        address: '12 Anna Salai',
        city: 'Chennai',
        state: 'Tamil Nadu',
        country: 'India',
        organisation: {
          id: studentSession.organisationId,
          name: 'KOMS India',
        },
      },
      application: {
        dateOfBirth: new Date('2004-05-14T00:00:00.000Z'),
        guardianName: null,
        previousExperience: '2 years basics',
      },
      currentBeltRank: {
        id: 'belt-1',
        name: 'Blue Belt (5th Kyu)',
        rankOrder: 5,
        colorHex: '#1565C0',
        isDan: false,
        karateStyle: { id: 'style-1', name: 'Shotokan', code: 'SHOTO' },
      },
    });
  }

  it('denies access when membership is not ACTIVE', async () => {
    mockTx.membership.findFirst.mockResolvedValue(null);

    await expect(service.getProfile(studentSession)).rejects.toThrow(ForbiddenException);
  });

  it('issues signed QR token without PII and verifies it cleanly', async () => {
    stubMembershipProfile();

    const qr = await service.getQrId(studentSession);
    expect(qr.membershipNumber).toBe('KOMS-CHN-0042');
    const encodedPayload = qr.token.split('.')[0];
    const decodedJson = Buffer.from(encodedPayload, 'base64url').toString('utf8');
    expect(decodedJson).not.toContain(studentSession.email);
    expect(decodedJson).not.toContain(studentSession.phone!);

    const verification = await service.verifyQrId(studentSession, { token: qr.token });
    expect(verification.valid).toBe(true);
    expect(verification.membershipNumber).toBe('KOMS-CHN-0042');

    const tampered = await service.verifyQrId(studentSession, { token: `${encodedPayload}.tampered` });
    expect(tampered.valid).toBe(false);
  });

  it('updates permitted student contact fields and rejects duplicate email', async () => {
    stubMembershipProfile();
    mockTx.profile.update.mockResolvedValue({ id: studentSession.userId });

    const updated = await service.updateProfile(studentSession, { phone: '+919999988888' });
    expect(mockTx.profile.update).toHaveBeenCalledWith({
      where: { id: studentSession.userId },
      data: { phone: '+919999988888' },
    });
    expect(updated.membershipNumber).toBe('KOMS-CHN-0042');

    mockTx.profile.update.mockRejectedValue(
      Object.assign(new Error('Unique'), { code: 'P2002', clientVersion: '6.19.3', name: 'PrismaClientKnownRequestError' }),
    );
    await expect(
      service.updateProfile(studentSession, { email: 'taken@koms.org' }),
    ).rejects.toThrow(Error);
  });

  it('computes accurate attendance summary and monthly breakdown', async () => {
    mockTx.attendanceRecord.findMany.mockResolvedValue([
      {
        id: 'att-1',
        status: 'PRESENT',
        notes: null,
        recordedAt: new Date('2026-12-10T07:00:00Z'),
        dojo: { name: 'Chennai Honbu' },
        session: {
          id: 'ses-1',
          sessionDate: new Date('2026-12-10T00:00:00Z'),
          sessionTitle: 'Morning Kata',
          startTime: '06:30',
          endTime: '07:30',
        },
      },
      {
        id: 'att-2',
        status: 'ABSENT',
        notes: 'Sick leave',
        recordedAt: new Date('2026-12-08T07:00:00Z'),
        dojo: { name: 'Chennai Honbu' },
        session: {
          id: 'ses-2',
          sessionDate: new Date('2026-12-08T00:00:00Z'),
          sessionTitle: 'Kumite Drills',
          startTime: '06:30',
          endTime: '07:30',
        },
      },
    ]);

    const res = await service.getAttendance(studentSession, { page: 1, limit: 20 });
    expect(res.summary.totalSessions).toBe(2);
    expect(res.summary.presentCount).toBe(1);
    expect(res.summary.absentCount).toBe(1);
    expect(res.summary.attendancePercentage).toBe(50);
    expect(res.summary.monthlyBreakdown[0].month).toBe('2026-12');
  });

  it('computes INR fee summary without payment gateway fields', async () => {
    mockTx.feeAssessment.findMany.mockResolvedValue([
      {
        id: 'fee-1',
        billingPeriod: '2026-12',
        billingPeriodStart: new Date('2026-12-01'),
        billingPeriodEnd: new Date('2026-12-31'),
        currencyCode: 'INR',
        amountDueInr: '1500.00',
        amountReceivedInr: '500.00',
        outstandingBalanceInr: '1000.00',
        status: 'PARTIAL',
        dueDate: new Date('2026-12-05'),
        notes: 'Cash receipt #12',
        updatedAt: new Date('2026-12-04T10:00:00Z'),
        feeType: { name: 'Monthly Tuition', code: 'TUITION', billingCycle: 'MONTHLY' },
      },
    ]);

    const fees = await service.getFees(studentSession, { page: 1, limit: 20 });
    expect(fees.summary.currencyCode).toBe('INR');
    expect(fees.summary.totalAssessedInr).toBe('1500.00');
    expect(fees.summary.totalPaidInr).toBe('500.00');
    expect(fees.summary.totalOutstandingInr).toBe('1000.00');
    expect(fees.summary.pendingCount).toBe(1);
  });

  it('throws NotFoundException for non-owned certificate or notification', async () => {
    mockTx.certificate.findFirst.mockResolvedValue(null);
    await expect(
      service.getCertificateDetail(studentSession, '55555555-5555-4555-8555-555555555555'),
    ).rejects.toThrow(NotFoundException);

    mockTx.notification.findFirst.mockResolvedValue(null);
    await expect(
      service.markNotificationRead(studentSession, '66666666-6666-4666-8666-666666666666'),
    ).rejects.toThrow(NotFoundException);
  });

  it('blocks suspended student profile (isActive = false) and writes audit log on profile update', async () => {
    mockTx.membership.findFirst.mockResolvedValueOnce({
      id: '44444444-4444-4444-8444-444444444444',
      dojoId: studentSession.dojoId,
      organisationId: studentSession.organisationId,
      user: { isActive: false },
    });
    await expect(service.getProfile(studentSession)).rejects.toThrow(ForbiddenException);

    stubMembershipProfile();
    mockTx.profile.update.mockResolvedValue({ id: studentSession.userId });
    await service.updateProfile(studentSession, { phone: '+919888877777' });
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({
          actorRole: 'STUDENT',
          action: 'STUDENT_PROFILE_UPDATED',
        }),
      }),
    );
  });

  it('returns assigned dojo details and validates attendance date ranges', async () => {
    mockTx.dojo.findUnique.mockResolvedValue({
      id: studentSession.dojoId,
      name: 'Chennai Honbu',
      code: 'CHN-01',
      address: '12 Anna Salai',
      city: 'Chennai',
      state: 'Tamil Nadu',
      country: 'India',
      organisation: { id: studentSession.organisationId, name: 'KOMS India' },
      settings: { timezone: 'Asia/Kolkata', currencyCode: 'INR', attendanceGraceMinutes: 15, allowPublicRegistration: true },
    });

    const dojo = await service.getDojo(studentSession);
    expect(dojo.code).toBe('CHN-01');
    expect(dojo.currencyCode).toBe('INR');

    await expect(
      service.getAttendance(studentSession, { page: 1, limit: 20, from: '2026-12-31', to: '2026-12-01' }),
    ).rejects.toThrow(BadRequestException);

    mockTx.attendanceRecord.findMany.mockResolvedValue([
      { status: 'PRESENT', session: { sessionDate: new Date('2026-12-10T00:00:00Z') } },
    ]);
    const summary = await service.getAttendanceSummary(studentSession);
    expect(summary.attendancePercentage).toBe(100);
  });

  it('returns fee collection history and manual INR receipts without payment gateway', async () => {
    mockTx.feeRecordHistory.count.mockResolvedValue(1);
    mockTx.feeRecordHistory.findMany.mockResolvedValue([
      {
        id: 'hist-111111',
        feeAssessmentId: 'fee-222222',
        previousStatus: 'PENDING',
        newStatus: 'PARTIAL',
        previousAmountReceivedInr: '0.00',
        newAmountReceivedInr: '500.00',
        deltaReceivedInr: '500.00',
        reason: 'Manual receipt #12',
        recordedAt: new Date('2026-12-15T10:00:00Z'),
        recordedBy: { fullName: 'Sensei Arun' },
        feeAssessment: {
          id: 'fee-222222',
          billingPeriod: '2026-12',
          feeType: { name: 'Monthly Tuition', code: 'MONTHLY' },
        },
      },
    ]);

    const hist = await service.getFeeHistory(studentSession, { page: 1, limit: 20 });
    expect(hist.items).toHaveLength(1);
    expect(hist.items[0].deltaReceivedInr).toBe('500.00');

    const rcpts = await service.getFeeReceipts(studentSession, { page: 1, limit: 20 });
    expect(rcpts.items).toHaveLength(1);
    expect(rcpts.items[0].receiptNumber).toBe('RCPT-FEE-22-HIST-1');
    expect(rcpts.items[0].currencyCode).toBe('INR');

    mockTx.feeReceipt.count.mockResolvedValueOnce(1);
    mockTx.feeReceipt.findMany.mockResolvedValueOnce([
      {
        id: 'rcpt-perm-1',
        receiptNumber: 'RCPT-CHN01-20261226-ABC123',
        feePaymentId: 'pay-perm-1',
        feeAssessmentId: 'fee-222222',
        amountPaidInr: '500.00',
        balanceAfterInr: '1000.00',
        paymentMethod: 'BANK_TRANSFER',
        paymentDate: new Date('2026-12-26T00:00:00Z'),
        issuedAt: new Date('2026-12-26T00:00:00Z'),
        feeAssessment: { billingPeriod: '2026-12', amountReceivedInr: '500.00', status: 'PARTIAL', feeType: { name: 'Monthly Tuition' } },
        issuedBy: { fullName: 'Sensei Arun' },
        feePayment: { remarks: 'NEFT receipt' },
      },
    ]);
    const permReceipts = await service.getFeeReceipts(studentSession, { page: 1, limit: 20 });
    expect(permReceipts.items[0].receiptNumber).toBe('RCPT-CHN01-20261226-ABC123');
    expect(permReceipts.items[0].paymentMethod).toBe('BANK_TRANSFER');
  });

  it('returns student tournament and event records and manages FCM device tokens', async () => {
    mockTx.tournamentParticipant.findMany.mockResolvedValue([
      {
        id: 'tp-1',
        categoryId: 'cat-1',
        seedNumber: 2,
        status: 'REGISTERED',
        category: {
          categoryType: 'KOBUDO',
          kobudoEquipment: 'BO',
          divisionName: 'Senior Bo Kata',
          tournament: {
            id: 'tour-1',
            title: 'Chennai Open',
            venue: 'Honbu Arena',
            tournamentDate: new Date('2026-12-28T00:00:00Z'),
            status: 'ACTIVE',
          },
        },
        scores: [{ id: 's1' }, { id: 's2' }],
        result: null,
      },
    ]);
    mockTx.eventRegistration.findMany.mockResolvedValue([
      {
        id: 'er-1',
        status: 'REGISTERED',
        registeredAt: new Date('2026-12-18T05:00:00Z'),
        event: {
          id: 'ev-1',
          title: 'Winter Gasshuku',
          eventType: 'SEMINAR',
          location: 'Chennai Honbu',
          startsAt: new Date('2026-12-22T09:00:00Z'),
          endsAt: new Date('2026-12-22T17:00:00Z'),
        },
      },
    ]);

    const tours = await service.getTournaments(studentSession);
    expect(tours).toHaveLength(1);
    expect(tours[0].categoryType).toBe('KOBUDO');
    expect(tours[0].kobudoEquipment).toBe('BO');

    const events = await service.getEvents(studentSession);
    expect(events).toHaveLength(1);
    expect(events[0].title).toBe('Winter Gasshuku');

    mockTx.deviceToken.findUnique.mockResolvedValue(null);
    mockTx.deviceToken.create.mockResolvedValue({
      id: 'dt-1',
      platform: 'ANDROID',
      isActive: true,
      lastSeenAt: new Date('2026-12-20T05:00:00Z'),
    });
    const registered = await service.registerDeviceToken(studentSession, {
      platform: 'ANDROID',
      fcmToken: 'fcm-token-android-device-001',
    });
    expect(registered.platform).toBe('ANDROID');

    mockTx.deviceToken.updateMany.mockResolvedValue({ count: 1 });
    const deactivated = await service.deactivateDeviceToken(studentSession, {
      fcmToken: 'fcm-token-android-device-001',
    });
    expect(deactivated.deactivatedCount).toBe(1);
  });
});
