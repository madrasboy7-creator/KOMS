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
      userRoleAssignment: { findFirst: jest.fn().mockResolvedValue({ id: 'gm-1' }), create: jest.fn() },
      profile: { findUnique: jest.fn() },
      masterAuthorisation: {
        findMany: jest.fn().mockResolvedValue([]),
        upsert: jest.fn(),
        findFirst: jest.fn(),
        findUnique: jest.fn(),
        update: jest.fn(),
      },
      dojoApplication: {
        findMany: jest.fn().mockResolvedValue([]),
        findFirst: jest.fn(),
        update: jest.fn(),
      },
      dojo: { findUnique: jest.fn(), create: jest.fn() },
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
});
