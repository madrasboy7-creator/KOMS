import { ForbiddenException, ServiceUnavailableException, UnauthorizedException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { createHmac, generateKeyPairSync, sign } from 'node:crypto';
import { PrismaService } from '../database/prisma.service';
import { AuthService } from './auth.service';
import { PortalRole } from './portal-role.enum';

function signHs256Jwt(payload: Record<string, unknown>, secret: string): string {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const body = Buffer.from(JSON.stringify(payload)).toString('base64url');
  const sig = createHmac('sha256', secret).update(`${header}.${body}`).digest('base64url');
  return `${header}.${body}.${sig}`;
}

describe('AuthService', () => {
  const secret = 'test-super-secret-jwt-key';
  let configValues: Record<string, string>;
  let mockTx: Record<string, any>;
  let mockPrismaService: Partial<PrismaService>;
  let service: AuthService;

  beforeEach(() => {
    configValues = {
      SUPABASE_URL: 'https://example.supabase.co',
      SUPABASE_ANON_KEY: 'anon-key',
      SUPABASE_JWT_SECRET: secret,
      SUPABASE_JWT_AUDIENCE: 'authenticated',
    };

    mockTx = {
      profile: { findUnique: jest.fn(), findFirst: jest.fn(), update: jest.fn() },
      userRoleAssignment: { findMany: jest.fn() },
      membership: { findFirst: jest.fn() },
      seniorPermissionGrant: { findMany: jest.fn() },
      rolePermission: { findMany: jest.fn() },
      auditLog: { create: jest.fn() },
    };

    mockPrismaService = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) => fn(mockTx as any)) as unknown as PrismaService['withIdentityContext'],
    };

    const mockConfigService = {
      get: jest.fn((key: string, defaultValue?: string) => configValues[key] ?? defaultValue),
    } as unknown as ConfigService;

    service = new AuthService(mockConfigService, mockPrismaService as PrismaService);
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('verifies a valid HS256 JWT token', async () => {
    const token = signHs256Jwt(
      {
        sub: '11111111-1111-4111-8111-111111111111',
        aud: 'authenticated',
        exp: Math.floor(Date.now() / 1000) + 3600,
      },
      secret,
    );

    const verified = await service.verifyAccessToken(token);
    expect(verified.userId).toBe('11111111-1111-4111-8111-111111111111');
  });

  it('rejects expired or tampered HS256 tokens', async () => {
    const expired = signHs256Jwt(
      {
        sub: '11111111-1111-4111-8111-111111111111',
        aud: 'authenticated',
        exp: Math.floor(Date.now() / 1000) - 60,
      },
      secret,
    );
    await expect(service.verifyAccessToken(expired)).rejects.toThrow(UnauthorizedException);

    const tampered = signHs256Jwt(
      {
        sub: '11111111-1111-4111-8111-111111111111',
        aud: 'authenticated',
        exp: Math.floor(Date.now() / 1000) + 3600,
      },
      'wrong-secret',
    );
    await expect(service.verifyAccessToken(tampered)).rejects.toThrow(UnauthorizedException);
  });

  it('resolves SENIOR role with explicit non-inherited SeniorPermissionGrants only', async () => {
    const userId = '22222222-2222-4222-8222-222222222222';
    mockTx.profile.findUnique.mockResolvedValue({
      id: userId,
      fullName: 'Senior Riya',
      email: 'riya@koms.org',
      phone: '+919999999999',
      isActive: true,
    });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([
      {
        id: 'assign-1',
        organisationId: 'org-1',
        dojoId: 'dojo-1',
        role: { code: 'SENIOR', hierarchyRank: 3 },
        organisation: { id: 'org-1', name: 'KOMS India' },
        dojo: { id: 'dojo-1', name: 'Chennai Honbu', isActive: true },
      },
    ]);
    mockTx.seniorPermissionGrant.findMany.mockResolvedValue([
      { permission: { code: 'ATTENDANCE_MARK' } },
      { permission: { code: 'ATTENDANCE_VIEW' } },
    ]);

    const session = await service.resolveAuthoritativeSession(userId);
    expect(session.portalRole).toBe(PortalRole.SENIOR);
    expect(session.dojoId).toBe('dojo-1');
    expect(session.permissions).toEqual(['ATTENDANCE_MARK', 'ATTENDANCE_VIEW']);
    expect(session.assignments[0].permissions).toEqual(['ATTENDANCE_MARK', 'ATTENDANCE_VIEW']);
  });

  it('isolates per-dojo permissions across multi-dojo SENIOR assignments', async () => {
    const userId = '66666666-6666-4666-8666-666666666666';
    mockTx.profile.findUnique.mockResolvedValue({
      id: userId,
      fullName: 'Multi-Dojo Senior',
      email: 'senior-multi@koms.org',
      phone: null,
      isActive: true,
    });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([
      {
        id: 'assign-dojo-a',
        organisationId: 'org-1',
        dojoId: 'dojo-a',
        role: { code: 'SENIOR', hierarchyRank: 3 },
        organisation: { id: 'org-1', name: 'KOMS India' },
        dojo: { id: 'dojo-a', name: 'Dojo A', isActive: true },
      },
      {
        id: 'assign-dojo-b',
        organisationId: 'org-1',
        dojoId: 'dojo-b',
        role: { code: 'SENIOR', hierarchyRank: 3 },
        organisation: { id: 'org-1', name: 'KOMS India' },
        dojo: { id: 'dojo-b', name: 'Dojo B', isActive: true },
      },
    ]);
    mockTx.seniorPermissionGrant.findMany.mockImplementation(({ where }: { where: { dojoId: string } }) => {
      if (where.dojoId === 'dojo-a') {
        return Promise.resolve([{ permission: { code: 'ATTENDANCE_VIEW' } }]);
      }
      if (where.dojoId === 'dojo-b') {
        return Promise.resolve([
          { permission: { code: 'FEE_VIEW' } },
          { permission: { code: 'FEE_RECORD' } },
        ]);
      }
      return Promise.resolve([]);
    });

    const session = await service.resolveAuthoritativeSession(userId);
    expect(session.dojoId).toBe('dojo-a');
    expect(session.permissions).toEqual(['ATTENDANCE_VIEW']);
    expect(session.assignments[0].permissions).toEqual(['ATTENDANCE_VIEW']);
    expect(session.assignments[1].permissions).toEqual(['FEE_RECORD', 'FEE_VIEW']);
  });

  it('rejects STUDENT role assignment if no ACTIVE membership exists', async () => {
    const userId = '33333333-3333-4333-8333-333333333333';
    mockTx.profile.findUnique.mockResolvedValue({
      id: userId,
      fullName: 'Pending Applicant',
      email: 'pending@koms.org',
      phone: null,
      isActive: true,
    });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([
      {
        id: 'assign-2',
        organisationId: 'org-1',
        dojoId: 'dojo-1',
        role: { code: 'STUDENT', hierarchyRank: 4 },
        organisation: { id: 'org-1', name: 'KOMS India' },
        dojo: { id: 'dojo-1', name: 'Chennai Honbu', isActive: true },
      },
    ]);
    mockTx.membership.findFirst.mockResolvedValue(null);

    await expect(service.resolveAuthoritativeSession(userId)).rejects.toThrow(ForbiddenException);
  });

  it('fails cleanly with 503 when Supabase Auth is not configured', async () => {
    delete configValues.SUPABASE_URL;

    await expect(
      service.loginWithPassword({ identifier: 'sensei@koms.org', password: 'Password123!' }),
    ).rejects.toThrow(ServiceUnavailableException);
  });

  it('exchanges valid credentials with Supabase Auth and resolves portal role', async () => {
    const userId = '44444444-4444-4444-8444-444444444444';
    jest.spyOn(global, 'fetch').mockResolvedValue({
      ok: true,
      json: async () => ({
        access_token: 'jwt-access-token',
        refresh_token: 'jwt-refresh-token',
        token_type: 'bearer',
        expires_in: 3600,
        user: { id: userId, email: 'master@koms.org' },
      }),
    } as Response);

    mockTx.profile.findUnique.mockResolvedValue({
      id: userId,
      fullName: 'Sensei Arjun',
      email: 'master@koms.org',
      phone: '+919876543210',
      isActive: true,
    });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([
      {
        id: 'assign-3',
        organisationId: 'org-1',
        dojoId: 'dojo-1',
        role: { code: 'MASTER', hierarchyRank: 2 },
        organisation: { id: 'org-1', name: 'KOMS India' },
        dojo: { id: 'dojo-1', name: 'Chennai Honbu', isActive: true },
      },
    ]);
    mockTx.rolePermission.findMany.mockResolvedValue([
      { permission: { code: 'STUDENT_APPROVE' } },
    ]);

    const tokens = await service.loginWithPassword({
      identifier: 'master@koms.org',
      password: 'Password123!',
    });
    expect(tokens.accessToken).toBe('jwt-access-token');
    expect(tokens.session.portalRole).toBe(PortalRole.MASTER);
    expect(tokens.session.dojoName).toBe('Chennai Honbu');
  });

  it('verifies ECC P-256 (ES256) JWKS tokens using IEEE P1363 signature encoding', async () => {
    const { publicKey, privateKey } = generateKeyPairSync('ec', { namedCurve: 'P-256' });
    const jwk = publicKey.export({ format: 'jwk' }) as Record<string, unknown>;
    const kid = 'test-ecc-kid-1';

    jest.spyOn(global, 'fetch').mockResolvedValue({
      ok: true,
      json: async () => ({
        keys: [{ ...jwk, kid, alg: 'ES256', use: 'sig' }],
      }),
    } as Response);

    const header = Buffer.from(JSON.stringify({ alg: 'ES256', kid, typ: 'JWT' })).toString('base64url');
    const body = Buffer.from(
      JSON.stringify({
        sub: '55555555-5555-4555-8555-555555555555',
        aud: 'authenticated',
        exp: Math.floor(Date.now() / 1000) + 3600,
      }),
    ).toString('base64url');
    const sig = sign('sha256', Buffer.from(`${header}.${body}`), {
      key: privateKey,
      dsaEncoding: 'ieee-p1363',
    }).toString('base64url');

    const verified = await service.verifyAccessToken(`${header}.${body}.${sig}`);
    expect(verified.userId).toBe('55555555-5555-4555-8555-555555555555');
  });

  it('authenticates MASTER-KOMS accountCode via scrypt passwordHash and returns mustChangePassword=true', async () => {
    const { scryptSync } = await import('node:crypto');
    const salt = '00112233445566778899aabbccddeeff';
    const hash = `scrypt:${salt}:${scryptSync('TempPass!1', salt, 64).toString('hex')}`;
    const masterUserId = '77777777-7777-4777-8777-777777777777';

    mockTx.profile.findFirst.mockResolvedValue({
      id: masterUserId,
      email: 'master@koms.local',
      phone: '8838343872',
      passwordHash: hash,
      isActive: true,
    });
    mockTx.profile.findUnique.mockResolvedValue({
      id: masterUserId,
      fullName: 'Rubeshwaren',
      email: 'master@koms.local',
      phone: '8838343872',
      accountCode: 'MASTER-KOMS-000001',
      mustChangePassword: true,
      isActive: true,
    });
    mockTx.userRoleAssignment.findMany.mockResolvedValue([
      {
        id: 'assign-m1',
        organisationId: 'org-1',
        dojoId: 'dojo-1',
        organisation: { name: 'KOMS India', isActive: true },
        dojo: { name: 'Ranga Nagar Dojo', isActive: true },
        role: { code: 'MASTER', hierarchyRank: 2 },
      },
    ]);
    mockTx.rolePermission.findMany.mockResolvedValue([{ permission: { code: 'STUDENT_APPROVE' } }]);

    const tokens = await service.loginWithPassword({
      identifier: 'MASTER-KOMS-000001',
      password: 'TempPass!1',
    });

    expect(tokens.session.portalRole).toBe(PortalRole.MASTER);
    expect(tokens.session.accountCode).toBe('MASTER-KOMS-000001');
    expect(tokens.session.mustChangePassword).toBe(true);
  });

  it('rejects suspended/inactive account during login with ForbiddenException', async () => {
    mockTx.profile.findFirst.mockResolvedValue({
      id: '88888888-8888-4888-8888-888888888888',
      email: 'suspended@koms.local',
      phone: '9999999999',
      passwordHash: null,
      isActive: false,
    });

    await expect(
      service.loginWithPassword({ identifier: 'suspended@koms.local', password: 'Password123!' }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('changes password, clears mustChangePassword flag, and logs PASSWORD_CHANGED', async () => {
    const { scryptSync } = await import('node:crypto');
    const salt = '00112233445566778899aabbccddeeff';
    const hash = `scrypt:${salt}:${scryptSync('OldPass!12', salt, 64).toString('hex')}`;
    const userId = '77777777-7777-4777-8777-777777777777';

    mockTx.profile.findUnique.mockResolvedValue({
      id: userId,
      email: 'master@koms.local',
      passwordHash: hash,
      isActive: true,
    });

    const res = await service.changePassword(
      {
        userId,
        fullName: 'Rubeshwaren',
        email: 'master@koms.local',
        phone: null,
        portalRole: PortalRole.MASTER,
        organisationId: 'org-1',
        organisationName: 'KOMS India',
        dojoId: 'dojo-1',
        dojoName: 'Ranga Nagar Dojo',
        permissions: [],
        assignments: [],
      },
      { currentPassword: 'OldPass!12', newPassword: 'NewStrongPass!99' },
    );

    expect(res.success).toBe(true);
    expect(mockTx.profile.update).toHaveBeenCalledWith(
      expect.objectContaining({
        where: { id: userId },
        data: expect.objectContaining({ mustChangePassword: false }),
      }),
    );
    expect(mockTx.auditLog.create).toHaveBeenCalledTimes(1);
  });
});
