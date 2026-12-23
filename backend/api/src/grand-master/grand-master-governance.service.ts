import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Injectable,
  NotFoundException,
  ServiceUnavailableException,
} from '@nestjs/common';
import { Prisma, RoleCode } from '@prisma/client';
import * as crypto from 'node:crypto';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import {
  ApproveMasterApplicationDto,
  CreateMasterAuthorisationDto,
  DojoAppQueryDto,
  DojoInstructorInputDto,
  EditApprovedMasterDto,
  MasterApplicationQueryDto,
  MasterAuthQueryDto,
  OnboardingMasterDojoDto,
  RegisterCandidateAccountDto,
  RegisterDojoDto,
  RegisterMasterAccountDto,
  RejectDojoApplicationDto,
  RejectMasterApplicationDto,
  RequestCorrectionMasterApplicationDto,
  ReviewDojoApplicationDto,
  SuspendOrReactivateMasterDto,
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
      let dojo;
      if (app.approvedDojoId) {
        dojo = await tx.dojo.update({
          where: { id: app.approvedDojoId },
          data: {
            approvalStatus: 'APPROVED',
            rejectionReason: null,
            approvedByUserId: session.userId,
            approvedAt: new Date(),
            isActive: true,
          },
        });
      } else {
        const dup = await tx.dojo.findUnique({
          where: { organisationId_code: { organisationId: orgId, code } },
        });
        if (dup) {
          throw new ConflictException(`A dojo with code "${code}" already exists`);
        }

        dojo = await tx.dojo.create({
          data: {
            organisationId: orgId,
            name: app.proposedName,
            code,
            address: app.address,
            area: app.area,
            city: app.city,
            district: app.district ?? app.area,
            state: app.state,
            pinCode: app.pinCode,
            contactNumber: app.contactNumber,
            email: app.email,
            trainingInfo: app.trainingTimings,
            entryFeeInr: app.entryFeeInr,
            monthlyFeeInr: app.monthlyFeeInr,
            googleMapsUrl: app.googleMapsUrl,
            classDays: app.classDays ?? [],
            approvalStatus: 'APPROVED',
            approvedByUserId: session.userId,
            approvedAt: new Date(),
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

        const masterRole = await tx.role.findUnique({ where: { code: RoleCode.MASTER } });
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
      }

      await tx.notification.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          recipientUserId: app.applicantUserId,
          title: 'Dojo Registration Approved',
          body: `${dojo.name} has been approved by the Grand Master and is now listed as Approved.`,
          notificationType: 'DOJO_APPROVAL',
          referenceType: 'DOJO_APPLICATION',
          referenceId: applicationId,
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

      if (app.approvedDojoId) {
        await tx.dojo.update({
          where: { id: app.approvedDojoId },
          data: {
            approvalStatus: 'REJECTED',
            rejectionReason: dto.reviewNotes,
          },
        });
      }

      await tx.notification.create({
        data: {
          organisationId: orgId,
          dojoId: app.approvedDojoId ?? null,
          recipientUserId: app.applicantUserId,
          title: 'Dojo Registration Rejected',
          body: `${app.proposedName} was rejected: ${dto.reviewNotes}`,
          notificationType: 'DOJO_REJECTION',
          referenceType: 'DOJO_APPLICATION',
          referenceId: applicationId,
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

      if (app.approvedDojoId) {
        await tx.dojo.update({
          where: { id: app.approvedDojoId },
          data: {
            approvalStatus: 'NEEDS_CORRECTION',
            rejectionReason: dto.reviewNotes,
          },
        });
      }

      await tx.notification.create({
        data: {
          organisationId: orgId,
          dojoId: app.approvedDojoId ?? null,
          recipientUserId: app.applicantUserId,
          title: 'Dojo Registration Needs Info',
          body: `Additional information requested for ${app.proposedName}: ${dto.reviewNotes}`,
          notificationType: 'DOJO_CORRECTION',
          referenceType: 'DOJO_APPLICATION',
          referenceId: applicationId,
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

  // ==========================================================================
  // MASTER & DOJO & CANDIDATE REGISTRATION WITH GENERATED CREDENTIALS
  // ==========================================================================

  private generateTemporaryPassword(): string {
    const raw = crypto.randomBytes(9).toString('base64url');
    return `Koms@${raw.slice(0, 10)}`;
  }

  private hashPassword(password: string): string {
    const salt = crypto.randomBytes(16).toString('hex');
    const derived = crypto.scryptSync(password, salt, 64).toString('hex');
    return `scrypt:${salt}:${derived}`;
  }

  private async provisionSupabaseUser(
    email: string,
    phone: string,
    password: string,
    fullName: string,
  ): Promise<{ userId: string; mode: 'SUPABASE_ADMIN' | 'LOCAL_PROVISIONED' }> {
    const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
    const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
    if (supabaseUrl && serviceRoleKey) {
      const res = await fetch(`${supabaseUrl}/auth/v1/admin/users`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          apikey: serviceRoleKey,
          Authorization: `Bearer ${serviceRoleKey}`,
        },
        body: JSON.stringify({
          email,
          phone,
          password,
          email_confirm: true,
          phone_confirm: true,
          user_metadata: { full_name: fullName },
        }),
      });
      if (res.ok) {
        const json = (await res.json()) as { id?: string };
        if (json.id) {
          return { userId: json.id, mode: 'SUPABASE_ADMIN' };
        }
      }
    }
    return { userId: crypto.randomUUID(), mode: 'LOCAL_PROVISIONED' };
  }

  async registerMasterAccount(session: AuthUserSession, dto: RegisterMasterAccountDto) {
    const cleanPhone = dto.phone.trim();
    const generatedEmail =
      dto.email?.trim().toLowerCase() ||
      `master.${cleanPhone.replace(/[^0-9]/g, '') || crypto.randomBytes(3).toString('hex')}@koms.local`;
    const tempPassword = this.generateTemporaryPassword();
    const passwordHash = this.hashPassword(tempPassword);
    const provisioned = await this.provisionSupabaseUser(
      generatedEmail,
      cleanPhone,
      tempPassword,
      dto.fullName.trim(),
    );

    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existingMasterCount = await tx.masterAuthorisation.count({
        where: { organisationId: orgId },
      });
      const masterCode = `MASTER-KOMS-${String(existingMasterCount + 1).padStart(6, '0')}`;

      const profile = await tx.profile.create({
        data: {
          id: provisioned.userId,
          fullName: dto.fullName.trim(),
          email: generatedEmail,
          phone: cleanPhone,
          avatarUrl: dto.profileImageUrl?.trim() || null,
          age: dto.age,
          professionalWork: dto.professionalWork?.trim() || null,
          accountCode: masterCode,
          passwordHash,
          mustChangePassword: true,
          isActive: true,
        },
      });

      const auth = await tx.masterAuthorisation.create({
        data: {
          organisationId: orgId,
          userId: profile.id,
          masterCode,
          status: 'APPROVED',
          qualification: dto.beltRank,
          experienceYears: dto.experienceYears,
          trainedUnder: dto.trainedUnder?.trim() || null,
          achievements: dto.achievements?.trim() || null,
          age: dto.age,
          professionalWork: dto.professionalWork?.trim() || null,
          profileImageUrl: dto.profileImageUrl?.trim() || null,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_ACCOUNT_CREATED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: auth.id,
          metadata: {
            masterCode,
            fullName: profile.fullName,
            beltRank: dto.beltRank,
            authProvisioningMode: provisioned.mode,
          },
        },
      });

      return {
        userId: profile.id,
        authorisationId: auth.id,
        masterCode,
        fullName: profile.fullName,
        email: profile.email,
        phone: profile.phone,
        beltRank: dto.beltRank,
        experienceYears: dto.experienceYears,
        temporaryPassword: tempPassword,
        mustChangePassword: true,
        authProvisioningMode: provisioned.mode,
      };
    });
  }

  async registerDojoWithMaster(session: AuthUserSession, dto: RegisterDojoDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const masterProfile = await tx.profile.findUnique({
        where: { id: dto.primaryMasterUserId },
        select: { id: true, fullName: true, phone: true, avatarUrl: true },
      });
      if (!masterProfile) {
        throw new NotFoundException('Primary Master profile not found');
      }

      const masterAuth = await tx.masterAuthorisation.findUnique({
        where: { organisationId_userId: { organisationId: orgId, userId: masterProfile.id } },
      });

      const code = (
        dto.dojoCode?.trim() ||
        dto.dojoName
          .replace(/[^A-Za-z0-9]/g, '')
          .slice(0, 6)
          .toUpperCase() + '-' + crypto.randomBytes(2).toString('hex').toUpperCase()
      ).toUpperCase();

      const trainingInfo = `Classes: ${dto.classDays.join(', ')}`;
      const dojo = await tx.dojo.create({
        data: {
          organisationId: orgId,
          name: dto.dojoName.trim(),
          code,
          address: dto.address?.trim() || null,
          area: dto.area?.trim() || null,
          city: dto.city?.trim() || 'Chennai',
          contactNumber: dto.contactNumber.trim(),
          coverImageUrl: dto.coverImageUrl?.trim() || null,
          trainingInfo,
          entryFeeInr: dto.entryFeeInr,
          monthlyFeeInr: dto.monthlyFeeInr,
          googleMapsUrl: dto.googleMapsUrl.trim(),
          latitude: dto.latitude ?? null,
          longitude: dto.longitude ?? null,
          classDays: dto.classDays,
          approvalStatus: 'PENDING',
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

      const masterRole = await tx.role.findUnique({ where: { code: RoleCode.MASTER } });
      if (masterRole) {
        await tx.userRoleAssignment.create({
          data: {
            userId: masterProfile.id,
            roleId: masterRole.id,
            organisationId: orgId,
            dojoId: dojo.id,
            isActive: true,
            assignedByUserId: session.userId,
          },
        });
      }

      await tx.dojoInstructor.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          userId: masterProfile.id,
          fullName: masterProfile.fullName,
          phone: masterProfile.phone ?? dto.contactNumber.trim(),
          beltRank: masterAuth?.qualification ?? null,
          experienceYears: masterAuth?.experienceYears ?? null,
          profileImageUrl: masterAuth?.profileImageUrl ?? masterProfile.avatarUrl ?? null,
          isPrimary: true,
          status: 'ACTIVE',
        },
      });

      for (const extra of dto.additionalInstructors ?? []) {
        await tx.dojoInstructor.create({
          data: {
            organisationId: orgId,
            dojoId: dojo.id,
            fullName: extra.fullName.trim(),
            phone: extra.phone?.trim() || null,
            beltRank: extra.beltRank?.trim() || null,
            experienceYears: extra.experienceYears ?? null,
            profileImageUrl: extra.profileImageUrl?.trim() || null,
            isPrimary: false,
            status: extra.status ?? 'ACTIVE',
          },
        });
      }

      const app = await tx.dojoApplication.create({
        data: {
          organisationId: orgId,
          masterAuthorisationId: masterAuth?.id ?? null,
          applicantUserId: masterProfile.id,
          proposedName: dojo.name,
          proposedCode: dojo.code,
          address: dojo.address,
          area: dojo.area,
          city: dojo.city,
          contactNumber: dojo.contactNumber,
          masterExperience: masterAuth?.experienceYears != null ? `${masterAuth.experienceYears} years` : null,
          trainedUnder: masterAuth?.trainedUnder ?? null,
          achievements: masterAuth?.achievements ?? null,
          trainingTimings: trainingInfo,
          entryFeeInr: dto.entryFeeInr,
          monthlyFeeInr: dto.monthlyFeeInr,
          googleMapsUrl: dojo.googleMapsUrl,
          classDays: dto.classDays,
          approvedDojoId: dojo.id,
          status: 'PENDING',
        },
      });

      const gmAssignments = await tx.userRoleAssignment.findMany({
        where: { organisationId: orgId, isActive: true, role: { code: RoleCode.GRAND_MASTER } },
        select: { userId: true },
        distinct: ['userId'],
      });
      const gmBody = `${dojo.name} has been registered by Master ${masterProfile.fullName}${masterAuth?.qualification ? ` (${masterAuth.qualification})` : ''}. Please review the Master profile and dojo details.`;

      for (const gm of gmAssignments) {
        const notif = await tx.notification.create({
          data: {
            organisationId: orgId,
            dojoId: dojo.id,
            recipientUserId: gm.userId,
            title: 'New Dojo Registration Request',
            body: gmBody,
            notificationType: 'DOJO_APPROVAL_REQUEST',
            referenceType: 'DOJO_APPLICATION',
            referenceId: app.id,
          },
        });
        await tx.notificationOutbox.create({
          data: {
            organisationId: orgId,
            notificationId: notif.id,
            status: 'PENDING',
            payload: {
              title: notif.title,
              body: notif.body,
              notificationType: 'DOJO_APPROVAL_REQUEST',
              referenceType: 'DOJO_APPLICATION',
              referenceId: app.id,
              dojoId: dojo.id,
            },
          },
        });
      }

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'DOJO_REGISTERED_PENDING_APPROVAL',
          entityType: 'DOJO',
          entityId: dojo.id,
          metadata: {
            dojoName: dojo.name,
            dojoCode: dojo.code,
            primaryMaster: masterProfile.fullName,
            applicationId: app.id,
          },
        },
      });

      return {
        dojoId: dojo.id,
        dojoName: dojo.name,
        dojoCode: dojo.code,
        approvalStatus: dojo.approvalStatus,
        applicationId: app.id,
        primaryMasterUserId: masterProfile.id,
        primaryMasterName: masterProfile.fullName,
      };
    });
  }

  async addDojoInstructor(session: AuthUserSession, dojoId: string, dto: DojoInstructorInputDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const dojo = await tx.dojo.findFirst({ where: { id: dojoId, organisationId: orgId } });
      if (!dojo) throw new NotFoundException('Dojo not found');

      const instructor = await tx.dojoInstructor.create({
        data: {
          organisationId: orgId,
          dojoId,
          fullName: dto.fullName.trim(),
          phone: dto.phone?.trim() || null,
          beltRank: dto.beltRank?.trim() || null,
          experienceYears: dto.experienceYears ?? null,
          profileImageUrl: dto.profileImageUrl?.trim() || null,
          isPrimary: false,
          status: dto.status ?? 'ACTIVE',
        },
      });
      return instructor;
    });
  }

  async removeDojoInstructor(session: AuthUserSession, dojoId: string, instructorId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.dojoInstructor.findFirst({
        where: { id: instructorId, dojoId, organisationId: orgId },
      });
      if (!existing) throw new NotFoundException('Instructor not found');
      if (existing.isPrimary) {
        throw new BadRequestException('Cannot remove the primary instructor');
      }
      await tx.dojoInstructor.delete({ where: { id: instructorId } });
      return { deleted: true, instructorId };
    });
  }

  async registerCandidateAccount(
    _session: AuthUserSession,
    _dojoId: string,
    _dto: RegisterCandidateAccountDto,
  ): Promise<never> {
    throw new ForbiddenException(
      'Grand Master role is restricted from managing individual student accounts; only Dojo Masters manage dojo students.',
    );
  }

  async getOnboardingOverview(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const [auths, dojos, memberships] = await Promise.all([
        tx.masterAuthorisation.findMany({
          where: { organisationId: orgId },
          include: {
            user: {
              select: {
                id: true,
                fullName: true,
                email: true,
                phone: true,
                avatarUrl: true,
                age: true,
                professionalWork: true,
                accountCode: true,
                isActive: true,
                roleAssignments: {
                  where: { organisationId: orgId, isActive: true, role: { code: RoleCode.MASTER } },
                  include: { dojo: { select: { id: true, name: true, code: true, approvalStatus: true } } },
                },
              },
            },
          },
          orderBy: { createdAt: 'desc' },
        }),
        tx.dojo.findMany({
          where: { organisationId: orgId },
          include: {
            instructors: { where: { status: 'ACTIVE' }, orderBy: [{ isPrimary: 'desc' }, { createdAt: 'asc' }] },
          },
          orderBy: { createdAt: 'desc' },
        }),
        tx.membership.groupBy({
          by: ['dojoId'],
          where: { organisationId: orgId, status: 'ACTIVE' },
          _count: { _all: true },
        }),
      ]);

      const countByDojo = new Map<string, number>();
      memberships.forEach((m) => countByDojo.set(m.dojoId, m._count._all));

      const pendingApprovals = dojos.filter((d) => d.approvalStatus === 'PENDING').length;
      const approvedDojos = dojos.filter((d) => d.approvalStatus === 'APPROVED').length;
      const rejectedRegistrations = dojos.filter((d) => d.approvalStatus === 'REJECTED').length;

      return {
        stats: {
          totalMasters: auths.length,
          totalDojos: dojos.length,
          pendingApprovals,
          approvedDojos,
          rejectedRegistrations,
        },
        masters: auths.map((a) => {
          const linkedDojo = a.user.roleAssignments[0]?.dojo ?? null;
          return {
            userId: a.userId,
            masterCode: a.masterCode ?? a.user.accountCode ?? `MASTER-${a.userId.slice(0, 6).toUpperCase()}`,
            fullName: a.user.fullName,
            email: a.user.email,
            phone: a.user.phone,
            beltRank: a.qualification,
            experienceYears: a.experienceYears,
            age: a.age ?? a.user.age,
            professionalWork: a.professionalWork ?? a.user.professionalWork,
            trainedUnder: a.trainedUnder,
            achievements: a.achievements,
            profileImageUrl: a.profileImageUrl ?? a.user.avatarUrl,
            approvalStatus: linkedDojo?.approvalStatus ?? a.status,
            accountActive: a.user.isActive,
            dojoId: linkedDojo?.id ?? null,
            dojoName: linkedDojo?.name ?? null,
            candidateCount: linkedDojo ? (countByDojo.get(linkedDojo.id) ?? 0) : 0,
          };
        }),
        dojos: dojos.map((d) => ({
          id: d.id,
          name: d.name,
          code: d.code,
          approvalStatus: d.approvalStatus,
          primaryMasterName: d.instructors.find((i) => i.isPrimary)?.fullName ?? null,
          classDays: Array.isArray(d.classDays) ? d.classDays : [],
          entryFeeInr: d.entryFeeInr != null ? Number(d.entryFeeInr) : null,
          monthlyFeeInr: d.monthlyFeeInr != null ? Number(d.monthlyFeeInr) : null,
          contactNumber: d.contactNumber,
          googleMapsUrl: d.googleMapsUrl,
          candidateCount: countByDojo.get(d.id) ?? 0,
        })),
      };
    });
  }

  async onboardMasterAndDojo(session: AuthUserSession, dto: OnboardingMasterDojoDto) {
    const cleanPhone = dto.master.phone.trim();
    const generatedEmail =
      dto.master.email?.trim().toLowerCase() ||
      `master.${cleanPhone.replace(/[^0-9]/g, '') || crypto.randomBytes(3).toString('hex')}@koms.local`;
    const tempPassword = this.generateTemporaryPassword();
    const passwordHash = this.hashPassword(tempPassword);
    const provisioned = await this.provisionSupabaseUser(
      generatedEmail,
      cleanPhone,
      tempPassword,
      dto.master.fullName.trim(),
    );

    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existingMasterCount = await tx.masterAuthorisation.count({
        where: { organisationId: orgId },
      });
      const masterCode = `MASTER-KOMS-${String(existingMasterCount + 1).padStart(6, '0')}`;

      const profile = await tx.profile.create({
        data: {
          id: provisioned.userId,
          fullName: dto.master.fullName.trim(),
          email: generatedEmail,
          phone: cleanPhone,
          avatarUrl: dto.master.profileImageUrl?.trim() || null,
          age: dto.master.age,
          professionalWork: dto.master.professionalWork?.trim() || null,
          accountCode: masterCode,
          passwordHash,
          mustChangePassword: true,
          isActive: true,
        },
      });

      const auth = await tx.masterAuthorisation.create({
        data: {
          organisationId: orgId,
          userId: profile.id,
          masterCode,
          status: 'APPROVED',
          qualification: dto.master.beltRank,
          experienceYears: dto.master.experienceYears,
          trainedUnder: dto.master.trainedUnder?.trim() || null,
          achievements: dto.master.achievements?.trim() || null,
          age: dto.master.age,
          professionalWork: dto.master.professionalWork?.trim() || null,
          profileImageUrl: dto.master.profileImageUrl?.trim() || null,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      const code = (
        dto.dojoCode?.trim() ||
        dto.dojoName
          .replace(/[^A-Za-z0-9]/g, '')
          .slice(0, 6)
          .toUpperCase() + '-' + crypto.randomBytes(2).toString('hex').toUpperCase()
      ).toUpperCase();

      const trainingInfo = `Classes: ${dto.classDays.join(', ')}`;
      const dojo = await tx.dojo.create({
        data: {
          organisationId: orgId,
          name: dto.dojoName.trim(),
          code,
          address: dto.address?.trim() || null,
          area: dto.area?.trim() || null,
          city: dto.city?.trim() || 'Chennai',
          contactNumber: dto.contactNumber.trim(),
          coverImageUrl: dto.coverImageUrl?.trim() || dto.master.profileImageUrl?.trim() || null,
          trainingInfo,
          entryFeeInr: dto.entryFeeInr,
          monthlyFeeInr: dto.monthlyFeeInr,
          googleMapsUrl: dto.googleMapsUrl.trim(),
          latitude: dto.latitude ?? null,
          longitude: dto.longitude ?? null,
          classDays: dto.classDays,
          approvalStatus: 'PENDING',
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

      const masterRole = await tx.role.findUnique({ where: { code: RoleCode.MASTER } });
      if (masterRole) {
        await tx.userRoleAssignment.create({
          data: {
            userId: profile.id,
            roleId: masterRole.id,
            organisationId: orgId,
            dojoId: dojo.id,
            isActive: true,
            assignedByUserId: session.userId,
          },
        });
      }

      await tx.dojoInstructor.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          userId: profile.id,
          fullName: profile.fullName,
          phone: profile.phone ?? dto.contactNumber.trim(),
          beltRank: dto.master.beltRank,
          experienceYears: dto.master.experienceYears,
          profileImageUrl: dto.master.profileImageUrl?.trim() || null,
          isPrimary: true,
          status: 'ACTIVE',
        },
      });

      for (const extra of dto.additionalInstructors ?? []) {
        await tx.dojoInstructor.create({
          data: {
            organisationId: orgId,
            dojoId: dojo.id,
            fullName: extra.fullName.trim(),
            phone: extra.phone?.trim() || null,
            beltRank: extra.beltRank?.trim() || null,
            experienceYears: extra.experienceYears ?? null,
            profileImageUrl: extra.profileImageUrl?.trim() || null,
            isPrimary: false,
            status: extra.status ?? 'ACTIVE',
          },
        });
      }

      const app = await tx.dojoApplication.create({
        data: {
          organisationId: orgId,
          masterAuthorisationId: auth.id,
          applicantUserId: profile.id,
          proposedName: dojo.name,
          proposedCode: dojo.code,
          address: dojo.address,
          area: dojo.area,
          city: dojo.city,
          contactNumber: dojo.contactNumber,
          masterExperience: `${dto.master.experienceYears} years`,
          trainedUnder: dto.master.trainedUnder?.trim() || null,
          achievements: dto.master.achievements?.trim() || null,
          trainingTimings: trainingInfo,
          entryFeeInr: dto.entryFeeInr,
          monthlyFeeInr: dto.monthlyFeeInr,
          googleMapsUrl: dojo.googleMapsUrl,
          classDays: dto.classDays,
          approvedDojoId: dojo.id,
          status: 'PENDING',
        },
      });

      const gmAssignments = await tx.userRoleAssignment.findMany({
        where: { organisationId: orgId, isActive: true, role: { code: RoleCode.GRAND_MASTER } },
        select: { userId: true },
        distinct: ['userId'],
      });
      const gmBody = `${dojo.name} has been registered by Master ${profile.fullName} (${dto.master.beltRank}). Please review the Master profile and dojo details.`;

      for (const gm of gmAssignments) {
        const notif = await tx.notification.create({
          data: {
            organisationId: orgId,
            dojoId: dojo.id,
            recipientUserId: gm.userId,
            title: 'New Dojo Registration Request',
            body: gmBody,
            notificationType: 'DOJO_APPROVAL_REQUEST',
            referenceType: 'DOJO_APPLICATION',
            referenceId: app.id,
          },
        });
        await tx.notificationOutbox.create({
          data: {
            organisationId: orgId,
            notificationId: notif.id,
            status: 'PENDING',
            payload: {
              title: notif.title,
              body: notif.body,
              notificationType: 'DOJO_APPROVAL_REQUEST',
              referenceType: 'DOJO_APPLICATION',
              referenceId: app.id,
              dojoId: dojo.id,
            },
          },
        });
      }

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: dojo.id,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_AND_DOJO_ONBOARDED',
          entityType: 'DOJO',
          entityId: dojo.id,
          metadata: {
            masterCode,
            masterName: profile.fullName,
            dojoName: dojo.name,
            dojoCode: dojo.code,
            applicationId: app.id,
            authProvisioningMode: provisioned.mode,
          },
        },
      });

      return {
        userId: profile.id,
        masterCode,
        fullName: profile.fullName,
        email: profile.email,
        phone: profile.phone,
        beltRank: dto.master.beltRank,
        experienceYears: dto.master.experienceYears,
        temporaryPassword: tempPassword,
        mustChangePassword: true,
        accountStatus: 'ACTIVE',
        dojoId: dojo.id,
        dojoName: dojo.name,
        dojoCode: dojo.code,
        approvalStatus: dojo.approvalStatus,
        applicationId: app.id,
        authProvisioningMode: provisioned.mode,
      };
    });
  }

  // ==========================================================================
  // DOJO MASTER APPROVALS & APPROVED MASTERS MANAGEMENT
  // ==========================================================================

  private async createMasterNotificationAndOutbox(
    tx: Prisma.TransactionClient,
    orgId: string,
    dojoId: string | null,
    recipientUserId: string,
    title: string,
    body: string,
    notificationType: string,
    referenceId: string,
  ) {
    const notif = await tx.notification.create({
      data: {
        organisationId: orgId,
        dojoId,
        recipientUserId,
        title,
        body,
        notificationType,
        referenceType: 'MASTER_AUTHORISATION',
        referenceId,
      },
    });
    await tx.notificationOutbox.create({
      data: {
        organisationId: orgId,
        notificationId: notif.id,
        status: 'PENDING',
        payload: { title, body, notificationType, referenceId },
      },
    });
  }

  async listMasterApplications(session: AuthUserSession, query: MasterApplicationQueryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const allRows = await tx.masterAuthorisation.findMany({
        where: { organisationId: orgId },
        include: {
          user: {
            select: {
              id: true,
              fullName: true,
              email: true,
              phone: true,
              avatarUrl: true,
              isActive: true,
              accountCode: true,
              roleAssignments: {
                where: { organisationId: orgId, role: { code: RoleCode.MASTER } },
                include: { dojo: { select: { id: true, name: true, code: true } } },
                take: 1,
              },
            },
          },
          reviewedBy: { select: { fullName: true } },
        },
        orderBy: { updatedAt: 'desc' },
      });

      const stats = {
        totalApplications: allRows.length,
        pendingApplications: allRows.filter((r) => r.status === 'PENDING').length,
        approvedMasters: allRows.filter((r) => r.status === 'APPROVED').length,
        rejectedApplications: allRows.filter((r) => r.status === 'REJECTED').length,
        suspendedMasters: allRows.filter((r) => r.status === 'SUSPENDED' || r.status === 'REVOKED').length,
        actionRequiredApplications: allRows.filter((r) => r.status === 'ACTION_REQUIRED').length,
      };

      const q = query.q?.trim().toLowerCase() ?? '';
      const status = query.status ?? 'ALL';
      const filtered = allRows.filter((r) => {
        const matchesStatus =
          status === 'ALL' ||
          (status === 'SUSPENDED'
            ? r.status === 'SUSPENDED' || r.status === 'REVOKED'
            : r.status === status);
        const dojoName = r.dojoName ?? r.user.roleAssignments[0]?.dojo?.name ?? '';
        const appCode = r.applicationCode ?? r.masterCode ?? r.id;
        const matchesQ =
          !q ||
          r.user.fullName.toLowerCase().includes(q) ||
          r.user.email.toLowerCase().includes(q) ||
          (r.user.phone ?? '').toLowerCase().includes(q) ||
          dojoName.toLowerCase().includes(q) ||
          appCode.toLowerCase().includes(q);
        return matchesStatus && matchesQ;
      });

      return {
        stats,
        items: filtered.map((r) => {
          const assignedDojo = r.user.roleAssignments[0]?.dojo;
          return {
            id: r.id,
            userId: r.userId,
            applicationCode: r.applicationCode ?? r.masterCode ?? `APP-${r.id.slice(0, 8).toUpperCase()}`,
            masterCode: r.masterCode ?? r.user.accountCode ?? null,
            fullName: r.user.fullName,
            email: r.user.email,
            phone: r.user.phone,
            profilePhotoUrl: r.profileImageUrl ?? r.user.avatarUrl,
            address: r.address,
            dojoId: assignedDojo?.id ?? null,
            dojoName: r.dojoName ?? assignedDojo?.name ?? null,
            dojoLogoUrl: r.dojoLogoUrl,
            dojoAddress: r.dojoAddress,
            dojoDescription: r.dojoDescription,
            categoryId: r.categoryId,
            categoryName: r.categoryName,
            styleId: r.styleId,
            styleName: r.styleName,
            qualification: r.qualification,
            experienceYears: r.experienceYears,
            supportingDocs: Array.isArray(r.supportingDocs) ? r.supportingDocs : [],
            emailVerified: r.emailVerified,
            phoneVerified: r.phoneVerified,
            status: r.status,
            accountActive: r.user.isActive,
            rejectionReason: r.rejectionReason,
            correctionNotes: r.correctionNotes,
            reviewedByName: r.reviewedBy?.fullName ?? null,
            reviewedAt: r.reviewedAt?.toISOString() ?? null,
            submittedAt: r.createdAt.toISOString(),
          };
        }),
      };
    });
  }

  async getMasterApplicationDetail(session: AuthUserSession, authId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const r = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: {
          user: {
            select: {
              id: true,
              fullName: true,
              email: true,
              phone: true,
              avatarUrl: true,
              isActive: true,
              accountCode: true,
              mustChangePassword: true,
              roleAssignments: {
                where: { organisationId: orgId, role: { code: RoleCode.MASTER } },
                include: { dojo: { select: { id: true, name: true, code: true } } },
                take: 1,
              },
            },
          },
          reviewedBy: { select: { fullName: true } },
          approvalHistory: {
            include: { actionBy: { select: { fullName: true } } },
            orderBy: { actionDate: 'desc' },
          },
        },
      });
      if (!r) throw new NotFoundException('Master application not found');
      const assignedDojo = r.user.roleAssignments[0]?.dojo;
      return {
        id: r.id,
        userId: r.userId,
        applicationCode: r.applicationCode ?? r.masterCode ?? `APP-${r.id.slice(0, 8).toUpperCase()}`,
        masterCode: r.masterCode ?? r.user.accountCode ?? null,
        fullName: r.user.fullName,
        email: r.user.email,
        phone: r.user.phone,
        profilePhotoUrl: r.profileImageUrl ?? r.user.avatarUrl,
        address: r.address,
        dojoId: assignedDojo?.id ?? null,
        dojoName: r.dojoName ?? assignedDojo?.name ?? null,
        dojoLogoUrl: r.dojoLogoUrl,
        dojoAddress: r.dojoAddress,
        dojoDescription: r.dojoDescription,
        categoryId: r.categoryId,
        categoryName: r.categoryName,
        styleId: r.styleId,
        styleName: r.styleName,
        qualification: r.qualification,
        experienceYears: r.experienceYears,
        trainedUnder: r.trainedUnder,
        achievements: r.achievements,
        supportingDocs: Array.isArray(r.supportingDocs) ? r.supportingDocs : [],
        emailVerified: r.emailVerified,
        phoneVerified: r.phoneVerified,
        status: r.status,
        accountActive: r.user.isActive,
        mustChangePassword: r.user.mustChangePassword,
        rejectionReason: r.rejectionReason,
        correctionNotes: r.correctionNotes,
        notes: r.notes,
        reviewedByName: r.reviewedBy?.fullName ?? null,
        reviewedAt: r.reviewedAt?.toISOString() ?? null,
        submittedAt: r.createdAt.toISOString(),
        approvalHistory: r.approvalHistory.map((h) => ({
          id: h.id,
          previousStatus: h.previousStatus,
          newStatus: h.newStatus,
          actionByName: h.actionBy?.fullName ?? 'System',
          actionDate: h.actionDate.toISOString(),
          remarks: h.remarks,
        })),
      };
    });
  }

  async approveMasterApplication(
    session: AuthUserSession,
    authId: string,
    dto: ApproveMasterApplicationDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: { user: true },
      });
      if (!app) throw new NotFoundException('Master application not found');

      let dojoId = dto.dojoId ?? null;
      if (!dojoId) {
        const existingRole = await tx.userRoleAssignment.findFirst({
          where: { userId: app.userId, organisationId: orgId, role: { code: RoleCode.MASTER } },
          select: { dojoId: true },
        });
        dojoId = existingRole?.dojoId ?? null;
      }

      if (!dojoId) {
        const baseName = (app.dojoName || `${app.user.fullName} Dojo`).trim();
        const code =
          baseName.replace(/[^A-Za-z0-9]/g, '').slice(0, 6).toUpperCase() +
          '-' +
          crypto.randomBytes(2).toString('hex').toUpperCase();
        const createdDojo = await tx.dojo.create({
          data: {
            organisationId: orgId,
            name: baseName,
            code,
            address: app.dojoAddress ?? app.address ?? null,
            city: 'Chennai',
            contactNumber: app.user.phone ?? null,
            email: app.user.email,
            logoUrl: app.dojoLogoUrl ?? null,
            description: app.dojoDescription ?? null,
            categoryId: app.categoryId ?? null,
            styleNames: app.styleName ? [app.styleName] : [],
            approvalStatus: 'APPROVED',
            approvedByUserId: session.userId,
            approvedAt: new Date(),
            isActive: true,
            isPublic: true,
          },
        });
        dojoId = createdDojo.id;
        await tx.dojoSetting.create({
          data: {
            organisationId: orgId,
            dojoId: createdDojo.id,
            timezone: 'Asia/Kolkata',
            currencyCode: 'INR',
            attendanceGraceMinutes: 15,
            allowPublicRegistration: true,
          },
        });
      }

      const masterCode =
        app.masterCode ??
        app.user.accountCode ??
        `MASTER-KOMS-${String((await tx.masterAuthorisation.count({ where: { organisationId: orgId } })) + 1).padStart(6, '0')}`;

      await tx.profile.update({
        where: { id: app.userId },
        data: { isActive: true, accountCode: masterCode },
      });

      const masterRole = await tx.role.findUnique({ where: { code: RoleCode.MASTER } });
      if (!masterRole) throw new ServiceUnavailableException('MASTER role missing');

      const existingAssignment = await tx.userRoleAssignment.findFirst({
        where: { userId: app.userId, organisationId: orgId, dojoId, roleId: masterRole.id },
      });
      if (existingAssignment) {
        await tx.userRoleAssignment.update({
          where: { id: existingAssignment.id },
          data: { isActive: true, revokedAt: null, assignedByUserId: session.userId },
        });
      } else {
        await tx.userRoleAssignment.create({
          data: {
            userId: app.userId,
            roleId: masterRole.id,
            organisationId: orgId,
            dojoId,
            isActive: true,
            assignedByUserId: session.userId,
          },
        });
      }

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          status: 'APPROVED',
          masterCode,
          rejectionReason: null,
          correctionNotes: null,
          notes: dto.remarks?.trim() || app.notes,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: orgId,
          authorisationId: authId,
          previousStatus: app.status,
          newStatus: 'APPROVED',
          actionByUserId: session.userId,
          remarks: dto.remarks?.trim() || 'Application approved by Grand Master',
        },
      });

      await this.createMasterNotificationAndOutbox(
        tx,
        orgId,
        dojoId,
        app.userId,
        'Dojo Master Application Approved',
        `Congratulations ${app.user.fullName}! Your Dojo Master application (${masterCode}) is approved.`,
        'MASTER_APPROVAL',
        authId,
      );

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_APPLICATION_APPROVED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: { masterCode, dojoId, previousStatus: app.status },
        },
      });

      return { id: updated.id, status: updated.status, masterCode, dojoId };
    });
  }

  async rejectMasterApplication(
    session: AuthUserSession,
    authId: string,
    dto: RejectMasterApplicationDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: { user: true },
      });
      if (!app) throw new NotFoundException('Master application not found');

      await tx.userRoleAssignment.updateMany({
        where: { userId: app.userId, organisationId: orgId, role: { code: RoleCode.MASTER } },
        data: { isActive: false, revokedAt: new Date() },
      });

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          status: 'REJECTED',
          rejectionReason: dto.reason.trim(),
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: orgId,
          authorisationId: authId,
          previousStatus: app.status,
          newStatus: 'REJECTED',
          actionByUserId: session.userId,
          remarks: dto.reason.trim(),
        },
      });

      await this.createMasterNotificationAndOutbox(
        tx,
        orgId,
        null,
        app.userId,
        'Dojo Master Application Rejected',
        `Your Dojo Master application was rejected. Reason: ${dto.reason.trim()}`,
        'MASTER_REJECTION',
        authId,
      );

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_APPLICATION_REJECTED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: { reason: dto.reason.trim(), previousStatus: app.status },
        },
      });

      return { id: updated.id, status: updated.status };
    });
  }

  async requestMasterApplicationCorrection(
    session: AuthUserSession,
    authId: string,
    dto: RequestCorrectionMasterApplicationDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: { user: true },
      });
      if (!app) throw new NotFoundException('Master application not found');

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          status: 'ACTION_REQUIRED',
          correctionNotes: dto.comments.trim(),
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: orgId,
          authorisationId: authId,
          previousStatus: app.status,
          newStatus: 'ACTION_REQUIRED',
          actionByUserId: session.userId,
          remarks: dto.comments.trim(),
        },
      });

      await this.createMasterNotificationAndOutbox(
        tx,
        orgId,
        null,
        app.userId,
        'Correction Required on Master Application',
        `Grand Master requested corrections: ${dto.comments.trim()}`,
        'MASTER_CORRECTION_REQUIRED',
        authId,
      );

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_APPLICATION_CORRECTION_REQUESTED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: { comments: dto.comments.trim() },
        },
      });

      return { id: updated.id, status: updated.status };
    });
  }

  async suspendApprovedMaster(
    session: AuthUserSession,
    authId: string,
    dto: SuspendOrReactivateMasterDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: { user: true },
      });
      if (!app) throw new NotFoundException('Master record not found');

      await tx.profile.update({
        where: { id: app.userId },
        data: { isActive: false },
      });

      await tx.userRoleAssignment.updateMany({
        where: { userId: app.userId, organisationId: orgId, role: { code: RoleCode.MASTER } },
        data: { isActive: false, revokedAt: new Date() },
      });

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          status: 'SUSPENDED',
          notes: dto.remarks?.trim() || app.notes,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: orgId,
          authorisationId: authId,
          previousStatus: app.status,
          newStatus: 'SUSPENDED',
          actionByUserId: session.userId,
          remarks: dto.remarks?.trim() || 'Master account suspended by Grand Master',
        },
      });

      await this.createMasterNotificationAndOutbox(
        tx,
        orgId,
        null,
        app.userId,
        'Master Account Suspended',
        `Your Dojo Master account has been suspended.${dto.remarks ? ` Reason: ${dto.remarks.trim()}` : ''}`,
        'MASTER_SUSPENDED',
        authId,
      );

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_ACCOUNT_SUSPENDED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: { userId: app.userId, remarks: dto.remarks ?? null },
        },
      });

      return { id: updated.id, status: updated.status, accountActive: false };
    });
  }

  async reactivateApprovedMaster(
    session: AuthUserSession,
    authId: string,
    dto: SuspendOrReactivateMasterDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
        include: { user: true },
      });
      if (!app) throw new NotFoundException('Master record not found');

      await tx.profile.update({
        where: { id: app.userId },
        data: { isActive: true },
      });

      await tx.userRoleAssignment.updateMany({
        where: { userId: app.userId, organisationId: orgId, role: { code: RoleCode.MASTER } },
        data: { isActive: true, revokedAt: null },
      });

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          status: 'APPROVED',
          notes: dto.remarks?.trim() || app.notes,
          reviewedByUserId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: orgId,
          authorisationId: authId,
          previousStatus: app.status,
          newStatus: 'APPROVED',
          actionByUserId: session.userId,
          remarks: dto.remarks?.trim() || 'Master account reactivated by Grand Master',
        },
      });

      await this.createMasterNotificationAndOutbox(
        tx,
        orgId,
        null,
        app.userId,
        'Master Account Reactivated',
        'Your Dojo Master account has been reactivated by the Grand Master.',
        'MASTER_REACTIVATED',
        authId,
      );

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MASTER_ACCOUNT_REACTIVATED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: { userId: app.userId, remarks: dto.remarks ?? null },
        },
      });

      return { id: updated.id, status: updated.status, accountActive: true };
    });
  }

  async editApprovedMaster(
    session: AuthUserSession,
    authId: string,
    dto: EditApprovedMasterDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const app = await tx.masterAuthorisation.findFirst({
        where: { id: authId, organisationId: orgId },
      });
      if (!app) throw new NotFoundException('Master record not found');

      if (dto.fullName !== undefined || dto.phone !== undefined) {
        await tx.profile.update({
          where: { id: app.userId },
          data: {
            ...(dto.fullName !== undefined ? { fullName: dto.fullName.trim() } : {}),
            ...(dto.phone !== undefined ? { phone: dto.phone.trim() } : {}),
          },
        });
      }

      const updated = await tx.masterAuthorisation.update({
        where: { id: authId },
        data: {
          ...(dto.qualification !== undefined ? { qualification: dto.qualification } : {}),
          ...(dto.experienceYears !== undefined ? { experienceYears: dto.experienceYears } : {}),
          ...(dto.categoryName !== undefined ? { categoryName: dto.categoryName } : {}),
          ...(dto.styleName !== undefined ? { styleName: dto.styleName } : {}),
          ...(dto.dojoName !== undefined ? { dojoName: dto.dojoName } : {}),
          ...(dto.notes !== undefined ? { notes: dto.notes } : {}),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'APPROVED_MASTER_EDITED',
          entityType: 'MASTER_AUTHORISATION',
          entityId: authId,
          metadata: { updatedFields: Object.keys(dto) },
        },
      });

      return updated;
    });
  }
}
