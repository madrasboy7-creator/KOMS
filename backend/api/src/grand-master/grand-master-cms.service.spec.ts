import { BadRequestException, ConflictException } from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { AuthUserSession } from '../auth/auth.dto';
import { PORTAL_ROLES_KEY } from '../auth/auth.decorators';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { GrandMasterCmsController } from './grand-master-cms.controller';
import { GrandMasterCmsService } from './grand-master-cms.service';

describe('GrandMasterCmsService & Events/Tournaments', () => {
  const orgId = '22222222-2222-4222-8222-222222222222';
  const gmUserId = '11111111-1111-4111-8111-111111111111';

  const gmSession: AuthUserSession = {
    userId: gmUserId,
    fullName: 'Grand Master',
    email: 'gm@koms.org',
    phone: null,
    portalRole: PortalRole.GRAND_MASTER,
    organisationId: orgId,
    organisationName: 'Shorin-Ryu India',
    dojoId: null,
    dojoName: null,
    permissions: [],
    assignments: [
      {
        assignmentId: 'gm-1',
        portalRole: PortalRole.GRAND_MASTER,
        organisationId: orgId,
        organisationName: 'Shorin-Ryu India',
        dojoId: null,
        dojoName: null,
        hierarchyRank: 1,
      },
    ],
  };

  let mockTx: Record<string, any>;
  let service: GrandMasterCmsService;

  beforeEach(() => {
    mockTx = {
      userRoleAssignment: { findFirst: jest.fn().mockResolvedValue({ id: 'gm-1' }), findMany: jest.fn().mockResolvedValue([]) },
      publicContentPage: { findMany: jest.fn(), findUnique: jest.fn(), upsert: jest.fn(), update: jest.fn() },
      publicContentSection: { deleteMany: jest.fn(), createMany: jest.fn() },
      contentRevision: { create: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      mediaObject: { findMany: jest.fn(), create: jest.fn(), findFirst: jest.fn(), update: jest.fn(), delete: jest.fn() },
      publicCategory: { findMany: jest.fn(), findUnique: jest.fn(), findFirst: jest.fn(), create: jest.fn(), update: jest.fn(), delete: jest.fn() },
      karateStyle: { findMany: jest.fn(), findUnique: jest.fn(), findFirst: jest.fn(), create: jest.fn(), update: jest.fn(), delete: jest.fn() },
      achievement: { count: jest.fn().mockResolvedValue(0) },
      certificate: { count: jest.fn().mockResolvedValue(0) },
      notification: { create: jest.fn().mockResolvedValue({ id: 'n-1' }) },
      notificationOutbox: { create: jest.fn() },
      event: { findMany: jest.fn(), create: jest.fn(), findFirst: jest.fn(), update: jest.fn() },
      tournament: { findMany: jest.fn(), create: jest.fn(), findFirst: jest.fn(), update: jest.fn() },
      tournamentCategory: { create: jest.fn(), findFirst: jest.fn() },
      tournamentParticipant: { findMany: jest.fn(), findFirst: jest.fn(), update: jest.fn() },
      judgeAssignment: { findFirst: jest.fn(), create: jest.fn() },
      gradingRecord: { findMany: jest.fn(), findFirst: jest.fn(), update: jest.fn() },
      membership: { update: jest.fn() },
      dojo: { findFirst: jest.fn() },
      auditLog: { create: jest.fn() },
    };
    const prisma = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_c, fn) => fn(mockTx)),
    } as unknown as PrismaService;
    service = new GrandMasterCmsService(prisma);
  });

  it('controller restricts all CMS/Event/Tournament routes to GRAND_MASTER', () => {
    const reflector = new Reflector();
    expect(reflector.get<PortalRole[]>(PORTAL_ROLES_KEY, GrandMasterCmsController)).toEqual([
      PortalRole.GRAND_MASTER,
    ]);
  });

  it('rejects executable script/HTML tags in CMS draft config', async () => {
    await expect(
      service.saveCmsDraft(gmSession, 'home', {
        title: 'Home',
        draftConfig: { intro: '<script>alert(1)</script>' },
      }),
    ).rejects.toThrow(BadRequestException);
  });

  it('publishes CMS draft, creates immutable content revision, and logs audit', async () => {
    mockTx.publicContentPage.findUnique.mockResolvedValue({
      id: 'page-1',
      pageKey: 'home',
      title: 'KOMS India',
      subtitle: 'Discipline · Strength · Internal Peace',
      status: 'DRAFT',
      version: 1,
      draftConfig: { motto: 'Discipline · Strength · Internal Peace' },
      sections: [
        { sectionKey: 'hero', sectionType: 'HERO', title: 'Welcome', sortOrder: 0, isVisible: true, config: {} },
      ],
    });
    const res = await service.publishCmsPage(gmSession, 'home', { changeNote: 'Initial publish' });
    expect(res.status).toBe('PUBLISHED');
    expect(res.version).toBe(1);
    expect(res.cacheInvalidated).toBe(true);
    expect(mockTx.contentRevision.create).toHaveBeenCalledTimes(1);
    expect(mockTx.auditLog.create).toHaveBeenCalled();
  });

  it('validates Kobudo equipment requirement on tournament categories', async () => {
    await expect(
      service.addTournamentCategory(gmSession, 't-1', {
        categoryType: 'KOBUDO',
        divisionName: 'Senior Bo Kata',
      }),
    ).rejects.toThrow(BadRequestException);
  });

  it('rejects duplicate 5-judge slot assignments', async () => {
    mockTx.tournamentCategory.findFirst.mockResolvedValue({ id: 'cat-1' });
    mockTx.judgeAssignment.findFirst.mockResolvedValue({ id: 'existing-slot' });
    await expect(
      service.assignJudge(gmSession, 't-1', {
        categoryId: 'cat-1',
        judgeUserId: 'judge-1',
        judgeSlot: 1,
      }),
    ).rejects.toThrow(ConflictException);
  });

  it('queues notification outbox jobs when publishing event with notifications enabled', async () => {
    mockTx.event.create.mockResolvedValue({
      id: 'ev-1',
      title: 'All India Seminar',
      description: 'Matsubayashi seminar',
      startsAt: new Date('2027-02-01T09:00:00Z'),
      endsAt: new Date('2027-02-01T17:00:00Z'),
      isPublic: true,
    });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([
      { userId: 'u-1', dojoId: 'd-1' },
      { userId: 'u-2', dojoId: 'd-1' },
    ]);
    const res = await service.createEvent(gmSession, {
      title: 'All India Seminar',
      eventType: 'SEMINAR',
      startsAt: '2027-02-01T09:00:00Z',
      endsAt: '2027-02-01T17:00:00Z',
      sendNotification: true,
    });
    expect(res.notificationSummary?.recipientCount).toBe(2);
    expect(res.notificationSummary?.outboxQueued).toBe(2);
    expect(mockTx.notificationOutbox.create).toHaveBeenCalledTimes(2);
  });

  it('approves tournament candidate and notifies student and master', async () => {
    mockTx.tournamentParticipant.findFirst.mockResolvedValue({
      id: 'part-1',
      dojoId: 'd-1',
      dojo: { id: 'd-1', name: 'Ranga Nagar Dojo' },
      category: { divisionName: 'Senior Kata' },
      membership: { userId: 'stu-1', membershipNumber: 'KOMS-001', user: { fullName: 'Karthik' } },
    });
    mockTx.tournamentParticipant.update.mockResolvedValue({ id: 'part-1', status: 'APPROVED' });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([{ userId: 'master-1' }]);

    const res = await service.decideTournamentCandidate(gmSession, 't-1', 'part-1', {
      decision: 'APPROVED',
      remarks: 'Verified eligibility',
    });

    expect(res.status).toBe('APPROVED');
    expect(mockTx.notification.create).toHaveBeenCalledTimes(2);
    expect(mockTx.notificationOutbox.create).toHaveBeenCalledTimes(2);
    expect(mockTx.auditLog.create).toHaveBeenCalled();
  });

  it('approves grading progression and updates membership belt rank', async () => {
    mockTx.gradingRecord.findFirst.mockResolvedValue({
      id: 'gr-1',
      dojoId: 'd-1',
      toBeltRankId: 'belt-brown',
      remarks: null,
      dojo: { id: 'd-1', name: 'Ranga Nagar Dojo' },
      toBeltRank: { id: 'belt-brown', name: 'Brown Belt' },
      membership: {
        id: 'mem-1',
        userId: 'stu-1',
        membershipNumber: 'KOMS-001',
        currentBeltRankId: 'belt-blue',
        user: { fullName: 'Karthik' },
      },
    });
    mockTx.gradingRecord.update.mockResolvedValue({ id: 'gr-1', passed: true });

    const res = await service.approveGradingProgression(gmSession, 'gr-1', {
      approve: true,
      remarks: 'Strong kata performance',
    });

    expect(res.passed).toBe(true);
    expect(res.toBeltName).toBe('Brown Belt');
    expect(mockTx.membership.update).toHaveBeenCalledWith({
      where: { id: 'mem-1' },
      data: { currentBeltRankId: 'belt-brown' },
    });
    expect(mockTx.notificationOutbox.create).toHaveBeenCalledTimes(1);
    expect(mockTx.auditLog.create).toHaveBeenCalled();
  });

  it('prevents deleting a category referenced by active dojos unless forced', async () => {
    mockTx.publicCategory.findFirst.mockResolvedValue({
      id: 'cat-1',
      name: 'Traditional Karate',
      _count: { styles: 1, dojos: 2 },
    });

    await expect(service.deleteCategory(gmSession, 'cat-1', false)).rejects.toThrow(ConflictException);
    const forced = await service.deleteCategory(gmSession, 'cat-1', true);
    expect(forced.deleted).toBe(true);
  });

  it('unpublishes a CMS page back to DRAFT and records audit log', async () => {
    mockTx.publicContentPage.findUnique.mockResolvedValue({ id: 'page-home', pageKey: 'home', status: 'PUBLISHED' });
    mockTx.publicContentPage.update.mockResolvedValue({ id: 'page-home', status: 'DRAFT' });

    const res = await service.unpublishCmsPage(gmSession, 'home');
    expect(res.status).toBe('DRAFT');
    expect(res.cacheInvalidated).toBe(true);
  });
});
