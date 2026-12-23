import { BadRequestException, ConflictException, ForbiddenException } from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { AuthUserSession } from '../auth/auth.dto';
import { PORTAL_ROLES_KEY } from '../auth/auth.decorators';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { GrandMasterGovernanceController } from './grand-master-governance.controller';
import { GrandMasterGovernanceService } from './grand-master-governance.service';

describe('GrandMasterGovernanceService (Authorisations & Dojo Approvals)', () => {
  const orgId = '22222222-2222-4222-8222-222222222222';
  const gmUserId = '11111111-1111-4111-8111-111111111111';
  const applicantId = '55555555-5555-4555-8555-555555555555';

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
  let service: GrandMasterGovernanceService;

  beforeEach(() => {
    mockTx = {
      userRoleAssignment: { findFirst: jest.fn().mockResolvedValue({ id: 'gm-1' }), findMany: jest.fn().mockResolvedValue([{ userId: gmUserId }]), create: jest.fn(), update: jest.fn(), updateMany: jest.fn() },
      profile: { findUnique: jest.fn(), create: jest.fn(), update: jest.fn() },
      masterApprovalHistory: { create: jest.fn() },
      masterAuthorisation: {
        findMany: jest.fn().mockResolvedValue([]),
        count: jest.fn().mockResolvedValue(0),
        upsert: jest.fn(),
        findFirst: jest.fn(),
        findUnique: jest.fn(),
        create: jest.fn(),
        update: jest.fn(),
      },
      dojoApplication: {
        findMany: jest.fn().mockResolvedValue([]),
        findFirst: jest.fn(),
        create: jest.fn(),
        update: jest.fn(),
      },
      dojo: { findUnique: jest.fn(), findFirst: jest.fn(), create: jest.fn(), update: jest.fn() },
      dojoInstructor: { create: jest.fn(), findFirst: jest.fn(), delete: jest.fn() },
      membership: { count: jest.fn().mockResolvedValue(0), create: jest.fn() },
      notification: { create: jest.fn().mockResolvedValue({ id: 'notif-1', title: 'New Dojo Registration Request', body: 'body' }) },
      notificationOutbox: { create: jest.fn() },
      dojoSetting: { create: jest.fn() },
      role: { findUnique: jest.fn() },
      auditLog: { create: jest.fn() },
    };
    const prisma = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_c, fn) => fn(mockTx)),
    } as unknown as PrismaService;
    service = new GrandMasterGovernanceService(prisma);
  });

  it('controller enforces @Portals(PortalRole.GRAND_MASTER)', () => {
    const reflector = new Reflector();
    expect(reflector.get<PortalRole[]>(PORTAL_ROLES_KEY, GrandMasterGovernanceController)).toEqual([
      PortalRole.GRAND_MASTER,
    ]);
  });

  it('rejects non-Grand-Master access to Master Authorisation', async () => {
    await expect(
      service.listAuthorisations({ ...gmSession, portalRole: PortalRole.MASTER }, {}),
    ).rejects.toThrow(ForbiddenException);
  });

  it('rejects dojo approval when applicant lacks APPROVED MasterAuthorisation', async () => {
    mockTx.dojoApplication.findFirst.mockResolvedValue({
      id: 'app-1',
      applicantUserId: applicantId,
      proposedName: 'Mass Dragon South',
      proposedCode: 'MDD-S',
      status: 'PENDING',
      applicant: { id: applicantId, fullName: 'Sensei Kumar' },
    });
    mockTx.masterAuthorisation.findUnique.mockResolvedValue({ status: 'PENDING' });

    await expect(
      service.approveDojoApplication(gmSession, 'app-1', {}),
    ).rejects.toThrow(BadRequestException);
  });

  it('approves dojo application transactionally, creates Dojo + Setting + MASTER assignment + AuditLog', async () => {
    mockTx.dojoApplication.findFirst.mockResolvedValue({
      id: 'app-1',
      applicantUserId: applicantId,
      proposedName: 'Mass Dragon South',
      proposedCode: 'MDD-S',
      city: 'Chennai',
      status: 'PENDING',
      applicant: { id: applicantId, fullName: 'Sensei Kumar' },
    });
    mockTx.masterAuthorisation.findUnique.mockResolvedValue({ status: 'APPROVED' });
    mockTx.dojo.findUnique.mockResolvedValue(null);
    mockTx.dojo.create.mockResolvedValue({ id: 'dojo-new', name: 'Mass Dragon South', code: 'MDD-S' });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-master' });

    const res = await service.approveDojoApplication(gmSession, 'app-1', { reviewNotes: 'Approved' });
    expect(res.status).toBe('APPROVED');
    expect(res.dojoCode).toBe('MDD-S');
    expect(mockTx.dojoSetting.create).toHaveBeenCalledTimes(1);
    expect(mockTx.userRoleAssignment.create).toHaveBeenCalledTimes(1);
    expect(mockTx.auditLog.create).toHaveBeenCalledTimes(1);
  });

  it('prevents rejecting an already approved dojo application', async () => {
    mockTx.dojoApplication.findFirst.mockResolvedValue({
      id: 'app-1',
      status: 'APPROVED',
      proposedCode: 'MDD-S',
    });
    await expect(
      service.rejectDojoApplication(gmSession, 'app-1', { reviewNotes: 'Late' }),
    ).rejects.toThrow(ConflictException);
  });

  it('registers Master account with MASTER-KOMS ID and hashed temporary password', async () => {
    mockTx.profile.create.mockImplementation(({ data }: { data: any }) => Promise.resolve(data));
    mockTx.masterAuthorisation.create.mockResolvedValue({ id: 'auth-1' });

    const res = await service.registerMasterAccount(gmSession, {
      fullName: 'Rubeshwaren',
      phone: '8838343872',
      experienceYears: 16,
      beltRank: '2nd Dan',
      age: 24,
      trainedUnder: 'Kubendren - 3rd Dan',
      professionalWork: 'Full Stack Developer',
    });

    expect(res.masterCode).toBe('MASTER-KOMS-000001');
    expect(res.temporaryPassword).toMatch(/^Koms@/);
    expect(res.mustChangePassword).toBe(true);
    expect(mockTx.profile.create.mock.calls[0][0].data.passwordHash).toMatch(/^scrypt:/);
    expect(mockTx.auditLog.create).toHaveBeenCalledTimes(1);
  });

  it('registers Ranga Nagar Dojo with PENDING status, instructors, schedule, fees, and GM notification', async () => {
    mockTx.profile.findUnique.mockResolvedValue({
      id: applicantId,
      fullName: 'Rubeshwaren',
      phone: '8838343872',
      avatarUrl: null,
    });
    mockTx.masterAuthorisation.findUnique.mockResolvedValue({
      id: 'auth-1',
      qualification: '2nd Dan',
      experienceYears: 16,
      trainedUnder: 'Kubendren - 3rd Dan',
      achievements: null,
      profileImageUrl: null,
    });
    mockTx.dojo.create.mockResolvedValue({
      id: 'dojo-ranga',
      name: 'Ranga Nagar Dojo',
      code: 'RANGAN',
      approvalStatus: 'PENDING',
      googleMapsUrl: 'https://maps.google.com/?q=13.0827,80.2707',
    });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-master' });
    mockTx.dojoApplication.create.mockResolvedValue({ id: 'app-ranga' });

    const res = await service.registerDojoWithMaster(gmSession, {
      dojoName: 'Ranga Nagar Dojo',
      primaryMasterUserId: applicantId,
      classDays: ['Saturday', 'Sunday'],
      entryFeeInr: 700,
      monthlyFeeInr: 200,
      googleMapsUrl: 'https://maps.google.com/?q=13.0827,80.2707',
      contactNumber: '8838343872',
      additionalInstructors: [{ fullName: 'Arjun', beltRank: '1st Dan', experienceYears: 5 }],
    });

    expect(res.dojoName).toBe('Ranga Nagar Dojo');
    expect(res.approvalStatus).toBe('PENDING');
    expect(mockTx.dojoInstructor.create).toHaveBeenCalledTimes(2);
    expect(mockTx.notification.create).toHaveBeenCalledTimes(1);
    expect(mockTx.notificationOutbox.create).toHaveBeenCalledTimes(1);
  });

  it('rejects Grand Master attempts to register individual student candidate accounts', async () => {
    await expect(
      service.registerCandidateAccount(gmSession, 'dojo-ranga', {
        fullName: 'Aarav Kumar',
        phone: '9876543210',
      }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('approves, suspends, and reactivates a Dojo Master application with history & role revocation', async () => {
    mockTx.masterAuthorisation.findFirst.mockResolvedValue({
      id: 'auth-1',
      userId: applicantId,
      organisationId: orgId,
      status: 'PENDING',
      dojoName: 'Bukenkan Honbu',
      dojoAddress: 'Chennai',
      user: { id: applicantId, fullName: 'Sensei Vikram', email: 'v@koms.org', phone: '9876543210', accountCode: null },
    });
    mockTx.userRoleAssignment.findFirst
      .mockResolvedValueOnce({ id: 'gm-1' }) // withGrandMasterContext check
      .mockResolvedValueOnce(null) // existing role dojoId lookup
      .mockResolvedValueOnce(null); // existing assignment lookup
    mockTx.dojo.create.mockResolvedValue({ id: 'dojo-new' });
    mockTx.role.findUnique.mockResolvedValue({ id: 'role-master' });
    mockTx.masterAuthorisation.update.mockResolvedValue({ id: 'auth-1', status: 'APPROVED' });

    const approved = await service.approveMasterApplication(gmSession, 'auth-1', { remarks: 'Verified Dan cert' });
    expect(approved.status).toBe('APPROVED');
    expect(mockTx.profile.update).toHaveBeenCalledWith(expect.objectContaining({
      where: { id: applicantId },
      data: expect.objectContaining({ isActive: true }),
    }));
    expect(mockTx.masterApprovalHistory.create).toHaveBeenCalledWith(expect.objectContaining({
      data: expect.objectContaining({ newStatus: 'APPROVED' }),
    }));

    mockTx.userRoleAssignment.findFirst.mockResolvedValueOnce({ id: 'gm-1' });
    mockTx.masterAuthorisation.update.mockResolvedValue({ id: 'auth-1', status: 'SUSPENDED' });
    const suspended = await service.suspendApprovedMaster(gmSession, 'auth-1', { remarks: 'Policy breach' });
    expect(suspended.status).toBe('SUSPENDED');
    expect(suspended.accountActive).toBe(false);
    expect(mockTx.userRoleAssignment.updateMany).toHaveBeenCalled();

    mockTx.userRoleAssignment.findFirst.mockResolvedValueOnce({ id: 'gm-1' });
    mockTx.masterAuthorisation.update.mockResolvedValue({ id: 'auth-1', status: 'APPROVED' });
    const reactivated = await service.reactivateApprovedMaster(gmSession, 'auth-1', {});
    expect(reactivated.status).toBe('APPROVED');
    expect(reactivated.accountActive).toBe(true);
  });
});
