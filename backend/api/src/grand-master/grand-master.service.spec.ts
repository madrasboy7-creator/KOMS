import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { AuthUserSession } from '../auth/auth.dto';
import { PORTAL_ROLES_KEY } from '../auth/auth.decorators';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { GrandMasterController } from './grand-master.controller';
import { AnnouncementStatusValue } from './grand-master.dto';
import { GrandMasterService } from './grand-master.service';

describe('GrandMasterService & RBAC', () => {
  const orgId = '22222222-2222-4222-8222-222222222222';
  const dojoAId = '33333333-3333-4333-8333-333333333333';
  const dojoBId = '44444444-4444-4444-8444-444444444444';
  const gmUserId = '11111111-1111-4111-8111-111111111111';
  const masterUserId = '55555555-5555-4555-8555-555555555555';

  const gmSession: AuthUserSession = {
    userId: gmUserId,
    fullName: 'Grand Master India',
    email: 'gm@koms.org',
    phone: '+919900000001',
    portalRole: PortalRole.GRAND_MASTER,
    organisationId: orgId,
    organisationName: 'Shorin-Ryu Karate-Do India',
    dojoId: null,
    dojoName: null,
    permissions: [],
    assignments: [
      {
        assignmentId: 'gm-assign-1',
        portalRole: PortalRole.GRAND_MASTER,
        organisationId: orgId,
        organisationName: 'Shorin-Ryu Karate-Do India',
        dojoId: null,
        dojoName: null,
        hierarchyRank: 1,
      },
    ],
  };

  const makeNonGmSession = (role: PortalRole): AuthUserSession => ({
    ...gmSession,
    portalRole: role,
    dojoId: dojoAId,
    dojoName: 'Mass Dragon Honbu',
    assignments: [
      {
        assignmentId: 'other-assign',
        portalRole: role,
        organisationId: orgId,
        organisationName: 'Shorin-Ryu Karate-Do India',
        dojoId: dojoAId,
        dojoName: 'Mass Dragon Honbu',
        hierarchyRank: role === PortalRole.MASTER ? 2 : role === PortalRole.SENIOR ? 3 : 4,
      },
    ],
  });

  let mockTx: Record<string, any>;
  let service: GrandMasterService;

  beforeEach(() => {
    mockTx = {
      userRoleAssignment: {
        findFirst: jest.fn().mockResolvedValue({ id: 'gm-assign-1' }),
        findMany: jest.fn().mockResolvedValue([]),
        count: jest.fn().mockResolvedValue(0),
        create: jest.fn(),
        update: jest.fn(),
      },
      organisation: {
        findUnique: jest.fn(),
        update: jest.fn(),
      },
      dojo: {
        count: jest.fn().mockResolvedValue(0),
        findMany: jest.fn().mockResolvedValue([]),
        findUnique: jest.fn(),
        findFirst: jest.fn(),
        create: jest.fn(),
        update: jest.fn(),
      },
      dojoSetting: {
        create: jest.fn(),
        updateMany: jest.fn(),
      },
      profile: {
        findUnique: jest.fn(),
        findMany: jest.fn().mockResolvedValue([]),
        count: jest.fn().mockResolvedValue(0),
      },
      role: {
        findUnique: jest.fn(),
      },
      membership: {
        count: jest.fn().mockResolvedValue(0),
        groupBy: jest.fn().mockResolvedValue([]),
        findMany: jest.fn().mockResolvedValue([]),
      },
      studentApplication: {
        count: jest.fn().mockResolvedValue(0),
      },
      event: {
        count: jest.fn().mockResolvedValue(0),
      },
      tournament: {
        count: jest.fn().mockResolvedValue(0),
      },
      gradingRecord: {
        groupBy: jest.fn().mockResolvedValue([]),
      },
      beltRank: {
        findMany: jest.fn().mockResolvedValue([]),
      },
      attendanceRecord: {
        groupBy: jest.fn().mockResolvedValue([]),
        findMany: jest.fn().mockResolvedValue([]),
      },
      feeAssessment: {
        groupBy: jest.fn().mockResolvedValue([]),
      },
      announcement: {
        findMany: jest.fn().mockResolvedValue([]),
        findFirst: jest.fn(),
        count: jest.fn().mockResolvedValue(0),
        create: jest.fn(),
        update: jest.fn(),
      },
      announcementTarget: {
        createMany: jest.fn(),
      },
      auditLog: {
        create: jest.fn(),
        findMany: jest.fn().mockResolvedValue([]),
        count: jest.fn().mockResolvedValue(0),
      },
      appSetting: {
        findMany: jest.fn().mockResolvedValue([]),
        upsert: jest.fn(),
      },
    };

    const mockPrismaService = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) => fn(mockTx as any)),
    } as unknown as PrismaService;

    service = new GrandMasterService(mockPrismaService);
  });

  it('controller declares @Portals(PortalRole.GRAND_MASTER) guard metadata', () => {
    const reflector = new Reflector();
    const roles = reflector.get<PortalRole[]>(PORTAL_ROLES_KEY, GrandMasterController);
    expect(roles).toEqual([PortalRole.GRAND_MASTER]);
  });

  it.each([PortalRole.MASTER, PortalRole.SENIOR, PortalRole.STUDENT])(
    'rejects %s access to Grand Master endpoints with ForbiddenException',
    async (role) => {
      await expect(service.getDashboard(makeNonGmSession(role))).rejects.toThrow(
        ForbiddenException,
      );
      await expect(service.getOrganisation(makeNonGmSession(role))).rejects.toThrow(
        ForbiddenException,
      );
    },
  );

  it('returns aggregated Grand Master dashboard metrics without individual student biodata', async () => {
    const now = new Date('2026-12-21T00:00:00.000Z');
    mockTx.organisation.findUnique.mockResolvedValue({
      id: orgId,
      name: 'Shorin-Ryu Karate-Do India',
      slug: 'shorin-ryu-india',
      shortName: 'MASS DRAGON',
      motto: 'Discipline · Strength · Internal Peace',
      logoUrl: null,
      contactEmail: 'hq@koms.org',
      officialPhone: '+919900000001',
      isActive: true,
    });
    mockTx.dojo.count
      .mockResolvedValueOnce(2)
      .mockResolvedValueOnce(2)
      .mockResolvedValueOnce(0);
    mockTx.membership.count.mockResolvedValueOnce(45).mockResolvedValueOnce(50);
    mockTx.studentApplication.count.mockResolvedValue(4);
    mockTx.userRoleAssignment.count.mockResolvedValueOnce(2).mockResolvedValueOnce(3);
    mockTx.event.count.mockResolvedValue(1);
    mockTx.dojo.findMany.mockResolvedValue([
      { id: dojoAId, name: 'Mass Dragon Honbu', code: 'MDD-01', city: 'Chennai', isActive: true, createdAt: now },
    ]);
    mockTx.membership.groupBy.mockResolvedValue([{ dojoId: dojoAId, _count: { _all: 45 } }]);
    mockTx.attendanceRecord.groupBy.mockResolvedValue([
      { dojoId: dojoAId, status: 'PRESENT', _count: { _all: 18 } },
      { dojoId: dojoAId, status: 'ABSENT', _count: { _all: 2 } },
    ]);
    mockTx.feeAssessment.groupBy.mockResolvedValue([
      {
        status: 'PAID',
        _count: { _all: 10 },
        _sum: { amountDueInr: '15000.00', amountReceivedInr: '15000.00', outstandingBalanceInr: '0.00' },
      },
      {
        status: 'PENDING',
        _count: { _all: 5 },
        _sum: { amountDueInr: '7500.00', amountReceivedInr: '0.00', outstandingBalanceInr: '7500.00' },
      },
    ]);

    const res = await service.getDashboard(gmSession);
    expect(res.stats.totalDojos).toBe(2);
    expect(res.stats.activeStudents).toBe(45);
    expect(res.stats.overallAttendancePercent).toBe(90);
    expect(res.analytics.feeSummary.totalDueInr).toBe('22500.00');
    expect(res.analytics.feeSummary.totalOutstandingInr).toBe('7500.00');
  });

  it('creates a new dojo, provisions dojo_settings, and records audit log', async () => {
    const now = new Date('2026-12-21T00:00:00.000Z');
    mockTx.dojo.findUnique.mockResolvedValue(null);
    mockTx.dojo.create.mockResolvedValue({
      id: dojoAId,
      name: 'Mass Dragon Honbu',
      code: 'MDD-01',
      branchIdentifier: 'HONBU',
      address: '12 Main St',
      city: 'Chennai',
      district: 'Chennai',
      state: 'Tamil Nadu',
      pinCode: '600001',
      country: 'India',
      contactNumber: '+919900000010',
      email: 'honbu@massdragon.in',
      coverImageUrl: null,
      trainingInfo: 'Mon-Sat 6-8 PM',
      isActive: true,
      createdAt: now,
      updatedAt: now,
    });

    const res = await service.createDojo(gmSession, {
      name: 'Mass Dragon Honbu',
      code: 'mdd-01',
      city: 'Chennai',
    });

    expect(res.code).toBe('MDD-01');
    expect(mockTx.dojoSetting.create).toHaveBeenCalledTimes(1);
    expect(mockTx.auditLog.create).toHaveBeenCalledWith(
      expect.objectContaining({
        data: expect.objectContaining({ action: 'DOJO_CREATED', dojoId: dojoAId }),
      }),
    );
  });

  it('rejects duplicate dojo codes with ConflictException', async () => {
    mockTx.dojo.findUnique.mockResolvedValue({ id: dojoAId });
    await expect(
      service.createDojo(gmSession, { name: 'Dup Dojo', code: 'MDD-01' }),
    ).rejects.toThrow(ConflictException);
  });

  it('soft-deactivates a dojo without deleting history and disables public registration', async () => {
    const now = new Date();
    mockTx.dojo.findFirst.mockResolvedValue({ id: dojoAId, code: 'MDD-01', isActive: true });
    mockTx.dojo.update.mockResolvedValue({
      id: dojoAId,
      name: 'Mass Dragon Honbu',
      code: 'MDD-01',
      isActive: false,
      updatedAt: now,
    });

    const res = await service.updateDojoStatus(gmSession, dojoAId, {
      isActive: false,
      reason: 'Temporary renovation',
    });

    expect(res.isActive).toBe(false);
    expect(mockTx.dojoSetting.updateMany).toHaveBeenCalledWith({
      where: { organisationId: orgId, dojoId: dojoAId },
      data: { allowPublicRegistration: false },
    });
    expect(mockTx.auditLog.create).toHaveBeenCalled();
  });

  it('rejects assigning a Master to an inactive dojo', async () => {
    mockTx.profile.findUnique.mockResolvedValue({
      id: masterUserId,
      fullName: 'Sensei Raj',
      email: 'raj@koms.org',
      isActive: true,
    });
    mockTx.dojo.findFirst.mockResolvedValue({
      id: dojoAId,
      name: 'Closed Dojo',
      code: 'MDD-99',
      isActive: false,
    });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-master' });

    await expect(
      service.createMasterAssignment(gmSession, { userId: masterUserId, dojoId: dojoAId }),
    ).rejects.toThrow(BadRequestException);
  });

  it('rejects duplicate active Master assignment for same user and dojo', async () => {
    mockTx.profile.findUnique.mockResolvedValue({
      id: masterUserId,
      fullName: 'Sensei Raj',
      email: 'raj@koms.org',
      isActive: true,
    });
    mockTx.dojo.findFirst.mockResolvedValue({
      id: dojoAId,
      name: 'Mass Dragon Honbu',
      code: 'MDD-01',
      isActive: true,
    });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-master' });
    mockTx.userRoleAssignment.findFirst
      .mockResolvedValueOnce({ id: 'gm-assign-1' })
      .mockResolvedValueOnce({ id: 'existing-master' });

    await expect(
      service.createMasterAssignment(gmSession, { userId: masterUserId, dojoId: dojoAId }),
    ).rejects.toThrow(ConflictException);
  });

  it('reassigns a Master transactionally preserving historical record and revokes old assignment', async () => {
    const now = new Date();
    mockTx.userRoleAssignment.findFirst
      .mockResolvedValueOnce({ id: 'gm-assign-1' })
      .mockResolvedValueOnce({
        id: 'assign-old',
        userId: masterUserId,
        roleId: 'role-master',
        dojoId: dojoAId,
        isActive: true,
        revokedAt: null,
        user: { id: masterUserId, fullName: 'Sensei Raj', email: 'raj@koms.org', isActive: true },
        dojo: { id: dojoAId, name: 'Dojo A', code: 'A' },
      })
      .mockResolvedValueOnce(null);
    mockTx.dojo.findFirst.mockResolvedValue({
      id: dojoBId,
      name: 'Dojo B',
      code: 'B',
      isActive: true,
    });
    mockTx.userRoleAssignment.create.mockResolvedValue({
      id: 'assign-new',
      assignedAt: now,
    });

    const res = await service.reassignMaster(gmSession, 'assign-old', {
      targetDojoId: dojoBId,
      reason: 'Branch transfer',
    });

    expect(res.previousAssignmentId).toBe('assign-old');
    expect(res.assignmentId).toBe('assign-new');
    expect(mockTx.userRoleAssignment.update).toHaveBeenCalledWith(
      expect.objectContaining({
        where: { id: 'assign-old' },
        data: expect.objectContaining({ isActive: false }),
      }),
    );
  });

  it('prevents draft announcements from being marked public', async () => {
    const now = new Date();
    mockTx.announcement.create.mockResolvedValue({
      id: 'ann-1',
      title: 'Draft Notice',
      body: 'Internal',
      category: 'POLICY',
      status: 'DRAFT',
      isPublic: false,
      publishedAt: now,
      expiresAt: null,
    });

    const res = await service.createAnnouncement(gmSession, {
      title: 'Draft Notice',
      body: 'Internal',
      status: AnnouncementStatusValue.DRAFT,
      isPublic: true,
    });

    expect(res.isPublic).toBe(false);
    expect(res.pushDeliveryStatus).toBe('NOT_SENT');
  });

  it('redacts sensitive secrets from audit log metadata', async () => {
    const now = new Date();
    mockTx.auditLog.count.mockResolvedValue(1);
    mockTx.auditLog.findMany.mockResolvedValue([
      {
        id: 'log-1',
        action: 'ORG_UPDATED',
        entityType: 'ORGANISATION',
        entityId: orgId,
        actorUserId: gmUserId,
        actorRole: 'GRAND_MASTER',
        dojoId: null,
        metadata: { updatedFields: ['motto'], accessToken: 'secret-value', nested: { apiKey: 'xyz' } },
        createdAt: now,
        actor: { id: gmUserId, fullName: 'GM' },
        dojo: null,
      },
    ]);

    const res = await service.listAuditLogs(gmSession, {});
    const meta = res.items[0].metadata as Record<string, any>;
    expect(meta.accessToken).toBe('[REDACTED]');
    expect(meta.nested.apiKey).toBe('[REDACTED]');
    expect(meta.updatedFields).toEqual(['motto']);
  });

  it('blocks Grand Master from accessing student attendance analytics', async () => {
    await expect(service.getAnalyticsAttendance(gmSession, {})).rejects.toThrow(
      ForbiddenException,
    );
  });

  it('blocks Grand Master from accessing student fee analytics', async () => {
    await expect(service.getAnalyticsFees(gmSession, {})).rejects.toThrow(
      ForbiddenException,
    );
  });
});
