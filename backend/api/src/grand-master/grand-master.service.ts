import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Injectable,
  NotFoundException,
  Optional,
  ServiceUnavailableException,
} from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { AuthUserSession } from '../auth/auth.dto';
import { computeAttendanceStats } from '../common/student-management.helpers';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { FcmDispatcherService } from './fcm-dispatcher.service';
import {
  AnalyticsFilterQueryDto,
  AnnouncementStatusValue,
  CreateDojoDto,
  CreateGrandMasterAnnouncementDto,
  CreateMasterAssignmentDto,
  EligibleMastersQueryDto,
  GrandMasterAnnouncementQueryDto,
  GrandMasterAuditQueryDto,
  GrandMasterDojoQueryDto,
  MasterDirectoryQueryDto,
  ReassignMasterDto,
  RevokeMasterAssignmentDto,
  UpdateDojoDto,
  UpdateDojoStatusDto,
  UpdateGrandMasterAnnouncementDto,
  UpdateOrganisationDto,
  UpdateOrganisationSettingsDto,
} from './grand-master.dto';

const REDACTED_KEYS = new Set([
  'password',
  'passwordhash',
  'token',
  'accesstoken',
  'refreshtoken',
  'fcmtoken',
  'secret',
  'apikey',
  'authorization',
  'cookie',
  'servicerolekey',
]);

@Injectable()
export class GrandMasterService {
  constructor(
    private readonly prismaService: PrismaService,
    @Optional() private readonly fcmDispatcherService?: FcmDispatcherService,
  ) {}

