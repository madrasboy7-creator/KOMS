import {
  ForbiddenException,
  Injectable,
  ServiceUnavailableException,
  UnauthorizedException,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { createHmac, createPublicKey, JsonWebKey as NodeJsonWebKey, randomBytes, scryptSync, timingSafeEqual, verify } from 'node:crypto';
import { PrismaService } from '../database/prisma.service';
import {
  AuthTokensResponse,
  AuthUserSession,
  ChangePasswordRequestDto,
  ChangePasswordResponse,
  ForgotPasswordResponse,
  LoginRequestDto,
  LogoutResponse,
  RefreshTokenRequestDto,
  RoleAssignmentSummary,
} from './auth.dto';
import { PortalRole } from './portal-role.enum';

interface JwtHeader {
  alg?: string;
  kid?: string;
  typ?: string;
}

interface JwtPayload {
  sub?: string;
  email?: string;
  aud?: string | string[];
  exp?: number;
  iss?: string;
}

interface SupabaseTokenResponse {
  access_token?: string;
  refresh_token?: string;
  token_type?: string;
  expires_in?: number;
  expires_at?: number;
  user?: {
    id?: string;
    email?: string;
  };
  error?: string;
  error_description?: string;
  msg?: string;
}

interface JwkCacheEntry {
  fetchedAtMs: number;
  keys: Array<NodeJsonWebKey & { kid?: string; alg?: string }>;
}

const JWKS_CACHE_TTL_MS = 5 * 60 * 1000;

@Injectable()
export class AuthService {
  private jwksCache: JwkCacheEntry | null = null;

  constructor(
    private readonly configService: ConfigService,
    private readonly prismaService: PrismaService,
  ) {}

  isSupabaseConfigured(): boolean {
    return Boolean(this.configService.get<string>('SUPABASE_URL'));
  }

  private getSupabaseBaseUrl(): string {
    const url = this.configService.get<string>('SUPABASE_URL');
    if (!url) {
      throw new ServiceUnavailableException('Authentication service is not configured on this server');
    }
    return url.replace(/\/+$/, '');
  }

  private getSupabaseAnonKey(): string {
    const anonKey = this.configService.get<string>('SUPABASE_ANON_KEY');
    if (!anonKey) {
      throw new ServiceUnavailableException(
        'SUPABASE_ANON_KEY is not configured for password/token authentication',
      );
    }
    return anonKey;
  }

  private verifyScryptPassword(password: string, storedHash: string): boolean {
    const parts = storedHash.split(':');
    if (parts.length !== 3 || parts[0] !== 'scrypt') return false;
    const [, salt, expectedHex] = parts;
    const derived = scryptSync(password, salt, 64);
    const expected = Buffer.from(expectedHex, 'hex');
    return derived.length === expected.length && timingSafeEqual(derived, expected);
  }

  private hashScryptPassword(password: string): string {
    const salt = randomBytes(16).toString('hex');
    const derived = scryptSync(password, salt, 64).toString('hex');
    return `scrypt:${salt}:${derived}`;
  }

  private signLocalJwt(userId: string, expiresInSeconds = 3600): string {
    const secret =
      this.configService.get<string>('SUPABASE_JWT_SECRET') ||
      this.configService.get<string>('QR_SIGNING_SECRET');
    if (!secret) {
      throw new ServiceUnavailableException('JWT signing secret is not configured');
    }
    const audience = this.configService.get<string>('SUPABASE_JWT_AUDIENCE', 'authenticated');
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const payload = Buffer.from(
      JSON.stringify({
        sub: userId,
        aud: audience,
        exp: Math.floor(Date.now() / 1000) + expiresInSeconds,
      }),
    ).toString('base64url');
    const sig = createHmac('sha256', secret).update(`${header}.${payload}`).digest('base64url');
    return `${header}.${payload}.${sig}`;
  }

  async loginWithPassword(dto: LoginRequestDto): Promise<AuthTokensResponse> {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured for session resolution');
    }

    const identifier = dto.identifier.trim();
    const matchedProfile = await this.prismaService
      .withIdentityContext(
        { userId: '00000000-0000-0000-0000-000000000000', portalRole: PortalRole.GRAND_MASTER },
        async (tx) => {
          return tx.profile.findFirst({
            where: {
              OR: [
                { accountCode: { equals: identifier, mode: 'insensitive' } },
                { email: { equals: identifier.toLowerCase(), mode: 'insensitive' } },
                { phone: identifier },
              ],
            },
            select: { id: true, email: true, phone: true, passwordHash: true, isActive: true },
          });
        },
      )
      .catch(() => null);

    if (matchedProfile && !matchedProfile.isActive) {
      throw new ForbiddenException('Your account is inactive or suspended. Contact your administrator.');
    }

    if (matchedProfile?.passwordHash && this.verifyScryptPassword(dto.password, matchedProfile.passwordHash)) {
      const session = await this.resolveAuthoritativeSession(matchedProfile.id);
      const expiresInSeconds = 3600;
      const accessToken = this.signLocalJwt(matchedProfile.id, expiresInSeconds);
      return {
        accessToken,
        refreshToken: null,
        tokenType: 'bearer',
        expiresInSeconds,
        expiresAtEpochMs: Date.now() + expiresInSeconds * 1000,
        session,
      };
    }

    const supabaseUrl = this.getSupabaseBaseUrl();
    const anonKey = this.getSupabaseAnonKey();
    const resolvedEmail = matchedProfile?.email ?? (identifier.includes('@') ? identifier.toLowerCase() : null);
    const body = resolvedEmail
      ? { email: resolvedEmail.toLowerCase(), password: dto.password }
      : { phone: identifier, password: dto.password };

    const response = await fetch(`${supabaseUrl}/auth/v1/token?grant_type=password`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        apikey: anonKey,
      },
      body: JSON.stringify(body),
    });

    const payload = (await response.json().catch(() => ({}))) as SupabaseTokenResponse;
    if (!response.ok || !payload.access_token || !payload.user?.id) {
      throw new UnauthorizedException(
        payload.error_description || payload.msg || 'Invalid credentials',
      );
    }

    const session = await this.resolveAuthoritativeSession(payload.user.id);
    const expiresInSeconds = payload.expires_in ?? 3600;
    const expiresAtEpochMs = payload.expires_at
      ? payload.expires_at * 1000
      : Date.now() + expiresInSeconds * 1000;

    return {
      accessToken: payload.access_token,
      refreshToken: payload.refresh_token ?? null,
      tokenType: payload.token_type ?? 'bearer',
      expiresInSeconds,
      expiresAtEpochMs,
      session,
    };
  }

  async changePassword(
    session: AuthUserSession,
    dto: ChangePasswordRequestDto,
  ): Promise<ChangePasswordResponse> {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }

    return this.prismaService.withIdentityContext(
      { userId: session.userId, portalRole: session.portalRole },
      async (tx) => {
        const profile = await tx.profile.findUnique({
          where: { id: session.userId },
          select: { id: true, email: true, passwordHash: true, isActive: true },
        });
        if (!profile || !profile.isActive) {
          throw new ForbiddenException('Account is inactive');
        }

        let currentValid = false;
        if (profile.passwordHash) {
          currentValid = this.verifyScryptPassword(dto.currentPassword, profile.passwordHash);
        }
        if (!currentValid && this.isSupabaseConfigured()) {
          const supabaseUrl = this.getSupabaseBaseUrl();
          const anonKey = this.getSupabaseAnonKey();
          const res = await fetch(`${supabaseUrl}/auth/v1/token?grant_type=password`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', apikey: anonKey },
            body: JSON.stringify({ email: profile.email, password: dto.currentPassword }),
          }).catch(() => null);
          currentValid = Boolean(res?.ok);
        }

        if (!currentValid) {
          throw new UnauthorizedException('Current password is incorrect');
        }

        const newHash = this.hashScryptPassword(dto.newPassword);
        await tx.profile.update({
          where: { id: session.userId },
          data: { passwordHash: newHash, mustChangePassword: false },
        });

        const serviceRoleKey = this.configService.get<string>('SUPABASE_SERVICE_ROLE_KEY');
        const supabaseUrl = this.configService.get<string>('SUPABASE_URL')?.replace(/\/+$/, '');
        if (supabaseUrl && serviceRoleKey) {
          await fetch(`${supabaseUrl}/auth/v1/admin/users/${session.userId}`, {
            method: 'PUT',
            headers: {
              'Content-Type': 'application/json',
              apikey: serviceRoleKey,
              Authorization: `Bearer ${serviceRoleKey}`,
            },
            body: JSON.stringify({ password: dto.newPassword }),
          }).catch(() => undefined);
        }

        await tx.auditLog.create({
          data: {
            organisationId: session.organisationId,
            dojoId: session.dojoId,
            actorUserId: session.userId,
            actorRole: session.portalRole,
            action: 'PASSWORD_CHANGED',
            entityType: 'PROFILE',
            entityId: session.userId,
            metadata: {},
          },
        });

        return { success: true, message: 'Password updated successfully.' };
      },
    );
  }

  async refreshSession(dto: RefreshTokenRequestDto): Promise<AuthTokensResponse> {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured for session resolution');
    }

    const supabaseUrl = this.getSupabaseBaseUrl();
    const anonKey = this.getSupabaseAnonKey();

    const response = await fetch(`${supabaseUrl}/auth/v1/token?grant_type=refresh_token`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        apikey: anonKey,
      },
      body: JSON.stringify({ refresh_token: dto.refreshToken }),
    });

    const payload = (await response.json().catch(() => ({}))) as SupabaseTokenResponse;
    if (!response.ok || !payload.access_token || !payload.user?.id) {
      throw new UnauthorizedException('Session has expired. Please log in again.');
    }

    const session = await this.resolveAuthoritativeSession(payload.user.id);
    const expiresInSeconds = payload.expires_in ?? 3600;
    const expiresAtEpochMs = payload.expires_at
      ? payload.expires_at * 1000
      : Date.now() + expiresInSeconds * 1000;

    return {
      accessToken: payload.access_token,
      refreshToken: payload.refresh_token ?? dto.refreshToken,
      tokenType: payload.token_type ?? 'bearer',
      expiresInSeconds,
      expiresAtEpochMs,
      session,
    };
  }

  async logout(accessToken?: string): Promise<LogoutResponse> {
    const supabaseUrl = this.configService.get<string>('SUPABASE_URL')?.replace(/\/+$/, '');
    const anonKey = this.configService.get<string>('SUPABASE_ANON_KEY');

    if (supabaseUrl && anonKey && accessToken) {
      await fetch(`${supabaseUrl}/auth/v1/logout`, {
        method: 'POST',
        headers: {
          apikey: anonKey,
          Authorization: `Bearer ${accessToken}`,
        },
      }).catch(() => undefined);
    }

    return {
      success: true,
      message: 'Session cleared successfully',
    };
  }

  async requestPasswordReset(email: string): Promise<ForgotPasswordResponse> {
    const supabaseUrl = this.getSupabaseBaseUrl();
    const anonKey = this.getSupabaseAnonKey();

    const response = await fetch(`${supabaseUrl}/auth/v1/recover`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        apikey: anonKey,
      },
      body: JSON.stringify({ email: email.trim().toLowerCase() }),
    });

    if (!response.ok) {
      throw new ServiceUnavailableException('Unable to initiate password recovery at this time');
    }

    return {
      success: true,
      message: 'If an account matches this email, password reset instructions have been sent.',
    };
  }

  async registerDeviceToken(
    userId: string,
    portalRole: PortalRole,
    fcmToken: string,
    platform = 'ANDROID',
  ): Promise<{ registered: boolean }> {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }
    return this.prismaService.withIdentityContext({ userId, portalRole }, async (tx) => {
      await tx.deviceToken.upsert({
        where: { fcmToken },
        update: { userId, platform, isActive: true, lastSeenAt: new Date() },
        create: { userId, platform, fcmToken, isActive: true },
      });
      return { registered: true };
    });
  }

  async verifyAccessToken(token: string): Promise<{ userId: string }> {
    const parts = token.split('.');
    if (parts.length !== 3) {
      throw new UnauthorizedException('Malformed authentication token');
    }

    const [encodedHeader, encodedPayload, encodedSignature] = parts;
    const header = this.decodeJsonPart<JwtHeader>(encodedHeader);
    const payload = this.decodeJsonPart<JwtPayload>(encodedPayload);

    if (!payload.sub) {
      throw new UnauthorizedException('Token missing subject claim');
    }

    const nowSec = Math.floor(Date.now() / 1000);
    if (typeof payload.exp === 'number' && payload.exp <= nowSec) {
      throw new UnauthorizedException('Authentication token has expired');
    }

    const expectedAudience = this.configService.get<string>(
      'SUPABASE_JWT_AUDIENCE',
      'authenticated',
    );
    if (payload.aud) {
      const audiences = Array.isArray(payload.aud) ? payload.aud : [payload.aud];
      if (!audiences.includes(expectedAudience)) {
        throw new UnauthorizedException('Invalid token audience');
      }
    }

    const signingInput = `${encodedHeader}.${encodedPayload}`;
    const jwtSecret =
      this.configService.get<string>('SUPABASE_JWT_SECRET') ||
      this.configService.get<string>('QR_SIGNING_SECRET');

    if (header.alg === 'HS256') {
      if (!jwtSecret) {
        await this.verifyViaSupabaseUserEndpoint(token, payload.sub);
        return { userId: payload.sub };
      }

      const expectedSig = createHmac('sha256', jwtSecret).update(signingInput).digest();
      const actualSig = Buffer.from(encodedSignature, 'base64url');
      if (expectedSig.length !== actualSig.length || !timingSafeEqual(expectedSig, actualSig)) {
        throw new UnauthorizedException('Invalid token signature');
      }
      return { userId: payload.sub };
    }

    if (header.alg === 'RS256' || header.alg === 'ES256') {
      const verified = await this.verifyAsymmetricJwt(
        signingInput,
        encodedSignature,
        header.alg,
        header.kid,
      );
      if (!verified) {
        throw new UnauthorizedException('Invalid token signature');
      }
      return { userId: payload.sub };
    }

    throw new UnauthorizedException('Unsupported token signing algorithm');
  }

  async resolveAuthoritativeSession(userId: string): Promise<AuthUserSession> {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured for session resolution');
    }

    // Use a non-PUBLIC portal context with userId set so RLS permits reading only this user's own
    // profile, active role assignments, active membership, and explicit Senior grants.
    return this.prismaService.withIdentityContext(
      {
        userId,
        portalRole: PortalRole.STUDENT,
      },
      async (tx) => {
        const profile = await tx.profile.findUnique({
          where: { id: userId },
          select: {
            id: true,
            fullName: true,
            email: true,
            phone: true,
            accountCode: true,
            avatarUrl: true,
            mustChangePassword: true,
            isActive: true,
          },
        });

        if (!profile || !profile.isActive) {
          throw new ForbiddenException('User profile is inactive or not provisioned');
        }

        const rawAssignments = await tx.userRoleAssignment.findMany({
          where: {
            userId,
            isActive: true,
            revokedAt: null,
            organisation: { isActive: true },
          },
          include: {
            role: true,
            organisation: { select: { id: true, name: true } },
            dojo: { select: { id: true, name: true, isActive: true } },
          },
          orderBy: [{ role: { hierarchyRank: 'asc' } }, { assignedAt: 'asc' }],
        });

        const validAssignments: RoleAssignmentSummary[] = [];

        for (const item of rawAssignments) {
          if (item.dojoId && (!item.dojo || !item.dojo.isActive)) {
            continue;
          }

          const portalRole = item.role.code as unknown as PortalRole;
          if (portalRole === PortalRole.STUDENT) {
            if (!item.dojoId) continue;
            const activeMembership = await tx.membership.findFirst({
              where: {
                userId,
                organisationId: item.organisationId,
                dojoId: item.dojoId,
                status: 'ACTIVE',
              },
              select: { id: true },
            });
            if (!activeMembership) {
              continue;
            }
          }

          validAssignments.push({
            assignmentId: item.id,
            portalRole,
            organisationId: item.organisationId,
            organisationName: item.organisation.name,
            dojoId: item.dojoId,
            dojoName: item.dojo?.name ?? null,
            hierarchyRank: item.role.hierarchyRank,
          });
        }

        if (validAssignments.length === 0) {
          throw new ForbiddenException(
            'No active portal role assigned. Pending student applications require Dojo Master approval.',
          );
        }

        const now = new Date();
        for (const assignment of validAssignments) {
          if (assignment.portalRole === PortalRole.SENIOR && assignment.dojoId) {
            const grants = await tx.seniorPermissionGrant.findMany({
              where: {
                organisationId: assignment.organisationId,
                dojoId: assignment.dojoId,
                seniorUserId: userId,
                isActive: true,
                revokedAt: null,
                OR: [{ expiresAt: null }, { expiresAt: { gt: now } }],
              },
              include: {
                permission: { select: { code: true } },
              },
            });
            assignment.permissions = [...new Set(grants.map((grant) => grant.permission.code))].sort();
          }
        }

        const primary = validAssignments[0];
        let permissions: string[] = [];

        if (primary.portalRole === PortalRole.SENIOR && primary.dojoId) {
          permissions = primary.permissions ?? [];
        } else {
          const rolePermissions = await tx.rolePermission.findMany({
            where: {
              role: {
                code: primary.portalRole as unknown as
                  | 'GRAND_MASTER'
                  | 'MASTER'
                  | 'SENIOR'
                  | 'STUDENT',
              },
            },
            include: { permission: { select: { code: true } } },
          });
          permissions = rolePermissions.map((rp) => rp.permission.code).sort();
        }

        return {
          userId: profile.id,
          fullName: profile.fullName,
          email: profile.email,
          phone: profile.phone,
          accountCode: profile.accountCode ?? null,
          avatarUrl: profile.avatarUrl ?? null,
          mustChangePassword: profile.mustChangePassword ?? false,
          accountStatus: profile.isActive ? 'ACTIVE' : 'INACTIVE',
          portalRole: primary.portalRole,
          organisationId: primary.organisationId,
          organisationName: primary.organisationName,
          dojoId: primary.dojoId,
          dojoName: primary.dojoName,
          permissions,
          assignments: validAssignments,
        };
      },
    );
  }

  private decodeJsonPart<T>(encoded: string): T {
    try {
      const json = Buffer.from(encoded, 'base64url').toString('utf8');
      return JSON.parse(json) as T;
    } catch {
      throw new UnauthorizedException('Malformed JWT payload');
    }
  }

  private async verifyViaSupabaseUserEndpoint(token: string, expectedSub: string): Promise<void> {
    const supabaseUrl = this.getSupabaseBaseUrl();
    const anonKey = this.getSupabaseAnonKey();

    const response = await fetch(`${supabaseUrl}/auth/v1/user`, {
      method: 'GET',
      headers: {
        apikey: anonKey,
        Authorization: `Bearer ${token}`,
      },
    });

    if (!response.ok) {
      throw new UnauthorizedException('Authentication token is invalid or expired');
    }

    const user = (await response.json().catch(() => ({}))) as { id?: string };
    if (!user.id || user.id !== expectedSub) {
      throw new UnauthorizedException('Token subject mismatch');
    }
  }

  private async verifyAsymmetricJwt(
    signingInput: string,
    encodedSignature: string,
    alg: 'RS256' | 'ES256',
    kid?: string,
  ): Promise<boolean> {
    let keys = await this.getJwksKeys();
    if (kid && !keys.some((key) => key.kid === kid)) {
      keys = await this.getJwksKeys(true);
    }
    const matchingKeys = kid ? keys.filter((key) => key.kid === kid) : keys;
    const signature = Buffer.from(encodedSignature, 'base64url');
    const data = Buffer.from(signingInput);

    for (const jwk of matchingKeys) {
      try {
        const publicKey = createPublicKey({ key: jwk, format: 'jwk' });
        const verifyKey =
          alg === 'ES256'
            ? { key: publicKey, dsaEncoding: 'ieee-p1363' as const }
            : publicKey;
        if (verify('sha256', data, verifyKey, signature)) {
          return true;
        }
      } catch {
        // Try next key in JWKS
      }
    }

    return false;
  }

  private async getJwksKeys(
    forceRefresh = false,
  ): Promise<Array<NodeJsonWebKey & { kid?: string; alg?: string }>> {
    if (!forceRefresh && this.jwksCache && Date.now() - this.jwksCache.fetchedAtMs < JWKS_CACHE_TTL_MS) {
      return this.jwksCache.keys;
    }

    const supabaseUrl = this.getSupabaseBaseUrl();
    const response = await fetch(`${supabaseUrl}/auth/v1/.well-known/jwks.json`);
    if (!response.ok) {
      throw new UnauthorizedException('Unable to fetch token verification keys');
    }

    const data = (await response.json()) as {
      keys?: Array<NodeJsonWebKey & { kid?: string; alg?: string }>;
    };
    const keys = data.keys ?? [];
    this.jwksCache = { fetchedAtMs: Date.now(), keys };
    return keys;
  }
}
