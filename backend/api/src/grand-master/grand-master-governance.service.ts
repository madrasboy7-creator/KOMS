import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Injectable,
  NotFoundException,
  ServiceUnavailableException,
} from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import {
  CreateMasterAuthorisationDto,
  DojoAppQueryDto,
  MasterAuthQueryDto,
  RejectDojoApplicationDto,
  ReviewDojoApplicationDto,
  UpdateMasterAuthStatusDto,
} from './grand-master-governance.dto';

@Injectable()
export class GrandMasterGovernanceService {
  constructor(private readonly prismaService: PrismaService) {}

  private async withGrandMasterContext<T>(
    session: AuthUserSession,
    fn: (tx: Prisma.TransactionClient, orgId: string) => Promise<T>,
  ): Promise<T> {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }
    if (session.portalRole !== PortalRole.GRAND_MASTER) {
      throw new ForbiddenException('Grand Master authority is required');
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
          throw new ForbiddenException('Active Grand Master assignment could not be verified');
        }
        return fn(tx, orgId);
      },
    );
  }

  // ==========================================================================
  // MASTER AUTHORISATION
  // ==========================================================================

  async listAuthorisations(session: AuthUserSession, query: MasterAuthQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const q = query.q?.trim();
      const rows = await tx.masterAuthorisation.findMany({
        where: {
          organisationId: orgId,
          ...(query.status && query.status !== 'ALL' ? { status: query.status } : {}),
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
        },
        include: {
          user: { select: { id: true, fullName: true, email: true, phone: true } },
          reviewedBy: { select: { fullName: true } },
        },
        orderBy: { updatedAt: 'desc' },
      });

      return {
        items: rows.map((r) => ({
          id: r.id,
          userId: r.user.id,
          fullName: r.user.fullName,
          email: r.user.email,
          phone: r.user.phone,
          status: r.status,
          qualification: r.qualification,
          experienceYears: r.experienceYears,
          trainedUnder: r.trainedUnder,
          achievements: r.achievements,
          notes: r.notes,
          reviewedByName: r.reviewedBy?.fullName ?? null,
          reviewedAt: r.reviewedAt?.toISOString() ?? null,
          createdAt: r.createdAt.toISOString(),
        })),
      };
    });
  }

  async createOrGrantAuthorisation(session: AuthUserSession, dto: CreateMasterAuthorisationDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const user = await tx.profile.findUnique({
        where: { id: dto.userId },
        select: { id: true, fullName: true, email: true, isActive: true },
      });
      if (!user || !user.isActive) {
        throw new BadRequestException('Selected user does not exist or is inactive');
      }

      const status = dto.status ?? 'APPROVED';
      const row = await tx.masterAuthorisation.upsert({
        where: { organisationId_userId: { organisationId: orgId, userId: dto.userId } },
        update: {
          status,
          qualification: dto.qualification ?? undefined,
          experienceYears: dto.experienceYears ?? undefined,
          trainedUnder: dto.trainedUnder ?? undefined,
          achievements: dto.achievements ?? undefined,
          notes: dto.notes ?? undefined,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
        create: {
          organisationId: orgId,
          userId: dto.userId,
          status,
          qualification: dto.qualification ?? null,
          experienceYears: dto.experienceYears ?? null,
          trainedUnder: dto.trainedUnder ?? null,
          achievements: dto.achievements ?? null,
          notes: dto.notes ?? null,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: `MASTER_AUTHORISATION_${status}`,
          entityType: 'MASTER_AUTHORISATION',
          entityId: row.id,
          metadata: { targetUserId: dto.userId, fullName: user.fullName, status },
        },
      });

      return {
        id: row.id,
        userId: user.id,
        fullName: user.fullName,
        email: user.email,
        status: row.status,
      };
    });
  }

  async updateAuthorisationStatus(
    session: AuthUserSession,
    authId: string,
    dto: UpdateMasterAuthStatusDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: { user: { select: { id: true, fullName: true } } },
      });
      if (!existing) throw new NotFoundException('Master authorisation record not found');

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          status: dto.status,
          notes: dto.notes ?? existing.notes,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: `MASTER_AUTHORISATION_${dto.status}`,
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: {
            targetUserId: existing.userId,
            previousStatus: existing.status,
            newStatus: dto.status,
            notes: dto.notes ?? null,
          },
        },
      });

      return {
        id: updated.id,
        userId: updated.userId,
        status: updated.status,
        reviewedAt: updated.reviewedAt?.toISOString() ?? null,
      };
    });
  }

  // ==========================================================================
  // DOJO REGISTRATION APPROVALS
  // ==========================================================================

  async listDojoApplications(session: AuthUserSession, query: DojoAppQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const q = query.q?.trim();
      const apps = await tx.dojoApplication.findMany({
        where: {
          organisationId: orgId,
          ...(query.status && query.status !== 'ALL' ? { status: query.status } : {}),
          ...(q
            ? {
                OR: [
                  { proposedName: { contains: q, mode: 'insensitive' } },
                  { proposedCode: { contains: q, mode: 'insensitive' } },
                  { city: { contains: q, mode: 'insensitive' } },
                ],
              }
            : {}),
        },
        include: {
          applicant: { select: { id: true, fullName: true, email: true, phone: true } },
        },
        orderBy: { submittedAt: 'desc' },
      });

      return {
        items: apps.map((a) => ({
          id: a.id,
          applicantUserId: a.applicant.id,
          masterName: a.applicant.fullName,
          masterEmail: a.applicant.email,
          masterPhone: a.applicant.phone,
          proposedName: a.proposedName,
          proposedCode: a.proposedCode,
          address: a.address,
          city: a.city,
          area: a.area,
          district: a.district,
          state: a.state,
          pinCode: a.pinCode,
          contactNumber: a.contactNumber,
          email: a.email,
          masterExperience: a.masterExperience,
          trainedUnder: a.trainedUnder,
          achievements: a.achievements,
          trainingTimings: a.trainingTimings,
          entryFeeInr: a.entryFeeInr ? String(a.entryFeeInr) : null,
          monthlyFeeInr: a.monthlyFeeInr ? String(a.monthlyFeeInr) : null,
          status: a.status,
          reviewNotes: a.reviewNotes,
          approvedDojoId: a.approvedDojoId,
          submittedAt: a.submittedAt.toISOString(),
        })),
      };
    });
  }

  async approveDojoApplication(
    session: AuthUserSession,
    applicationId: string,
    dto: ReviewDojoApplicationDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.dojoApplication.findFirst({
        where: { id: applicationId, organisationId: orgId },
        include: { applicant: { select: { id: true, fullName: true } } },
      });
      if (!app) throw new NotFoundException('Dojo application not found');
      if (app.status === 'APPROVED') {
        throw new ConflictException('Dojo application is already approved');
      }

      const masterAuth = await tx.masterAuthorisation.findUnique({
        where: { organisationId_userId: { organisationId: orgId, userId: app.applicantUserId } },
      });
      if (!masterAuth || masterAuth.status !== 'APPROVED') {
        throw new BadRequestException(
          'Applicant must hold an APPROVED Master Authorisation before a dojo can be approved',
        );
      }

      const code = app.proposedCode.trim().toUpperCase();
      const dup = await tx.dojo.findUnique({
        where: { organisationId_code: { organisationId: orgId, code } },
      });
      if (dup) {
        throw new ConflictException(`A dojo with code "${code}" already exists`);
      }

      const dojo = await tx.dojo.create({
        data: {
          organisationId: orgId,
          name: app.proposedName,
          code,
          address: app.address,
          city: app.city,
          district: app.district ?? app.area,
          state: app.state,
          pinCode: app.pinCode,
          contactNumber: app.contactNumber,
          email: app.email,
          trainingInfo: app.trainingTimings,
          isActive: true,
        },
      });

      await tx.dojoSetting.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          timezone: 'Asia/Kolkata',
          currencyCode: 'INR',
          attendanceGraceMinutes: 15,
          allowPublicRegistration: true,
        },
      });

      const masterRole = await tx.role.findUnique({ where: { code: 'MASTER' } });
      if (!masterRole) throw new ServiceUnavailableException('MASTER role missing');

      await tx.userRoleAssignment.create({
        data: {
          userId: app.applicantUserId,
          roleId: masterRole.id,
          organisationId: orgId,
          dojoId: dojo.id,
          isActive: true,
          assignedByUserId: session.userId,
        },
      });

      await tx.dojoApplication.update({
        where: { id: applicationId },
        data: {
          status: 'APPROVED',
          reviewNotes: dto.reviewNotes ?? null,
          approvedDojoId: dojo.id,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'DOJO_APPLICATION_APPROVED',
          entityType: 'DOJO_APPLICATION',
          entityId: applicationId,
          metadata: {
            dojoId: dojo.id,
            dojoCode: dojo.code,
            masterUserId: app.applicantUserId,
            masterName: app.applicant.fullName,
          },
        },
      });

      return {
        applicationId,
        status: 'APPROVED',
        dojoId: dojo.id,
        dojoName: dojo.name,
        dojoCode: dojo.code,
      };
    });
  }

  async rejectDojoApplication(
    session: AuthUserSession,
    applicationId: string,
    dto: RejectDojoApplicationDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.dojoApplication.findFirst({
        where: { id: applicationId, organisationId: orgId },
      });
      if (!app) throw new NotFoundException('Dojo application not found');
      if (app.status === 'APPROVED') {
        throw new ConflictException('Cannot reject an already approved dojo application');
      }

      await tx.dojoApplication.update({
        where: { id: applicationId },
        data: {
          status: 'REJECTED',
          reviewNotes: dto.reviewNotes,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'DOJO_APPLICATION_REJECTED',
          entityType: 'DOJO_APPLICATION',
          entityId: applicationId,
          metadata: { proposedCode: app.proposedCode, reviewNotes: dto.reviewNotes },
        },
      });

      return { applicationId, status: 'REJECTED' };
    });
  }

  async requestCorrectionDojoApplication(
    session: AuthUserSession,
    applicationId: string,
    dto: RejectDojoApplicationDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.dojoApplication.findFirst({
        where: { id: applicationId, organisationId: orgId },
      });
      if (!app) throw new NotFoundException('Dojo application not found');
      if (app.status === 'APPROVED') {
        throw new ConflictException('Cannot request correction on an already approved application');
      }

      await tx.dojoApplication.update({
        where: { id: applicationId },
        data: {
          status: 'NEEDS_CORRECTION',
          reviewNotes: dto.reviewNotes,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'DOJO_APPLICATION_CORRECTION_REQUESTED',
          entityType: 'DOJO_APPLICATION',
          entityId: applicationId,
          metadata: { proposedCode: app.proposedCode, reviewNotes: dto.reviewNotes },
        },
      });

      return { applicationId, status: 'NEEDS_CORRECTION' };
    });
  }
}