  private ensureDatabaseConfigured(): void {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }
  }

  private sanitizeMetadata(input: Record<string, unknown>): Prisma.InputJsonValue {
    const clean = (value: unknown): unknown => {
      if (Array.isArray(value)) {
        return value.map(clean);
      }
      if (value && typeof value === 'object') {
        const result: Record<string, unknown> = {};
        for (const [key, val] of Object.entries(value as Record<string, unknown>)) {
          if (REDACTED_KEYS.has(key.toLowerCase().replace(/[^a-z]/g, ''))) {
            result[key] = '[REDACTED]';
          } else {
            result[key] = clean(val);
          }
        }
        return result;
      }
      return value;
    };
    return clean(input) as Prisma.InputJsonValue;
  }

  private parsePagination(page?: number, limit?: number) {
    const safePage = Math.max(1, page ?? 1);
    const safeLimit = Math.min(100, Math.max(1, limit ?? 20));
    return { page: safePage, limit: safeLimit, skip: (safePage - 1) * safeLimit };
  }

  private async withGrandMasterContext<T>(
    session: AuthUserSession,
    fn: (tx: Prisma.TransactionClient, orgId: string) => Promise<T>,
  ): Promise<T> {
    this.ensureDatabaseConfigured();

    if (session.portalRole !== PortalRole.GRAND_MASTER) {
      throw new ForbiddenException('Grand Master authority is required for this resource');
    }

    const gmAssignment = session.assignments.find(
      (a) => a.portalRole === PortalRole.GRAND_MASTER && a.dojoId === null,
    );
    const orgId = gmAssignment?.organisationId ?? session.organisationId;
    if (!orgId) {
      throw new ForbiddenException('No active Grand Master organisation scope found');
    }

    return this.prismaService.withIdentityContext(
      {
        userId: session.userId,
        portalRole: PortalRole.GRAND_MASTER,
        organisationId: orgId,
        dojoId: null,
      },
      async (tx) => {
        const activeRole = await tx.userRoleAssignment.findFirst({
          where: {
            userId: session.userId,
            organisationId: orgId,
            dojoId: null,
            isActive: true,
            revokedAt: null,
            role: { code: 'GRAND_MASTER' },
          },
          select: { id: true },
        });
        if (!activeRole) {
          throw new ForbiddenException(
            'Active Grand Master assignment for this organisation could not be verified',
          );
        }
        return fn(tx, orgId);
      },
    );
  }

  private async recordAudit(
    tx: Prisma.TransactionClient,
    session: AuthUserSession,
    orgId: string,
    dojoId: string | null,
    action: string,
    entityType: string,
    entityId: string | null,
    metadata: Record<string, unknown>,
  ): Promise<void> {
    await tx.auditLog.create({
      data: {
        organisationId: orgId,
        dojoId,
        actorUserId: session.userId,
        actorRole: PortalRole.GRAND_MASTER,
        action,
        entityType,
        entityId,
        metadata: this.sanitizeMetadata(metadata),
      },
    });
  }

  private toPaise(value: unknown): bigint {
    if (value === null || value === undefined) return 0n;
    const str = String(value);
    const [whole, frac = ''] = str.split('.');
    const padded = (frac + '00').slice(0, 2);
    const sign = whole.startsWith('-') ? -1n : 1n;
    const absWhole = BigInt(whole.replace('-', '') || '0');
    return sign * (absWhole * 100n + BigInt(padded));
  }

  private formatPaise(paise: bigint): string {
    const sign = paise < 0n ? '-' : '';
    const abs = paise < 0n ? -paise : paise;
    return `${sign}${abs / 100n}.${(abs % 100n).toString().padStart(2, '0')}`;
  }

  // ==========================================================================
  // DASHBOARD
  // ==========================================================================

  async getDashboard(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const now = new Date();
      const sixMonthsAgo = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - 5, 1));

      const [
        organisation,
        totalDojos,
        activeDojos,
        inactiveDojos,
        activeStudents,
        totalStudents,
        pendingApplications,
        totalMasters,
        totalSeniors,
        upcomingEvents,
        recentDojos,
        recentMasterAssignments,
        recentAnnouncements,
        recentAudits,
        dojoStudentGroups,
        allDojos,
        attendanceGroups,
        feeGroups,
        monthlyMemberships,
      ] = await Promise.all([
        tx.organisation.findUnique({ where: { id: orgId } }),
        tx.dojo.count({ where: { organisationId: orgId } }),
        tx.dojo.count({ where: { organisationId: orgId, isActive: true } }),
        tx.dojo.count({ where: { organisationId: orgId, isActive: false } }),
        tx.membership.count({ where: { organisationId: orgId, status: 'ACTIVE' } }),
        tx.membership.count({ where: { organisationId: orgId } }),
        tx.studentApplication.count({
          where: { organisationId: orgId, status: 'PENDING' },
        }),
        tx.userRoleAssignment.count({
          where: {
            organisationId: orgId,
            isActive: true,
            revokedAt: null,
            role: { code: 'MASTER' },
          },
        }),
        tx.userRoleAssignment.count({
          where: {
            organisationId: orgId,
            isActive: true,
            revokedAt: null,
            role: { code: 'SENIOR' },
          },
        }),
        tx.event.count({
          where: { organisationId: orgId, startsAt: { gte: now } },
        }),
        tx.dojo.findMany({
          where: { organisationId: orgId },
          orderBy: { createdAt: 'desc' },
          take: 5,
          select: { id: true, name: true, code: true, city: true, isActive: true, createdAt: true },
        }),
        tx.userRoleAssignment.findMany({
          where: { organisationId: orgId, role: { code: 'MASTER' } },
          orderBy: { assignedAt: 'desc' },
          take: 5,
          include: {
            user: { select: { id: true, fullName: true } },
            dojo: { select: { id: true, name: true, code: true } },
          },
        }),
        tx.announcement.findMany({
          where: { organisationId: orgId },
          orderBy: { createdAt: 'desc' },
          take: 5,
          select: {
            id: true,
            title: true,
            category: true,
            status: true,
            isPublic: true,
            publishedAt: true,
            createdAt: true,
          },
        }),
        tx.auditLog.findMany({
          where: { organisationId: orgId },
          orderBy: { createdAt: 'desc' },
          take: 10,
          include: {
            actor: { select: { fullName: true } },
            dojo: { select: { name: true, code: true } },
          },
        }),
        tx.membership.groupBy({
          by: ['dojoId'],
          where: { organisationId: orgId, status: 'ACTIVE' },
          _count: { _all: true },
        }),
        tx.dojo.findMany({
          where: { organisationId: orgId },
          select: { id: true, name: true, code: true, isActive: true },
          orderBy: { name: 'asc' },
        }),
        tx.attendanceRecord.groupBy({
          by: ['dojoId', 'status'],
          where: { organisationId: orgId },
          _count: { _all: true },
        }),
        tx.feeAssessment.groupBy({
          by: ['status'],
          where: { organisationId: orgId },
          _count: { _all: true },
          _sum: {
            amountDueInr: true,
            amountReceivedInr: true,
            outstandingBalanceInr: true,
          },
        }),
        tx.membership.findMany({
          where: { organisationId: orgId, joinedAt: { gte: sixMonthsAgo } },
          select: { joinedAt: true },
        }),
      ]);

      if (!organisation) {
        throw new NotFoundException('Organisation not found');
      }

      const studentByDojo = new Map(dojoStudentGroups.map((g) => [g.dojoId, g._count._all]));
      const attendanceRecordsByDojo = new Map<string, Array<{ status: string }>>();
      const orgAllAttendance: Array<{ status: string }> = [];
      for (const row of attendanceGroups) {
        const entry = attendanceRecordsByDojo.get(row.dojoId) ?? [];
        for (let i = 0; i < row._count._all; i += 1) {
          entry.push({ status: row.status });
          orgAllAttendance.push({ status: row.status });
        }
        attendanceRecordsByDojo.set(row.dojoId, entry);
      }
      const orgAttStats = computeAttendanceStats(orgAllAttendance);

      const growthBuckets = new Map<string, number>();
      for (let i = 5; i >= 0; i--) {
        const d = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - i, 1));
        growthBuckets.set(d.toISOString().slice(0, 7), 0);
      }
      for (const m of monthlyMemberships) {
        const key = m.joinedAt.toISOString().slice(0, 7);
        if (growthBuckets.has(key)) {
          growthBuckets.set(key, (growthBuckets.get(key) ?? 0) + 1);
        }
      }

      const feeCounts = { PAID: 0, PENDING: 0, PARTIAL: 0, WAIVED: 0 };
      let totalDuePaise = 0n;
      let totalReceivedPaise = 0n;
      let totalOutstandingPaise = 0n;
      for (const fg of feeGroups) {
        feeCounts[fg.status] = fg._count._all;
        totalDuePaise += this.toPaise(fg._sum.amountDueInr);
        totalReceivedPaise += this.toPaise(fg._sum.amountReceivedInr);
        totalOutstandingPaise += this.toPaise(fg._sum.outstandingBalanceInr);
      }

      return {
        organisation: {
          id: organisation.id,
          name: organisation.name,
          slug: organisation.slug,
          shortName: organisation.shortName,
          motto: organisation.motto,
          logoUrl: organisation.logoUrl,
          contactEmail: organisation.contactEmail,
          officialPhone: organisation.officialPhone,
          isActive: organisation.isActive,
        },
        stats: {
          totalDojos,
          activeDojos,
          inactiveDojos,
          activeStudents,
          totalStudents,
          totalMasters,
          totalSeniors,
          pendingApplications,
          upcomingEvents,
          overallAttendancePercent: orgAttStats.attendancePercentage,
        },
        analytics: {
          monthlyGrowth: Array.from(growthBuckets.entries()).map(([month, count]) => ({
            month,
            newMembers: count,
          })),
          dojoDistribution: allDojos.map((d) => {
            const attStats = computeAttendanceStats(attendanceRecordsByDojo.get(d.id) ?? []);
            return {
              dojoId: d.id,
              dojoName: d.name,
              dojoCode: d.code,
              isActive: d.isActive,
              activeStudents: studentByDojo.get(d.id) ?? 0,
              attendancePercent: attStats.attendancePercentage,
            };
          }),
          feeSummary: {
            currencyCode: 'INR',
            totalDueInr: this.formatPaise(totalDuePaise),
            totalReceivedInr: this.formatPaise(totalReceivedPaise),
            totalOutstandingInr: this.formatPaise(totalOutstandingPaise),
            paidCount: feeCounts.PAID,
            pendingCount: feeCounts.PENDING,
            partialCount: feeCounts.PARTIAL,
            waivedCount: feeCounts.WAIVED,
          },
        },
        recentActivity: {
          dojos: recentDojos.map((d) => ({
            id: d.id,
            name: d.name,
            code: d.code,
            city: d.city,
            isActive: d.isActive,
            createdAt: d.createdAt.toISOString(),
          })),
          masterAssignments: recentMasterAssignments.map((a) => ({
            assignmentId: a.id,
            masterUserId: a.user.id,
            masterName: a.user.fullName,
            dojoId: a.dojo?.id ?? null,
            dojoName: a.dojo?.name ?? null,
            dojoCode: a.dojo?.code ?? null,
            isActive: a.isActive && a.revokedAt === null,
            assignedAt: a.assignedAt.toISOString(),
          })),
          announcements: recentAnnouncements.map((a) => ({
            id: a.id,
            title: a.title,
            category: a.category,
            status: a.status,
            isPublic: a.isPublic,
            publishedAt: a.publishedAt.toISOString(),
          })),
          auditLogs: recentAudits.map((log) => ({
            id: log.id,
            action: log.action,
            entityType: log.entityType,
            actorName: log.actor?.fullName ?? 'System',
            actorRole: log.actorRole,
            dojoName: log.dojo?.name ?? null,
            createdAt: log.createdAt.toISOString(),
          })),
        },
      };
    });
  }

  // ==========================================================================
  // ORGANISATION PROFILE
  // ==========================================================================

  async getOrganisation(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const org = await tx.organisation.findUnique({ where: { id: orgId } });
      if (!org) throw new NotFoundException('Organisation not found');
      return this.mapOrganisation(org);
    });
  }

  async updateOrganisation(session: AuthUserSession, dto: UpdateOrganisationDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.organisation.findUnique({ where: { id: orgId } });
      if (!existing) throw new NotFoundException('Organisation not found');

      const updated = await tx.organisation.update({
        where: { id: orgId },
        data: {
          ...(dto.name !== undefined ? { name: dto.name } : {}),
          ...(dto.shortName !== undefined ? { shortName: dto.shortName } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.karateStyle !== undefined ? { karateStyle: dto.karateStyle } : {}),
          ...(dto.kobudoAffiliation !== undefined
            ? { kobudoAffiliation: dto.kobudoAffiliation }
            : {}),
          ...(dto.motto !== undefined ? { motto: dto.motto } : {}),
          ...(dto.primaryContact !== undefined ? { primaryContact: dto.primaryContact } : {}),
          ...(dto.contactEmail !== undefined ? { contactEmail: dto.contactEmail } : {}),
          ...(dto.officialPhone !== undefined ? { officialPhone: dto.officialPhone } : {}),
          ...(dto.officialAddress !== undefined ? { officialAddress: dto.officialAddress } : {}),
          ...(dto.website !== undefined ? { website: dto.website } : {}),
          ...(dto.logoUrl !== undefined ? { logoUrl: dto.logoUrl } : {}),
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        null,
        'ORGANISATION_UPDATED',
        'ORGANISATION',
        orgId,
        { updatedFields: Object.keys(dto) },
      );

      return this.mapOrganisation(updated);
    });
  }

  private mapOrganisation(org: {
    id: string;
    name: string;
    slug: string;
    shortName: string | null;
    description: string | null;
    karateStyle: string | null;
    kobudoAffiliation: string | null;
    motto: string | null;
    primaryContact: string | null;
    contactEmail: string | null;
    officialPhone: string | null;
    officialAddress: string | null;
    website: string | null;
    logoUrl: string | null;
    isActive: boolean;
    createdAt: Date;
    updatedAt: Date;
  }) {
    return {
      id: org.id,
      name: org.name,
      slug: org.slug,
      shortName: org.shortName,
      description: org.description,
      karateStyle: org.karateStyle,
      kobudoAffiliation: org.kobudoAffiliation,
      motto: org.motto,
      primaryContact: org.primaryContact,
      contactEmail: org.contactEmail,
      officialPhone: org.officialPhone,
      officialAddress: org.officialAddress,
      website: org.website,
      logoUrl: org.logoUrl,
      isActive: org.isActive,
      createdAt: org.createdAt.toISOString(),
      updatedAt: org.updatedAt.toISOString(),
    };
  }

  // ==========================================================================
  // DOJO MANAGEMENT
  // ==========================================================================

  async listDojos(session: AuthUserSession, query: GrandMasterDojoQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const { page, limit, skip } = this.parsePagination(query.page, query.limit);
      const q = query.q?.trim();
      const where: Prisma.DojoWhereInput = {
        organisationId: orgId,
        ...(query.status === 'active'
          ? { isActive: true }
          : query.status === 'inactive'
            ? { isActive: false }
            : {}),
        ...(q
          ? {
              OR: [
                { name: { contains: q, mode: 'insensitive' } },
                { code: { contains: q, mode: 'insensitive' } },
                { city: { contains: q, mode: 'insensitive' } },
                ...(q.match(/^[0-9a-f-]{36}$/i) ? [{ id: q }] : []),
              ],
            }
          : {}),
      };

      const orderBy: Prisma.DojoOrderByWithRelationInput =
        query.sort === 'name_desc'
          ? { name: 'desc' }
          : query.sort === 'newest'
            ? { createdAt: 'desc' }
            : query.sort === 'oldest'
              ? { createdAt: 'asc' }
              : query.sort === 'code_asc'
                ? { code: 'asc' }
                : { name: 'asc' };

      const [total, dojos] = await Promise.all([
        tx.dojo.count({ where }),
        tx.dojo.findMany({ where, orderBy, skip, take: limit }),
      ]);

      const dojoIds = dojos.map((d) => d.id);
      const [studentCounts, masterAssignments] = dojoIds.length
        ? await Promise.all([
            tx.membership.groupBy({
              by: ['dojoId'],
              where: { organisationId: orgId, dojoId: { in: dojoIds }, status: 'ACTIVE' },
              _count: { _all: true },
            }),
            tx.userRoleAssignment.findMany({
              where: {
                organisationId: orgId,
                dojoId: { in: dojoIds },
                isActive: true,
                revokedAt: null,
                role: { code: 'MASTER' },
              },
              include: { user: { select: { id: true, fullName: true } } },
              orderBy: { assignedAt: 'asc' },
            }),
          ])
        : [[], []];

      const studentMap = new Map(studentCounts.map((s) => [s.dojoId, s._count._all]));
      const masterMap = new Map<string, { id: string; fullName: string }>();
      for (const ma of masterAssignments) {
        if (ma.dojoId && !masterMap.has(ma.dojoId)) {
          masterMap.set(ma.dojoId, ma.user);
        }
      }

      return {
        items: dojos.map((d) => {
          const master = masterMap.get(d.id) ?? null;
          return {
            id: d.id,
            name: d.name,
            code: d.code,
            branchIdentifier: d.branchIdentifier,
            address: d.address,
            city: d.city,
            district: d.district,
            state: d.state,
            pinCode: d.pinCode,
            country: d.country,
            contactNumber: d.contactNumber,
            email: d.email,
            coverImageUrl: d.coverImageUrl,
            trainingInfo: d.trainingInfo,
            isActive: d.isActive,
            activeStudentCount: studentMap.get(d.id) ?? 0,
            assignedMasterId: master?.id ?? null,
            assignedMasterName: master?.fullName ?? null,
            createdAt: d.createdAt.toISOString(),
            updatedAt: d.updatedAt.toISOString(),
          };
        }),
        page,
        limit,
        total,
        hasMore: skip + dojos.length < total,
      };
    });
  }

  async createDojo(session: AuthUserSession, dto: CreateDojoDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const code = dto.code.trim().toUpperCase();
      const duplicate = await tx.dojo.findUnique({
        where: { organisationId_code: { organisationId: orgId, code } },
        select: { id: true },
      });
      if (duplicate) {
        throw new ConflictException(`A dojo with code "${code}" already exists in this organisation`);
      }

      const dojo = await tx.dojo.create({
        data: {
          organisationId: orgId,
          name: dto.name,
          code,
          branchIdentifier: dto.branchIdentifier ?? null,
          address: dto.address ?? null,
          city: dto.city ?? null,
          district: dto.district ?? null,
          state: dto.state ?? null,
          pinCode: dto.pinCode ?? null,
          country: dto.country ?? 'India',
          contactNumber: dto.contactNumber ?? null,
          email: dto.email ?? null,
          coverImageUrl: dto.coverImageUrl ?? null,
          trainingInfo: dto.trainingInfo ?? null,
          isActive: dto.isActive ?? true,
        },
      });

      await tx.dojoSetting.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          timezone: 'Asia/Kolkata',
          currencyCode: 'INR',
          attendanceGraceMinutes: 15,
          allowPublicRegistration: dto.isActive ?? true,
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        dojo.id,
        'DOJO_CREATED',
        'DOJO',
        dojo.id,
        { name: dojo.name, code: dojo.code, city: dojo.city, isActive: dojo.isActive },
      );

      return {
        id: dojo.id,
        name: dojo.name,
        code: dojo.code,
        branchIdentifier: dojo.branchIdentifier,
        address: dojo.address,
        city: dojo.city,
        district: dojo.district,
        state: dojo.state,
        pinCode: dojo.pinCode,
        country: dojo.country,
        contactNumber: dojo.contactNumber,
        email: dojo.email,
        coverImageUrl: dojo.coverImageUrl,
        trainingInfo: dojo.trainingInfo,
        isActive: dojo.isActive,
        activeStudentCount: 0,
        assignedMasterId: null,
        assignedMasterName: null,
        createdAt: dojo.createdAt.toISOString(),
        updatedAt: dojo.updatedAt.toISOString(),
      };
    });
  }

  async getDojoDetail(session: AuthUserSession, dojoId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const dojo = await tx.dojo.findFirst({
        where: { id: dojoId, organisationId: orgId },
      });
      if (!dojo) throw new NotFoundException('Dojo not found in this organisation');

      const [
        activeStudents,
        totalStudents,
        pendingApplications,
        activeSeniors,
        masterAssignments,
        attendanceGroups,
        feeGroups,
        recentAudits,
      ] = await Promise.all([
        tx.membership.count({ where: { organisationId: orgId, dojoId, status: 'ACTIVE' } }),
        tx.membership.count({ where: { organisationId: orgId, dojoId } }),
        tx.studentApplication.count({
          where: { organisationId: orgId, dojoId, status: 'PENDING' },
        }),
        tx.userRoleAssignment.count({
          where: {
            organisationId: orgId,
            dojoId,
            isActive: true,
            revokedAt: null,
            role: { code: 'SENIOR' },
          },
        }),
        tx.userRoleAssignment.findMany({
          where: {
            organisationId: orgId,
            dojoId,
            isActive: true,
            revokedAt: null,
            role: { code: 'MASTER' },
          },
          include: { user: { select: { id: true, fullName: true, email: true, phone: true } } },
          orderBy: { assignedAt: 'asc' },
        }),
        tx.attendanceRecord.groupBy({
          by: ['status'],
          where: { organisationId: orgId, dojoId },
          _count: { _all: true },
        }),
        tx.feeAssessment.groupBy({
          by: ['status'],
          where: { organisationId: orgId, dojoId },
          _count: { _all: true },
          _sum: { outstandingBalanceInr: true },
        }),
        tx.auditLog.findMany({
          where: { organisationId: orgId, dojoId },
          orderBy: { createdAt: 'desc' },
          take: 10,
          include: { actor: { select: { fullName: true } } },
        }),
      ]);

      let attPresent = 0;
      let attTotal = 0;
      for (const row of attendanceGroups) {
        attTotal += row._count._all;
        if (row.status === 'PRESENT' || row.status === 'LATE') attPresent += row._count._all;
      }

      let outstandingPaise = 0n;
      for (const fg of feeGroups) {
        outstandingPaise += this.toPaise(fg._sum.outstandingBalanceInr);
      }

      return {
        dojo: {
          id: dojo.id,
          name: dojo.name,
          code: dojo.code,
          branchIdentifier: dojo.branchIdentifier,
          address: dojo.address,
          city: dojo.city,
          district: dojo.district,
          state: dojo.state,
          pinCode: dojo.pinCode,
          country: dojo.country,
          contactNumber: dojo.contactNumber,
          email: dojo.email,
          coverImageUrl: dojo.coverImageUrl,
          trainingInfo: dojo.trainingInfo,
          isActive: dojo.isActive,
          createdAt: dojo.createdAt.toISOString(),
          updatedAt: dojo.updatedAt.toISOString(),
        },
        masters: masterAssignments.map((m) => ({
          assignmentId: m.id,
          userId: m.user.id,
          fullName: m.user.fullName,
          email: m.user.email,
          phone: m.user.phone,
          assignedAt: m.assignedAt.toISOString(),
        })),
        summary: {
          activeStudents,
          totalStudents,
          inactiveStudents: Math.max(0, totalStudents - activeStudents),
          pendingApplications,
          activeSeniors,
          attendanceRecordsTotal: attTotal,
          attendancePercent:
            attTotal > 0 ? Number(((attPresent * 100) / attTotal).toFixed(1)) : 0,
          outstandingFeesInr: this.formatPaise(outstandingPaise),
        },
        recentActivity: recentAudits.map((log) => ({
          id: log.id,
          action: log.action,
          entityType: log.entityType,
          actorName: log.actor?.fullName ?? 'System',
          actorRole: log.actorRole,
          createdAt: log.createdAt.toISOString(),
        })),
      };
    });
  }

  async updateDojo(session: AuthUserSession, dojoId: string, dto: UpdateDojoDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.dojo.findFirst({ where: { id: dojoId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Dojo not found in this organisation');

      const updated = await tx.dojo.update({
        where: { id: dojoId },
        data: {
          ...(dto.name !== undefined ? { name: dto.name } : {}),
          ...(dto.branchIdentifier !== undefined ? { branchIdentifier: dto.branchIdentifier } : {}),
          ...(dto.address !== undefined ? { address: dto.address } : {}),
          ...(dto.city !== undefined ? { city: dto.city } : {}),
          ...(dto.district !== undefined ? { district: dto.district } : {}),
          ...(dto.state !== undefined ? { state: dto.state } : {}),
          ...(dto.pinCode !== undefined ? { pinCode: dto.pinCode } : {}),
          ...(dto.country !== undefined ? { country: dto.country } : {}),
          ...(dto.contactNumber !== undefined ? { contactNumber: dto.contactNumber } : {}),
          ...(dto.email !== undefined ? { email: dto.email } : {}),
          ...(dto.coverImageUrl !== undefined ? { coverImageUrl: dto.coverImageUrl } : {}),
          ...(dto.trainingInfo !== undefined ? { trainingInfo: dto.trainingInfo } : {}),
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        dojoId,
        'DOJO_UPDATED',
        'DOJO',
        dojoId,
        { code: updated.code, updatedFields: Object.keys(dto) },
      );

      return updated;
    });
  }

  async updateDojoStatus(session: AuthUserSession, dojoId: string, dto: UpdateDojoStatusDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.dojo.findFirst({ where: { id: dojoId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Dojo not found in this organisation');

      const updated = await tx.dojo.update({
        where: { id: dojoId },
        data: { isActive: dto.isActive },
      });

      // Keep public registration disabled whenever a dojo is deactivated.
      await tx.dojoSetting.updateMany({
        where: { organisationId: orgId, dojoId },
        data: { allowPublicRegistration: dto.isActive },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        dojoId,
        dto.isActive ? 'DOJO_ACTIVATED' : 'DOJO_DEACTIVATED',
        'DOJO',
        dojoId,
        {
          code: updated.code,
          previousStatus: existing.isActive,
          newStatus: dto.isActive,
          reason: dto.reason ?? null,
        },
      );

      return {
        id: updated.id,
        name: updated.name,
        code: updated.code,
        isActive: updated.isActive,
        updatedAt: updated.updatedAt.toISOString(),
      };
    });
  }

  // ==========================================================================
  // MASTER MANAGEMENT & ASSIGNMENTS
  // ==========================================================================

  async listMasters(session: AuthUserSession, query: MasterDirectoryQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const { page, limit, skip } = this.parsePagination(query.page, query.limit);
      const q = query.q?.trim();

      const where: Prisma.UserRoleAssignmentWhereInput = {
        organisationId: orgId,
        role: { code: 'MASTER' },
        ...(query.dojoId ? { dojoId: query.dojoId } : {}),
        ...(query.status === 'active'
          ? { isActive: true, revokedAt: null }
          : query.status === 'revoked'
            ? { OR: [{ isActive: false }, { revokedAt: { not: null } }] }
            : {}),
        ...(q
          ? {
              user: {
                OR: [
                  { fullName: { contains: q, mode: 'insensitive' } },
                  { email: { contains: q, mode: 'insensitive' } },
                ],
              },
            }
          : {}),
      };

      const [total, assignments] = await Promise.all([
        tx.userRoleAssignment.count({ where }),
        tx.userRoleAssignment.findMany({
          where,
          include: {
            user: {
              select: {
                id: true,
                fullName: true,
                email: true,
                phone: true,
                isActive: true,
              },
            },
            dojo: { select: { id: true, name: true, code: true, isActive: true } },
            assignedBy: { select: { fullName: true } },
          },
          orderBy: [{ isActive: 'desc' }, { assignedAt: 'desc' }],
          skip,
          take: limit,
        }),
      ]);

      return {
        items: assignments.map((a) => ({
          assignmentId: a.id,
          userId: a.user.id,
          fullName: a.user.fullName,
          email: a.user.email,
          phone: a.user.phone,
          userIsActive: a.user.isActive,
          dojoId: a.dojo?.id ?? null,
          dojoName: a.dojo?.name ?? null,
          dojoCode: a.dojo?.code ?? null,
          dojoIsActive: a.dojo?.isActive ?? false,
          isActive: a.isActive && a.revokedAt === null,
          assignedAt: a.assignedAt.toISOString(),
          revokedAt: a.revokedAt?.toISOString() ?? null,
          revocationReason: a.revocationReason ?? null,
          assignedByName: a.assignedBy?.fullName ?? null,
        })),
        page,
        limit,
        total,
        hasMore: skip + assignments.length < total,
      };
    });
  }

  async listEligibleUsersForMaster(session: AuthUserSession, query: EligibleMastersQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const { page, limit, skip } = this.parsePagination(query.page, query.limit);
      const q = query.q?.trim();

      const where: Prisma.ProfileWhereInput = {
        isActive: true,
        ...(q
          ? {
              OR: [
                { fullName: { contains: q, mode: 'insensitive' } },
                { email: { contains: q, mode: 'insensitive' } },
              ],
            }
          : {}),
      };

      const [total, profiles] = await Promise.all([
        tx.profile.count({ where }),
        tx.profile.findMany({
          where,
          select: {
            id: true,
            fullName: true,
            email: true,
            phone: true,
            roleAssignments: {
              where: { organisationId: orgId, isActive: true, revokedAt: null },
              select: {
                dojoId: true,
                role: { select: { code: true } },
                dojo: { select: { name: true } },
              },
            },
          },
          orderBy: { fullName: 'asc' },
          skip,
          take: limit,
        }),
      ]);

      return {
        items: profiles.map((p) => ({
          userId: p.id,
          fullName: p.fullName,
          email: p.email,
          phone: p.phone,
          currentRoles: p.roleAssignments.map((r) => ({
            role: r.role.code,
            dojoId: r.dojoId,
            dojoName: r.dojo?.name ?? null,
          })),
        })),
        page,
        limit,
        total,
        hasMore: skip + profiles.length < total,
      };
    });
  }

  async createMasterAssignment(session: AuthUserSession, dto: CreateMasterAssignmentDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const [user, dojo, masterRole] = await Promise.all([
        tx.profile.findUnique({
          where: { id: dto.userId },
          select: { id: true, fullName: true, email: true, isActive: true },
        }),
        tx.dojo.findFirst({
          where: { id: dto.dojoId, organisationId: orgId },
          select: { id: true, name: true, code: true, isActive: true },
        }),
        tx.role.findUnique({ where: { code: 'MASTER' }, select: { id: true } }),
      ]);

      if (!user || !user.isActive) {
        throw new BadRequestException('Selected user account does not exist or is inactive');
      }
      if (!dojo) {
        throw new NotFoundException('Target dojo not found in this organisation');
      }
      if (!dojo.isActive) {
        throw new BadRequestException('Cannot assign a Master to an inactive dojo');
      }
      if (!masterRole) {
        throw new ServiceUnavailableException('MASTER role is missing from the system catalog');
      }

      const duplicate = await tx.userRoleAssignment.findFirst({
        where: {
          userId: dto.userId,
          roleId: masterRole.id,
          organisationId: orgId,
          dojoId: dto.dojoId,
          isActive: true,
          revokedAt: null,
        },
        select: { id: true },
      });
      if (duplicate) {
        throw new ConflictException(
          `${user.fullName} is already actively assigned as Master of ${dojo.name}`,
        );
      }

      const assignment = await tx.userRoleAssignment.create({
        data: {
          userId: dto.userId,
          roleId: masterRole.id,
          organisationId: orgId,
          dojoId: dto.dojoId,
          isActive: true,
          assignedByUserId: session.userId,
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        dojo.id,
        'MASTER_ASSIGNED',
        'USER_ROLE_ASSIGNMENT',
        assignment.id,
        {
          masterUserId: user.id,
          masterName: user.fullName,
          dojoCode: dojo.code,
          dojoName: dojo.name,
        },
      );

      return {
        assignmentId: assignment.id,
        userId: user.id,
        fullName: user.fullName,
        email: user.email,
        dojoId: dojo.id,
        dojoName: dojo.name,
        dojoCode: dojo.code,
        isActive: true,
        assignedAt: assignment.assignedAt.toISOString(),
      };
    });
  }

  async reassignMaster(session: AuthUserSession, assignmentId: string, dto: ReassignMasterDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const current = await tx.userRoleAssignment.findFirst({
        where: {
          id: assignmentId,
          organisationId: orgId,
          role: { code: 'MASTER' },
        },
        include: {
          user: { select: { id: true, fullName: true, email: true, isActive: true } },
          dojo: { select: { id: true, name: true, code: true } },
        },
      });
      if (!current || !current.isActive || current.revokedAt !== null) {
        throw new NotFoundException('Active Master assignment not found');
      }
      if (current.dojoId === dto.targetDojoId) {
        throw new BadRequestException('Target dojo must be different from the current dojo');
      }

      const targetDojo = await tx.dojo.findFirst({
        where: { id: dto.targetDojoId, organisationId: orgId },
        select: { id: true, name: true, code: true, isActive: true },
      });
      if (!targetDojo) {
        throw new NotFoundException('Target dojo not found in this organisation');
      }
      if (!targetDojo.isActive) {
        throw new BadRequestException('Cannot reassign a Master to an inactive dojo');
      }

      const duplicate = await tx.userRoleAssignment.findFirst({
        where: {
          userId: current.userId,
          roleId: current.roleId,
          organisationId: orgId,
          dojoId: dto.targetDojoId,
          isActive: true,
          revokedAt: null,
        },
        select: { id: true },
      });
      if (duplicate) {
        throw new ConflictException(
          `${current.user.fullName} already has an active Master assignment at ${targetDojo.name}`,
        );
      }

      await tx.userRoleAssignment.update({
        where: { id: current.id },
        data: {
          isActive: false,
          revokedAt: new Date(),
          revocationReason: dto.reason ?? `Reassigned to ${targetDojo.name}`,
        },
      });

      const created = await tx.userRoleAssignment.create({
        data: {
          userId: current.userId,
          roleId: current.roleId,
          organisationId: orgId,
          dojoId: targetDojo.id,
          isActive: true,
          assignedByUserId: session.userId,
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        targetDojo.id,
        'MASTER_REASSIGNED',
        'USER_ROLE_ASSIGNMENT',
        created.id,
        {
          previousAssignmentId: current.id,
          previousDojoId: current.dojoId,
          previousDojoName: current.dojo?.name ?? null,
          newDojoId: targetDojo.id,
          newDojoName: targetDojo.name,
          masterUserId: current.userId,
          reason: dto.reason ?? null,
        },
      );

      return {
        previousAssignmentId: current.id,
        assignmentId: created.id,
        userId: current.user.id,
        fullName: current.user.fullName,
        email: current.user.email,
        dojoId: targetDojo.id,
        dojoName: targetDojo.name,
        dojoCode: targetDojo.code,
        isActive: true,
        assignedAt: created.assignedAt.toISOString(),
      };
    });
  }

  async revokeMasterAssignment(
    session: AuthUserSession,
    assignmentId: string,
    dto: RevokeMasterAssignmentDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const current = await tx.userRoleAssignment.findFirst({
        where: {
          id: assignmentId,
          organisationId: orgId,
          role: { code: 'MASTER' },
        },
        include: {
          user: { select: { id: true, fullName: true } },
          dojo: { select: { id: true, name: true, code: true } },
        },
      });
      if (!current) {
        throw new NotFoundException('Master assignment not found');
      }
      if (!current.isActive || current.revokedAt !== null) {
        throw new BadRequestException('This Master assignment has already been revoked');
      }

      const revokedAt = new Date();
      await tx.userRoleAssignment.update({
        where: { id: assignmentId },
        data: {
          isActive: false,
          revokedAt,
          revocationReason: dto.reason ?? 'Revoked by Grand Master',
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        current.dojoId,
        'MASTER_REVOKED',
        'USER_ROLE_ASSIGNMENT',
        assignmentId,
        {
          masterUserId: current.userId,
          masterName: current.user.fullName,
          dojoName: current.dojo?.name ?? null,
          reason: dto.reason ?? null,
        },
      );

      return {
        assignmentId,
        isActive: false,
        revokedAt: revokedAt.toISOString(),
        revocationReason: dto.reason ?? 'Revoked by Grand Master',
      };
    });
  }

  // ==========================================================================
  // ANNOUNCEMENTS
  // ==========================================================================

  async listAnnouncements(session: AuthUserSession, query: GrandMasterAnnouncementQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const { page, limit, skip } = this.parsePagination(query.page, query.limit);
      const q = query.q?.trim();

      const where: Prisma.AnnouncementWhereInput = {
        organisationId: orgId,
        ...(query.status && query.status !== 'ALL' ? { status: query.status } : {}),
        ...(q
          ? {
              OR: [
                { title: { contains: q, mode: 'insensitive' } },
                { body: { contains: q, mode: 'insensitive' } },
              ],
            }
          : {}),
      };

      const [total, items] = await Promise.all([
        tx.announcement.count({ where }),
        tx.announcement.findMany({
          where,
          include: {
            publishedBy: { select: { fullName: true } },
            targets: {
              include: { targetDojo: { select: { id: true, name: true, code: true } } },
            },
          },
          orderBy: { createdAt: 'desc' },
          skip,
          take: limit,
        }),
      ]);

      return {
        items: items.map((a) => ({
          id: a.id,
          title: a.title,
          shortDescription: a.shortDescription,
          body: a.body,
          coverImageUrl: a.coverImageUrl,
          category: a.category,
          status: a.status,
          isPublic: a.isPublic,
          publishedByName: a.publishedBy.fullName,
          publishedAt: a.publishedAt.toISOString(),
          scheduledAt: a.scheduledAt?.toISOString() ?? null,
          expiresAt: a.expiresAt?.toISOString() ?? null,
          createdAt: a.createdAt.toISOString(),
          targetRoles: [...new Set(a.targets.map((t) => t.targetRole).filter(Boolean))],
          targetDojos: a.targets
            .filter((t) => t.targetDojo !== null)
            .map((t) => ({
              id: t.targetDojo!.id,
              name: t.targetDojo!.name,
              code: t.targetDojo!.code,
            })),
        })),
        page,
        limit,
        total,
        hasMore: skip + items.length < total,
      };
    });
  }

  async createAnnouncement(session: AuthUserSession, dto: CreateGrandMasterAnnouncementDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const status = dto.status ?? AnnouncementStatusValue.PUBLISHED;
      // Never expose unpublished/draft/archived announcements on the Public Portal.
      const isPublic = status === AnnouncementStatusValue.PUBLISHED ? Boolean(dto.isPublic) : false;

      if (dto.targetDojoIds && dto.targetDojoIds.length > 0) {
        const validCount = await tx.dojo.count({
          where: { organisationId: orgId, id: { in: dto.targetDojoIds } },
        });
        if (validCount !== dto.targetDojoIds.length) {
          throw new BadRequestException('One or more target dojos do not belong to this organisation');
        }
      }

      const announcement = await tx.announcement.create({
        data: {
          organisationId: orgId,
          dojoId: null,
          title: dto.title,
          shortDescription: dto.shortDescription ?? null,
          body: dto.body,
          coverImageUrl: dto.coverImageUrl ?? null,
          category: dto.category ?? 'GENERAL',
          status,
          isPublic,
          publishedByUserId: session.userId,
          publishedAt: dto.publishedAt ? new Date(dto.publishedAt) : new Date(),
          scheduledAt: dto.scheduledAt ? new Date(dto.scheduledAt) : null,
          expiresAt: dto.expiresAt ? new Date(dto.expiresAt) : null,
        },
      });

      const targetRows: Prisma.AnnouncementTargetCreateManyInput[] = [];
      const roles = dto.targetRoles ?? [];
      const dojoIds = dto.targetDojoIds ?? [];

      if (roles.length === 0 && dojoIds.length === 0) {
        targetRows.push({
          organisationId: orgId,
          announcementId: announcement.id,
          targetDojoId: null,
          targetRole: null,
        });
      } else if (roles.length > 0 && dojoIds.length === 0) {
        for (const role of roles) {
          targetRows.push({
            organisationId: orgId,
            announcementId: announcement.id,
            targetDojoId: null,
            targetRole: role,
          });
        }
      } else if (dojoIds.length > 0 && roles.length === 0) {
        for (const dojoId of dojoIds) {
          targetRows.push({
            organisationId: orgId,
            announcementId: announcement.id,
            targetDojoId: dojoId,
            targetRole: null,
          });
        }
      } else {
        for (const dojoId of dojoIds) {
          for (const role of roles) {
            targetRows.push({
              organisationId: orgId,
              announcementId: announcement.id,
              targetDojoId: dojoId,
              targetRole: role,
            });
          }
        }
      }

      await tx.announcementTarget.createMany({ data: targetRows });

      await this.recordAudit(
        tx,
        session,
        orgId,
        null,
        status === AnnouncementStatusValue.PUBLISHED
          ? 'ANNOUNCEMENT_PUBLISHED'
          : 'ANNOUNCEMENT_CREATED',
        'ANNOUNCEMENT',
        announcement.id,
        {
          title: announcement.title,
          category: announcement.category,
          status,
          isPublic,
          targetRoles: roles,
          targetDojoCount: dojoIds.length,
        },
      );

      const pushResult =
        isPublic
          ? await this.fcmDispatcherService?.dispatchPublicContentUpdate({
              contentType: 'ANNOUNCEMENT',
              action: 'PUBLISHED',
              entityId: announcement.id,
              title: announcement.title,
              body: announcement.shortDescription ?? announcement.body.slice(0, 140),
            })
          : null;

      return {
        id: announcement.id,
        title: announcement.title,
        shortDescription: announcement.shortDescription,
        body: announcement.body,
        coverImageUrl: announcement.coverImageUrl,
        category: announcement.category,
        status: announcement.status,
        isPublic: announcement.isPublic,
        publishedAt: announcement.publishedAt.toISOString(),
        scheduledAt: announcement.scheduledAt?.toISOString() ?? null,
        expiresAt: announcement.expiresAt?.toISOString() ?? null,
        pushDeliveryStatus: !isPublic
          ? 'NOT_SENT'
          : (pushResult?.status ?? 'IN_APP_STORED_FCM_NOT_CONFIGURED'),
      };
    });
  }

  async updateAnnouncement(
    session: AuthUserSession,
    announcementId: string,
    dto: UpdateGrandMasterAnnouncementDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.announcement.findFirst({
        where: { id: announcementId, organisationId: orgId },
      });
      if (!existing) throw new NotFoundException('Announcement not found');

      const nextStatus = dto.status ?? existing.status;
      const nextIsPublic =
        nextStatus === AnnouncementStatusValue.PUBLISHED
          ? (dto.isPublic ?? existing.isPublic)
          : false;

      const updated = await tx.announcement.update({
        where: { id: announcementId },
        data: {
          ...(dto.title !== undefined ? { title: dto.title } : {}),
          ...(dto.shortDescription !== undefined ? { shortDescription: dto.shortDescription } : {}),
          ...(dto.body !== undefined ? { body: dto.body } : {}),
          ...(dto.coverImageUrl !== undefined ? { coverImageUrl: dto.coverImageUrl } : {}),
          ...(dto.category !== undefined ? { category: dto.category } : {}),
          status: nextStatus,
          isPublic: nextIsPublic,
          ...(dto.scheduledAt !== undefined
            ? { scheduledAt: dto.scheduledAt ? new Date(dto.scheduledAt) : null }
            : {}),
          ...(dto.publishedAt !== undefined && dto.publishedAt !== null
            ? { publishedAt: new Date(dto.publishedAt) }
            : {}),
          ...(dto.expiresAt !== undefined
            ? { expiresAt: dto.expiresAt ? new Date(dto.expiresAt) : null }
            : {}),
        },
      });

      await this.recordAudit(
        tx,
        session,
        orgId,
        null,
        'ANNOUNCEMENT_UPDATED',
        'ANNOUNCEMENT',
        announcementId,
        { status: nextStatus, isPublic: nextIsPublic, updatedFields: Object.keys(dto) },
      );

      if (nextIsPublic || existing.isPublic) {
        await this.fcmDispatcherService?.dispatchPublicContentUpdate({
          contentType: 'ANNOUNCEMENT',
          action: nextIsPublic ? 'UPDATED' : 'UNPUBLISHED',
          entityId: updated.id,
          title: nextIsPublic ? updated.title : undefined,
          body: nextIsPublic ? (updated.shortDescription ?? updated.body.slice(0, 140)) : undefined,
        });
      }

      return {
        id: updated.id,
        title: updated.title,
        shortDescription: updated.shortDescription,
        body: updated.body,
        coverImageUrl: updated.coverImageUrl,
        category: updated.category,
        status: updated.status,
        isPublic: updated.isPublic,
        publishedAt: updated.publishedAt.toISOString(),
        scheduledAt: updated.scheduledAt?.toISOString() ?? null,
        expiresAt: updated.expiresAt?.toISOString() ?? null,
      };
    });
  }

  async deleteAnnouncement(session: AuthUserSession, announcementId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.announcement.findFirst({
        where: { id: announcementId, organisationId: orgId },
      });
      if (!existing) throw new NotFoundException('Announcement not found');
      await tx.announcement.delete({ where: { id: announcementId } });
      if (existing.isPublic) {
        await this.fcmDispatcherService?.dispatchPublicContentUpdate({
          contentType: 'ANNOUNCEMENT',
          action: 'DELETED',
          entityId: announcementId,
        });
      }
      await this.recordAudit(
        tx,
        session,
        orgId,
        null,
        'ANNOUNCEMENT_DELETED',
        'ANNOUNCEMENT',
        announcementId,
        { title: existing.title },
      );
      return { deleted: true, announcementId };
    });
  }

  // ==========================================================================
  // ANALYTICS (Aggregate-only, zero private student biodata)
  // ==========================================================================

  private buildDateRange(from?: string, to?: string) {
    const filter: { gte?: Date; lte?: Date } = {};
    if (from) filter.gte = new Date(from);
    if (to) filter.lte = new Date(to);
    return Object.keys(filter).length > 0 ? filter : undefined;
  }

  async getAnalyticsOverview(session: AuthUserSession, query: AnalyticsFilterQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const dateFilter = this.buildDateRange(query.from, query.to);
      const dojoScope = query.dojoId ? { dojoId: query.dojoId } : {};

      const [
        totalDojos,
        activeDojos,
        membershipStatuses,
        gradingGroups,
        beltRanks,
        upcomingEvents,
        upcomingTournaments,
        recentMembers,
        attendanceGroups,
        feeGroups,
      ] = await Promise.all([
        tx.dojo.count({ where: { organisationId: orgId } }),
        tx.dojo.count({ where: { organisationId: orgId, isActive: true } }),
        tx.membership.groupBy({
          by: ['status'],
          where: { organisationId: orgId, ...dojoScope },
          _count: { _all: true },
        }),
        tx.gradingRecord.groupBy({
          by: ['passed'],
          where: {
            organisationId: orgId,
            ...dojoScope,
            ...(dateFilter ? { gradingDate: dateFilter } : {}),
          },
          _count: { _all: true },
        }),
        tx.membership.groupBy({
          by: ['currentBeltRankId'],
          where: { organisationId: orgId, status: 'ACTIVE', ...dojoScope },
          _count: { _all: true },
        }),
        tx.event.count({
          where: { organisationId: orgId, ...dojoScope, startsAt: { gte: new Date() } },
        }),
        tx.tournament.count({
          where: {
            organisationId: orgId,
            ...(query.dojoId ? { hostDojoId: query.dojoId } : {}),
            tournamentDate: { gte: new Date() },
          },
        }),
        tx.membership.findMany({
          where: {
            organisationId: orgId,
            ...dojoScope,
            ...(dateFilter ? { joinedAt: dateFilter } : {}),
          },
          select: { joinedAt: true },
        }),
        tx.attendanceRecord.groupBy({
          by: ['status'],
          where: { organisationId: orgId, ...dojoScope },
          _count: { _all: true },
        }),
        tx.feeAssessment.groupBy({
          by: ['status'],
          where: { organisationId: orgId, ...dojoScope },
          _count: { _all: true },
          _sum: { amountDueInr: true, amountReceivedInr: true, outstandingBalanceInr: true },
        }),
      ]);

      const beltIds = beltRanks.map((b) => b.currentBeltRankId).filter((id): id is string => Boolean(id));
      const beltMeta = beltIds.length
        ? await tx.beltRank.findMany({
            where: { id: { in: beltIds } },
            select: { id: true, name: true, rankOrder: true, isDan: true },
          })
        : [];
      const beltMap = new Map(beltMeta.map((b) => [b.id, b]));

      const monthlyMap = new Map<string, number>();
      for (const m of recentMembers) {
        const key = m.joinedAt.toISOString().slice(0, 7);
        monthlyMap.set(key, (monthlyMap.get(key) ?? 0) + 1);
      }

      const statusCounts: Record<string, number> = {
        ACTIVE: 0,
        SUSPENDED: 0,
        TRANSFERRED: 0,
        INACTIVE: 0,
      };
      for (const row of membershipStatuses) {
        statusCounts[row.status] = row._count._all;
      }

      let passedGradings = 0;
      let failedGradings = 0;
      for (const g of gradingGroups) {
        if (g.passed) passedGradings += g._count._all;
        else failedGradings += g._count._all;
      }

      const attStatusRows: Array<{ status: string }> = [];
      for (const ag of attendanceGroups) {
        for (let i = 0; i < ag._count._all; i += 1) {
          attStatusRows.push({ status: ag.status });
        }
      }
      const aggAtt = computeAttendanceStats(attStatusRows);

      const feeCounts = { PAID: 0, PENDING: 0, PARTIAL: 0, WAIVED: 0 };
      let totalDuePaise = 0n;
      let totalReceivedPaise = 0n;
      let totalOutstandingPaise = 0n;
      for (const fg of feeGroups) {
        feeCounts[fg.status] = fg._count._all;
        totalDuePaise += this.toPaise(fg._sum.amountDueInr);
        totalReceivedPaise += this.toPaise(fg._sum.amountReceivedInr);
        totalOutstandingPaise += this.toPaise(fg._sum.outstandingBalanceInr);
      }

      return {
        totalDojos,
        activeDojos,
        inactiveDojos: Math.max(0, totalDojos - activeDojos),
        memberships: {
          active: statusCounts.ACTIVE,
          suspended: statusCounts.SUSPENDED,
          transferred: statusCounts.TRANSFERRED,
          inactive: statusCounts.INACTIVE,
        },
        monthlyRegistrations: Array.from(monthlyMap.entries())
          .sort(([a], [b]) => a.localeCompare(b))
          .map(([month, count]) => ({ month, count })),
        gradingSummary: {
          totalAssessments: passedGradings + failedGradings,
          passed: passedGradings,
          failed: failedGradings,
        },
        attendanceSummary: {
          totalRecords: aggAtt.totalSessions,
          eligibleRecords: aggAtt.eligibleSessions,
          overallPercent: aggAtt.attendancePercentage,
          statusBreakdown: {
            PRESENT: aggAtt.presentCount,
            ABSENT: aggAtt.absentCount,
            LATE: aggAtt.lateCount,
            EXCUSED: aggAtt.excusedCount,
          },
        },
        feeSummary: {
          currencyCode: 'INR',
          totalDueInr: this.formatPaise(totalDuePaise),
          totalReceivedInr: this.formatPaise(totalReceivedPaise),
          totalOutstandingInr: this.formatPaise(totalOutstandingPaise),
          paidCount: feeCounts.PAID,
          pendingCount: feeCounts.PENDING,
          partialCount: feeCounts.PARTIAL,
          waivedCount: feeCounts.WAIVED,
        },
        beltDistribution: beltRanks
          .map((b) => {
            const meta = b.currentBeltRankId ? beltMap.get(b.currentBeltRankId) : null;
            return {
              beltName: meta?.name ?? 'Unassigned',
              rankOrder: meta?.rankOrder ?? 0,
              isDan: meta?.isDan ?? false,
              count: b._count._all,
            };
          })
          .sort((a, b) => a.rankOrder - b.rankOrder),
        upcomingEvents,
        upcomingTournaments,
      };
    });
  }

  async getAnalyticsDojos(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const [dojos, studentCounts, attendanceGroups, feeGroups] = await Promise.all([
        tx.dojo.findMany({
          where: { organisationId: orgId },
          orderBy: { name: 'asc' },
          select: { id: true, name: true, code: true, city: true, isActive: true },
        }),
        tx.membership.groupBy({
          by: ['dojoId', 'status'],
          where: { organisationId: orgId },
          _count: { _all: true },
        }),
        tx.attendanceRecord.groupBy({
          by: ['dojoId', 'status'],
          where: { organisationId: orgId },
          _count: { _all: true },
        }),
        tx.feeAssessment.groupBy({
          by: ['dojoId'],
          where: { organisationId: orgId },
          _sum: { amountDueInr: true, amountReceivedInr: true, outstandingBalanceInr: true },
        }),
      ]);

      const activeMap = new Map<string, number>();
      const totalMap = new Map<string, number>();
      for (const s of studentCounts) {
        totalMap.set(s.dojoId, (totalMap.get(s.dojoId) ?? 0) + s._count._all);
        if (s.status === 'ACTIVE') activeMap.set(s.dojoId, s._count._all);
      }

      const attMap = new Map<string, Array<{ status: string }>>();
      for (const a of attendanceGroups) {
        const list = attMap.get(a.dojoId) ?? [];
        for (let i = 0; i < a._count._all; i += 1) {
          list.push({ status: a.status });
        }
        attMap.set(a.dojoId, list);
      }

      const feeMap = new Map(feeGroups.map((f) => [f.dojoId, f._sum]));

      return {
        items: dojos.map((d) => {
          const attStats = computeAttendanceStats(attMap.get(d.id) ?? []);
          const fee = feeMap.get(d.id);
          return {
            dojoId: d.id,
            dojoName: d.name,
            dojoCode: d.code,
            city: d.city,
            isActive: d.isActive,
            activeStudents: activeMap.get(d.id) ?? 0,
            totalStudents: totalMap.get(d.id) ?? 0,
            attendancePercent: attStats.attendancePercentage,
            totalFeesDueInr: this.formatPaise(this.toPaise(fee?.amountDueInr)),
            totalFeesReceivedInr: this.formatPaise(this.toPaise(fee?.amountReceivedInr)),
            outstandingFeesInr: this.formatPaise(this.toPaise(fee?.outstandingBalanceInr)),
          };
        }),
      };
    });
  }

  async getAnalyticsAttendance(session: AuthUserSession, _query: AnalyticsFilterQueryDto) {
    throw new ForbiddenException(
      'Grand Master role is restricted from accessing student attendance records.',
    );
  }

  async getAnalyticsFees(session: AuthUserSession, _query: AnalyticsFilterQueryDto) {
    throw new ForbiddenException(
      'Grand Master role is restricted from accessing student fee details or payment histories.',
    );
  }

  // ==========================================================================
  // AUDIT LOGS (Append-only read view)
  // ==========================================================================

  async listAuditLogs(session: AuthUserSession, query: GrandMasterAuditQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const { page, limit, skip } = this.parsePagination(query.page, query.limit);
      const dateFilter = this.buildDateRange(query.from, query.to);
      const q = query.q?.trim();

      const where: Prisma.AuditLogWhereInput = {
        organisationId: orgId,
        ...(query.action ? { action: query.action } : {}),
        ...(query.actorUserId ? { actorUserId: query.actorUserId } : {}),
        ...(query.dojoId ? { dojoId: query.dojoId } : {}),
        ...(dateFilter ? { createdAt: dateFilter } : {}),
        ...(q
          ? {
              OR: [
                { action: { contains: q, mode: 'insensitive' } },
                { entityType: { contains: q, mode: 'insensitive' } },
                { actor: { fullName: { contains: q, mode: 'insensitive' } } },
              ],
            }
          : {}),
      };

      const [total, logs] = await Promise.all([
        tx.auditLog.count({ where }),
        tx.auditLog.findMany({
          where,
          include: {
            actor: { select: { id: true, fullName: true } },
            dojo: { select: { id: true, name: true, code: true } },
          },
          orderBy: { createdAt: 'desc' },
          skip,
          take: limit,
        }),
      ]);

      return {
        items: logs.map((log) => ({
          id: log.id,
          action: log.action,
          entityType: log.entityType,
          entityId: log.entityId,
          actorUserId: log.actorUserId,
          actorName: log.actor?.fullName ?? 'System',
          actorRole: log.actorRole,
          dojoId: log.dojoId,
          dojoName: log.dojo?.name ?? null,
          dojoCode: log.dojo?.code ?? null,
          metadata: this.sanitizeMetadata(
            (log.metadata && typeof log.metadata === 'object'
              ? log.metadata
              : {}) as Record<string, unknown>,
          ),
          createdAt: log.createdAt.toISOString(),
        })),
        page,
        limit,
        total,
        hasMore: skip + logs.length < total,
      };
    });
  }

  // ==========================================================================
  // ORGANISATION SETTINGS
  // ==========================================================================

  async getSettings(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const rows = await tx.appSetting.findMany({
        where: { organisationId: orgId },
        orderBy: { key: 'asc' },
      });
      const settings: Record<string, unknown> = {};
      for (const r of rows) {
        settings[r.key] = r.value;
      }
      return {
        organisationId: orgId,
        settings,
      };
    });
  }

  async updateSettings(session: AuthUserSession, dto: UpdateOrganisationSettingsDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const keys = Object.keys(dto.settings);
      for (const key of keys) {
        if (!/^[a-zA-Z0-9._-]{1,120}$/.test(key)) {
          throw new BadRequestException(`Invalid setting key: ${key}`);
        }
        await tx.appSetting.upsert({
          where: { organisationId_key: { organisationId: orgId, key } },
          update: {
            value: dto.settings[key] as Prisma.InputJsonValue,
            updatedByUserId: session.userId,
          },
          create: {
            organisationId: orgId,
            key,
            value: dto.settings[key] as Prisma.InputJsonValue,
            updatedByUserId: session.userId,
          },
        });
      }

      await this.recordAudit(
        tx,
        session,
        orgId,
        null,
        'ORG_SETTINGS_UPDATED',
        'APP_SETTING',
        null,
        { updatedKeys: keys },
      );

      return this.getSettings(session);
    });
  }
}
