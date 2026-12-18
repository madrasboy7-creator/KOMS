import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Injectable,
  NotFoundException,
  ServiceUnavailableException,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Prisma } from '@prisma/client';
import { createHmac, timingSafeEqual } from 'node:crypto';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import {
  AssignJudgeSlotDto,
  AssignSeniorDto,
  AwardAchievementDto,
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateFeeTypeDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  CreateMasterTournamentDto,
  CreateTournamentCategoryDto,
  IssueCertificateDto,
  MasterApplicationQueryDto,
  MasterPaginationQueryDto,
  MasterReportQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RegisterTournamentParticipantDto,
  RejectApplicationDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
  UpdateDojoSettingsDto,
  UpdateMasterEventDto,
  UpdateMasterStudentDto,
  UpdateSeniorPermissionsDto,
} from './master.dto';

interface QrTokenPayload {
  typ: string;
  mid: string;
  uid: string;
  did: string;
  oid: string;
  num: string;
  iat: number;
  exp: number;
}

@Injectable()
export class MasterService {
  constructor(
    private readonly prismaService: PrismaService,
    private readonly configService: ConfigService,
  ) {}

  private ensureDatabaseConfigured(): void {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }
  }

  private toPaise(amountStr: string): number {
    const parsed = Number(amountStr);
    if (!Number.isFinite(parsed) || parsed < 0) {
      throw new BadRequestException('Invalid INR amount');
    }
    return Math.round(parsed * 100);
  }

  private formatPaise(paise: number): string {
    return (paise / 100).toFixed(2);
  }

  private async withMasterDojoContext<T>(
    session: AuthUserSession,
    dojoId: string,
    fn: (tx: Prisma.TransactionClient, orgId: string) => Promise<T>,
  ): Promise<T> {
    this.ensureDatabaseConfigured();

    if (session.portalRole !== PortalRole.MASTER) {
      throw new ForbiddenException('Master portal assignment is required');
    }

    const assignment = session.assignments.find(
      (a) => a.portalRole === PortalRole.MASTER && a.dojoId === dojoId,
    );
    const resolvedOrgId = assignment?.organisationId ?? (session.dojoId === dojoId ? session.organisationId : null);

    if (!resolvedOrgId) {
      throw new ForbiddenException('You are not assigned as Master for the requested dojo');
    }

    return this.prismaService.withIdentityContext(
      {
        userId: session.userId,
        portalRole: PortalRole.MASTER,
        organisationId: resolvedOrgId,
        dojoId,
      },
      async (tx) => {
        const activeRole = await tx.userRoleAssignment.findFirst({
          where: {
            userId: session.userId,
            organisationId: resolvedOrgId,
            dojoId,
            isActive: true,
            revokedAt: null,
            role: { code: 'MASTER' },
          },
          select: { id: true },
        });
        if (!activeRole) {
          throw new ForbiddenException('Active Master assignment for this dojo could not be verified');
        }
        return fn(tx, resolvedOrgId);
      },
    );
  }

  private async recordAudit(
    tx: Prisma.TransactionClient,
    session: AuthUserSession,
    orgId: string,
    dojoId: string,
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
        actorRole: PortalRole.MASTER,
        action,
        entityType,
        entityId,
        metadata: metadata as Prisma.InputJsonValue,
      },
    });
  }

  async getDashboard(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const now = new Date();
      const todayIso = now.toISOString().slice(0, 10);
      const todayDate = new Date(`${todayIso}T00:00:00.000Z`);

      const [
        dojo,
        totalStudents,
        activeStudents,
        pendingApplications,
        rejectedApplications,
        seniorCount,
        todaySessions,
        allAttendance,
        gradingCount,
        upcomingEvents,
        feeAssessments,
        upcomingTournaments,
        recentAudits,
      ] = await Promise.all([
        tx.dojo.findUnique({
          where: { id: dojoId },
          include: { organisation: { select: { id: true, name: true } } },
        }),
        tx.membership.count({ where: { dojoId } }),
        tx.membership.count({ where: { dojoId, status: 'ACTIVE' } }),
        tx.studentApplication.count({
          where: { dojoId, status: { in: ['PENDING', 'NEEDS_CORRECTION'] } },
        }),
        tx.studentApplication.count({ where: { dojoId, status: 'REJECTED' } }),
        tx.userRoleAssignment.count({
          where: { organisationId: orgId, dojoId, isActive: true, revokedAt: null, role: { code: 'SENIOR' } },
        }),
        tx.attendanceSession.count({ where: { dojoId, sessionDate: todayDate } }),
        tx.attendanceRecord.findMany({
          where: { dojoId },
          select: { status: true },
        }),
        tx.gradingRecord.count({ where: { dojoId } }),
        tx.event.count({ where: { dojoId, endsAt: { gte: now } } }),
        tx.feeAssessment.findMany({
          where: { dojoId },
          select: { status: true, outstandingBalanceInr: true },
        }),
        tx.tournament.count({ where: { hostDojoId: dojoId, tournamentDate: { gte: todayDate } } }),
        tx.auditLog.findMany({
          where: { dojoId },
          orderBy: { createdAt: 'desc' },
          take: 8,
        }),
      ]);

      if (!dojo) {
        throw new NotFoundException('Dojo not found');
      }

      const presentEquivalent = allAttendance.filter(
        (r) => r.status === 'PRESENT' || r.status === 'LATE',
      ).length;
      const attendancePercentage =
        allAttendance.length > 0
          ? Number(((presentEquivalent / allAttendance.length) * 100).toFixed(1))
          : 0;

      const pendingFeesCount = feeAssessments.filter(
        (f) => f.status === 'PENDING' || f.status === 'PARTIAL',
      ).length;
      const outstandingPaise = feeAssessments.reduce(
        (sum, f) => sum + Math.round(Number(f.outstandingBalanceInr) * 100),
        0,
      );

      return {
        dojo: {
          id: dojo.id,
          organisationId: dojo.organisation.id,
          organisationName: dojo.organisation.name,
          name: dojo.name,
          code: dojo.code,
          city: dojo.city,
          state: dojo.state,
          country: dojo.country,
        },
        statistics: {
          totalStudents,
          activeStudents,
          pendingApplications,
          rejectedApplications,
          totalSeniors: seniorCount,
          todayAttendanceSessions: todaySessions,
          attendancePercentage,
          totalGradingRecords: gradingCount,
          upcomingEvents,
          pendingFeeAssessments: pendingFeesCount,
          outstandingFeeBalanceInr: this.formatPaise(outstandingPaise),
          upcomingTournaments,
        },
        recentActivities: recentAudits.map((log) => ({
          id: log.id,
          action: log.action,
          entityType: log.entityType,
          entityId: log.entityId,
          createdAt: log.createdAt.toISOString(),
        })),
      };
    });
  }

  // --- APPLICATIONS ---

  async listApplications(
    session: AuthUserSession,
    dojoId: string,
    query: MasterApplicationQueryDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const where: Prisma.StudentApplicationWhereInput = { dojoId };
      if (query.status) {
        where.status = query.status;
      }
      if (query.from || query.to) {
        where.submittedAt = {
          ...(query.from ? { gte: new Date(`${query.from}T00:00:00.000Z`) } : {}),
          ...(query.to ? { lte: new Date(`${query.to}T23:59:59.999Z`) } : {}),
        };
      }

      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.studentApplication.count({ where }),
        tx.studentApplication.findMany({
          where,
          orderBy: { submittedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((r) => ({
          id: r.id,
          referenceCode: `KOMS-APP-${r.id.slice(0, 8).toUpperCase()}`,
          dojoId: r.dojoId,
          applicantUserId: r.applicantUserId,
          applicantName: r.applicantName,
          applicantEmail: r.applicantEmail,
          applicantPhone: r.applicantPhone,
          dateOfBirth: r.dateOfBirth ? r.dateOfBirth.toISOString().slice(0, 10) : null,
          guardianName: r.guardianName,
          previousExperience: r.previousExperience,
          status: r.status,
          reviewNotes: r.reviewNotes,
          reviewedAt: r.reviewedAt ? r.reviewedAt.toISOString() : null,
          submittedAt: r.submittedAt.toISOString(),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getApplicationDetail(session: AuthUserSession, dojoId: string, applicationId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const r = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
        include: { membership: { select: { id: true, membershipNumber: true, status: true } } },
      });
      if (!r) {
        throw new NotFoundException('Application not found in this dojo');
      }
      return {
        id: r.id,
        referenceCode: `KOMS-APP-${r.id.slice(0, 8).toUpperCase()}`,
        dojoId: r.dojoId,
        applicantUserId: r.applicantUserId,
        applicantName: r.applicantName,
        applicantEmail: r.applicantEmail,
        applicantPhone: r.applicantPhone,
        dateOfBirth: r.dateOfBirth ? r.dateOfBirth.toISOString().slice(0, 10) : null,
        guardianName: r.guardianName,
        previousExperience: r.previousExperience,
        status: r.status,
        reviewNotes: r.reviewNotes,
        reviewedAt: r.reviewedAt ? r.reviewedAt.toISOString() : null,
        submittedAt: r.submittedAt.toISOString(),
        membership: r.membership,
      };
    });
  }

  async approveApplication(
    session: AuthUserSession,
    dojoId: string,
    applicationId: string,
    dto: ReviewApplicationDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const app = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
        include: { dojo: { select: { code: true } }, membership: true },
      });
      if (!app) {
        throw new NotFoundException('Application not found in this dojo');
      }
      if (app.status === 'APPROVED' || app.membership) {
        throw new ConflictException('Application has already been approved');
      }
      if (app.status === 'REJECTED') {
        throw new ConflictException('Rejected applications cannot be approved');
      }

      const now = new Date();
      await tx.studentApplication.update({
        where: { id: app.id },
        data: {
          status: 'APPROVED',
          reviewNotes: dto.reviewNotes ?? null,
          reviewedByMasterId: session.userId,
          reviewedAt: now,
        },
      });

      let membershipId: string | null = null;
      let membershipNumber: string | null = null;

      if (app.applicantUserId) {
        const existingMembership = await tx.membership.findUnique({
          where: { dojoId_userId: { dojoId, userId: app.applicantUserId } },
        });
        if (!existingMembership) {
          const generatedNo = `KOMS-${app.dojo.code}-${app.id.slice(0, 6).toUpperCase()}`;
          const created = await tx.membership.create({
            data: {
              organisationId: orgId,
              dojoId,
              userId: app.applicantUserId,
              applicationId: app.id,
              membershipNumber: generatedNo,
              status: 'ACTIVE',
            },
          });
          membershipId = created.id;
          membershipNumber = created.membershipNumber;

          const studentRole = await tx.role.findUnique({ where: { code: 'STUDENT' } });
          if (studentRole) {
            const existingAssignment = await tx.userRoleAssignment.findFirst({
              where: {
                userId: app.applicantUserId,
                organisationId: orgId,
                dojoId,
                roleId: studentRole.id,
                isActive: true,
                revokedAt: null,
              },
            });
            if (!existingAssignment) {
              await tx.userRoleAssignment.create({
                data: {
                  userId: app.applicantUserId,
                  roleId: studentRole.id,
                  organisationId: orgId,
                  dojoId,
                  assignedByUserId: session.userId,
                  isActive: true,
                },
              });
            }
          }

          await tx.notification.create({
            data: {
              organisationId: orgId,
              dojoId,
              recipientUserId: app.applicantUserId,
              title: 'Registration Approved',
              body: `Welcome to ${app.dojo.code}! Your student membership (${created.membershipNumber}) is now active.`,
              notificationType: 'MEMBERSHIP',
              referenceType: 'MEMBERSHIP',
              referenceId: created.id,
            },
          });
        }
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'APPLICATION_APPROVED', 'student_applications', app.id, {
        membershipId,
        membershipNumber,
        reviewNotes: dto.reviewNotes ?? null,
      });

      return {
        applicationId: app.id,
        status: 'APPROVED',
        membershipId,
        membershipNumber,
        message: membershipId
          ? 'Application approved and Student membership activated.'
          : 'Application approved. Student membership activates once applicant user account is linked.',
      };
    });
  }

  async rejectApplication(
    session: AuthUserSession,
    dojoId: string,
    applicationId: string,
    dto: RejectApplicationDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const app = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
      });
      if (!app) {
        throw new NotFoundException('Application not found in this dojo');
      }
      if (app.status === 'APPROVED') {
        throw new ConflictException('Approved applications cannot be rejected');
      }
      if (app.status === 'REJECTED') {
        throw new ConflictException('Application has already been rejected');
      }

      await tx.studentApplication.update({
        where: { id: app.id },
        data: {
          status: 'REJECTED',
          reviewNotes: dto.reason,
          reviewedByMasterId: session.userId,
          reviewedAt: new Date(),
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'APPLICATION_REJECTED', 'student_applications', app.id, {
        reason: dto.reason,
      });

      return {
        applicationId: app.id,
        status: 'REJECTED',
        message: 'Application rejected.',
      };
    });
  }

  async requestCorrection(
    session: AuthUserSession,
    dojoId: string,
    applicationId: string,
    dto: RequestCorrectionDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const app = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
      });
      if (!app) {
        throw new NotFoundException('Application not found in this dojo');
      }
      if (app.status === 'APPROVED' || app.status === 'REJECTED') {
        throw new ConflictException(`Cannot request correction for ${app.status.toLowerCase()} application`);
      }

      await tx.studentApplication.update({
        where: { id: app.id },
        data: {
          status: 'NEEDS_CORRECTION',
          reviewNotes: dto.notes,
          reviewedByMasterId: session.userId,
          reviewedAt: new Date(),
        },
      });

      if (app.applicantUserId) {
        await tx.notification.create({
          data: {
            organisationId: orgId,
            dojoId,
            recipientUserId: app.applicantUserId,
            title: 'Application Correction Requested',
            body: dto.notes,
            notificationType: 'MEMBERSHIP',
            referenceType: 'MEMBERSHIP_APPLICATION',
            referenceId: app.id,
          },
        });
      }

      await this.recordAudit(
        tx,
        session,
        orgId,
        dojoId,
        'APPLICATION_CORRECTION_REQUESTED',
        'student_applications',
        app.id,
        { notes: dto.notes },
      );

      return {
        applicationId: app.id,
        status: 'NEEDS_CORRECTION',
        message: 'Correction requested from applicant.',
      };
    });
  }

  // --- STUDENTS ---

  async listStudents(session: AuthUserSession, dojoId: string, query: MasterStudentQueryDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const where: Prisma.MembershipWhereInput = { dojoId };
      if (query.status) {
        where.status = query.status;
      }
      if (query.beltRankId) {
        where.currentBeltRankId = query.beltRankId;
      }
      if (query.q) {
        where.OR = [
          { membershipNumber: { contains: query.q, mode: 'insensitive' } },
          { user: { fullName: { contains: query.q, mode: 'insensitive' } } },
          { user: { email: { contains: query.q, mode: 'insensitive' } } },
        ];
      }

      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.membership.count({ where }),
        tx.membership.findMany({
          where,
          include: {
            user: { select: { id: true, fullName: true, email: true, phone: true } },
            currentBeltRank: {
              include: { karateStyle: { select: { name: true } } },
            },
          },
          orderBy: { joinedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((m) => ({
          membershipId: m.id,
          userId: m.userId,
          membershipNumber: m.membershipNumber,
          status: m.status,
          fullName: m.user.fullName,
          email: m.user.email,
          phone: m.user.phone,
          karateStyleName: m.currentBeltRank?.karateStyle.name ?? null,
          currentBeltName: m.currentBeltRank?.name ?? null,
          currentBeltColorHex: m.currentBeltRank?.colorHex ?? null,
          joinedAt: m.joinedAt.toISOString(),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getStudentDetail(session: AuthUserSession, dojoId: string, membershipId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const m = await tx.membership.findFirst({
        where: { id: membershipId, dojoId },
        include: {
          user: { select: { id: true, fullName: true, email: true, phone: true } },
          application: { select: { dateOfBirth: true, guardianName: true, previousExperience: true } },
          currentBeltRank: { include: { karateStyle: { select: { id: true, name: true } } } },
          attendanceRecords: { select: { status: true } },
          gradingRecords: {
            include: { fromBeltRank: { select: { name: true } }, toBeltRank: { select: { name: true } } },
            orderBy: { gradingDate: 'desc' },
            take: 10,
          },
          studentAchievements: {
            include: { achievement: { select: { title: true, category: true } } },
            orderBy: { awardedAt: 'desc' },
          },
          certificates: { orderBy: { issuedDate: 'desc' } },
          feeAssessments: {
            include: { feeType: { select: { name: true } } },
            orderBy: { dueDate: 'desc' },
          },
        },
      });
      if (!m) {
        throw new NotFoundException('Student membership not found in this dojo');
      }

      const presentCount = m.attendanceRecords.filter(
        (a) => a.status === 'PRESENT' || a.status === 'LATE',
      ).length;
      const attendancePercentage =
        m.attendanceRecords.length > 0
          ? Number(((presentCount / m.attendanceRecords.length) * 100).toFixed(1))
          : 0;

      return {
        membershipId: m.id,
        userId: m.userId,
        membershipNumber: m.membershipNumber,
        status: m.status,
        fullName: m.user.fullName,
        email: m.user.email,
        phone: m.user.phone,
        dateOfBirth: m.application?.dateOfBirth ? m.application.dateOfBirth.toISOString().slice(0, 10) : null,
        guardianName: m.application?.guardianName ?? null,
        previousExperience: m.application?.previousExperience ?? null,
        karateStyleName: m.currentBeltRank?.karateStyle.name ?? null,
        currentBeltName: m.currentBeltRank?.name ?? null,
        joinedAt: m.joinedAt.toISOString(),
        attendanceSummary: {
          totalSessions: m.attendanceRecords.length,
          presentCount,
          attendancePercentage,
        },
        gradings: m.gradingRecords.map((g) => ({
          id: g.id,
          gradingDate: g.gradingDate.toISOString().slice(0, 10),
          fromBeltName: g.fromBeltRank?.name ?? null,
          toBeltName: g.toBeltRank.name,
          passed: g.passed,
          remarks: g.remarks,
        })),
        achievements: m.studentAchievements.map((sa) => ({
          id: sa.id,
          title: sa.achievement.title,
          category: sa.achievement.category,
          awardedAt: sa.awardedAt.toISOString(),
        })),
        certificates: m.certificates.map((c) => ({
          id: c.id,
          certificateNumber: c.certificateNumber,
          title: c.title,
          issuedDate: c.issuedDate.toISOString().slice(0, 10),
        })),
        fees: m.feeAssessments.map((f) => ({
          id: f.id,
          feeTypeName: f.feeType.name,
          billingPeriod: f.billingPeriod,
          amountDueInr: Number(f.amountDueInr).toFixed(2),
          amountReceivedInr: Number(f.amountReceivedInr).toFixed(2),
          outstandingBalanceInr: Number(f.outstandingBalanceInr).toFixed(2),
          status: f.status,
          dueDate: f.dueDate.toISOString().slice(0, 10),
        })),
      };
    });
  }

  async updateStudentMembership(
    session: AuthUserSession,
    dojoId: string,
    membershipId: string,
    dto: UpdateMasterStudentDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const m = await tx.membership.findFirst({ where: { id: membershipId, dojoId } });
      if (!m) {
        throw new NotFoundException('Student membership not found in this dojo');
      }

      if (dto.membershipStatus && dto.membershipStatus !== m.status) {
        await tx.membership.update({
          where: { id: m.id },
          data: {
            status: dto.membershipStatus,
            endedAt:
              dto.membershipStatus === 'INACTIVE' || dto.membershipStatus === 'TRANSFERRED'
                ? new Date()
                : null,
          },
        });
        await tx.membershipHistory.create({
          data: {
            organisationId: orgId,
            dojoId,
            membershipId: m.id,
            previousStatus: m.status,
            newStatus: dto.membershipStatus,
            reason: dto.reason ?? null,
            changedByUserId: session.userId,
          },
        });
      }

      if (dto.phone !== undefined || dto.email !== undefined) {
        await tx.profile.update({
          where: { id: m.userId },
          data: {
            ...(dto.phone !== undefined ? { phone: dto.phone } : {}),
            ...(dto.email !== undefined ? { email: dto.email } : {}),
          },
        });
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'STUDENT_MEMBERSHIP_UPDATED', 'memberships', m.id, {
        previousStatus: m.status,
        newStatus: dto.membershipStatus ?? m.status,
        phoneUpdated: dto.phone !== undefined,
        emailUpdated: dto.email !== undefined,
        reason: dto.reason ?? null,
      });

      return this.getStudentDetail(session, dojoId, membershipId);
    });
  }

  // --- SENIORS & PERMISSIONS ---

  async listSeniors(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const assignments = await tx.userRoleAssignment.findMany({
        where: {
          organisationId: orgId,
          dojoId,
          isActive: true,
          revokedAt: null,
          role: { code: 'SENIOR' },
        },
        include: {
          user: { select: { id: true, fullName: true, email: true, phone: true } },
        },
      });

      const grants = await tx.seniorPermissionGrant.findMany({
        where: { dojoId, isActive: true, revokedAt: null },
        include: { permission: { select: { code: true, name: true } } },
      });

      return assignments.map((a) => {
        const userGrants = grants
          .filter((g) => g.seniorUserId === a.userId)
          .map((g) => g.permission.code);
        return {
          assignmentId: a.id,
          userId: a.user.id,
          fullName: a.user.fullName,
          email: a.user.email,
          phone: a.user.phone,
          assignedAt: a.assignedAt.toISOString(),
          grantedPermissions: userGrants,
        };
      });
    });
  }

  async assignSenior(session: AuthUserSession, dojoId: string, dto: AssignSeniorDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      if (!dto.userId && !dto.email) {
        throw new BadRequestException('Provide either userId or email to assign a Senior');
      }

      const targetProfile = await tx.profile.findFirst({
        where: dto.userId ? { id: dto.userId } : { email: dto.email },
        select: { id: true, fullName: true, email: true },
      });
      if (!targetProfile) {
        throw new NotFoundException('User profile not found for Senior assignment');
      }

      const seniorRole = await tx.role.findUnique({ where: { code: 'SENIOR' } });
      if (!seniorRole) {
        throw new ServiceUnavailableException('SENIOR role catalog entry missing');
      }

      const existing = await tx.userRoleAssignment.findFirst({
        where: {
          userId: targetProfile.id,
          organisationId: orgId,
          dojoId,
          roleId: seniorRole.id,
          isActive: true,
          revokedAt: null,
        },
      });
      if (existing) {
        throw new ConflictException('User already holds an active SENIOR assignment in this dojo');
      }

      const assignment = await tx.userRoleAssignment.create({
        data: {
          userId: targetProfile.id,
          roleId: seniorRole.id,
          organisationId: orgId,
          dojoId,
          assignedByUserId: session.userId,
          isActive: true,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_ASSIGNED', 'user_role_assignments', assignment.id, {
        seniorUserId: targetProfile.id,
      });

      return {
        assignmentId: assignment.id,
        userId: targetProfile.id,
        fullName: targetProfile.fullName,
        email: targetProfile.email,
        grantedPermissions: [],
      };
    });
  }

  async revokeSenior(session: AuthUserSession, dojoId: string, seniorUserId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const seniorRole = await tx.role.findUnique({ where: { code: 'SENIOR' } });
      if (!seniorRole) {
        throw new ServiceUnavailableException('SENIOR role catalog missing');
      }

      const assignment = await tx.userRoleAssignment.findFirst({
        where: {
          userId: seniorUserId,
          organisationId: orgId,
          dojoId,
          roleId: seniorRole.id,
          isActive: true,
          revokedAt: null,
        },
      });
      if (!assignment) {
        throw new NotFoundException('Active Senior assignment not found in this dojo');
      }

      const now = new Date();
      await tx.seniorPermissionGrant.updateMany({
        where: { dojoId, seniorUserId, isActive: true },
        data: { isActive: false, revokedAt: now },
      });

      await tx.userRoleAssignment.update({
        where: { id: assignment.id },
        data: { isActive: false, revokedAt: now },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_REVOKED', 'user_role_assignments', assignment.id, {
        seniorUserId,
      });

      return { success: true };
    });
  }

  async getPermissionCatalog(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const perms = await tx.permission.findMany({ orderBy: { code: 'asc' } });
      return perms.map((p) => ({
        id: p.id,
        code: p.code,
        name: p.name,
        description: p.description,
        scopeLevel: p.scopeLevel,
      }));
    });
  }

  async updateSeniorPermissions(
    session: AuthUserSession,
    dojoId: string,
    seniorUserId: string,
    dto: UpdateSeniorPermissionsDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const seniorAssignment = await tx.userRoleAssignment.findFirst({
        where: {
          userId: seniorUserId,
          organisationId: orgId,
          dojoId,
          isActive: true,
          revokedAt: null,
          role: { code: 'SENIOR' },
        },
      });
      if (!seniorAssignment) {
        throw new NotFoundException('Active Senior assignment not found in this dojo');
      }

      const uniqueCodes = Array.from(new Set(dto.permissionCodes));
      const catalog = await tx.permission.findMany();
      const catalogByCode = new Map(catalog.map((p) => [p.code, p]));

      for (const code of uniqueCodes) {
        if (!catalogByCode.has(code)) {
          throw new BadRequestException(`Unsupported permission code: ${code}`);
        }
      }

      const now = new Date();
      await tx.seniorPermissionGrant.updateMany({
        where: { dojoId, seniorUserId, isActive: true },
        data: { isActive: false, revokedAt: now },
      });

      for (const code of uniqueCodes) {
        const perm = catalogByCode.get(code)!;
        await tx.seniorPermissionGrant.upsert({
          where: {
            dojoId_seniorUserId_permissionId: {
              dojoId,
              seniorUserId,
              permissionId: perm.id,
            },
          },
          create: {
            organisationId: orgId,
            dojoId,
            seniorUserId,
            permissionId: perm.id,
            grantedByMasterId: session.userId,
            isActive: true,
          },
          update: {
            grantedByMasterId: session.userId,
            isActive: true,
            revokedAt: null,
            grantedAt: now,
          },
        });
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_PERMISSIONS_UPDATED', 'senior_permission_grants', seniorUserId, {
        grantedCodes: uniqueCodes,
      });

      return {
        seniorUserId,
        grantedPermissions: uniqueCodes.sort(),
      };
    });
  }

  // --- ATTENDANCE & QR CHECK-IN ---

  async listAttendanceSessions(session: AuthUserSession, dojoId: string, query: MasterPaginationQueryDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.attendanceSession.count({ where: { dojoId } }),
        tx.attendanceSession.findMany({
          where: { dojoId },
          include: { records: { select: { status: true } } },
          orderBy: [{ sessionDate: 'desc' }, { createdAt: 'desc' }],
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((s) => ({
          id: s.id,
          sessionDate: s.sessionDate.toISOString().slice(0, 10),
          sessionTitle: s.sessionTitle,
          startTime: s.startTime,
          endTime: s.endTime,
          totalMarked: s.records.length,
          presentCount: s.records.filter((r) => r.status === 'PRESENT' || r.status === 'LATE').length,
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async createAttendanceSession(
    session: AuthUserSession,
    dojoId: string,
    dto: CreateAttendanceSessionDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const created = await tx.attendanceSession.create({
        data: {
          organisationId: orgId,
          dojoId,
          sessionTitle: dto.sessionTitle,
          sessionDate: new Date(`${dto.sessionDate.slice(0, 10)}T00:00:00.000Z`),
          startTime: dto.startTime ?? null,
          endTime: dto.endTime ?? null,
          createdByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'ATTENDANCE_SESSION_CREATED', 'attendance_sessions', created.id, {
        sessionTitle: created.sessionTitle,
        sessionDate: dto.sessionDate,
      });

      return {
        id: created.id,
        sessionDate: created.sessionDate.toISOString().slice(0, 10),
        sessionTitle: created.sessionTitle,
        startTime: created.startTime,
        endTime: created.endTime,
        totalMarked: 0,
        presentCount: 0,
      };
    });
  }

  async getAttendanceSessionDetail(session: AuthUserSession, dojoId: string, sessionId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const s = await tx.attendanceSession.findFirst({
        where: { id: sessionId, dojoId },
        include: {
          records: {
            include: {
              membership: {
                include: { user: { select: { fullName: true } } },
              },
            },
          },
        },
      });
      if (!s) {
        throw new NotFoundException('Attendance session not found in this dojo');
      }

      const activeMembers = await tx.membership.findMany({
        where: { dojoId, status: 'ACTIVE' },
        include: { user: { select: { fullName: true } } },
        orderBy: { membershipNumber: 'asc' },
      });

      const recordByMembership = new Map(s.records.map((r) => [r.membershipId, r]));

      return {
        id: s.id,
        sessionDate: s.sessionDate.toISOString().slice(0, 10),
        sessionTitle: s.sessionTitle,
        startTime: s.startTime,
        endTime: s.endTime,
        roster: activeMembers.map((m) => {
          const rec = recordByMembership.get(m.id);
          return {
            membershipId: m.id,
            membershipNumber: m.membershipNumber,
            studentName: m.user.fullName,
            status: rec?.status ?? null,
            notes: rec?.notes ?? null,
            recordedAt: rec?.recordedAt.toISOString() ?? null,
          };
        }),
      };
    });
  }

  async markAttendance(
    session: AuthUserSession,
    dojoId: string,
    sessionId: string,
    dto: BulkMarkAttendanceDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const attSession = await tx.attendanceSession.findFirst({
        where: { id: sessionId, dojoId },
      });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found in this dojo');
      }

      let updatedCount = 0;
      for (const entry of dto.entries) {
        const membership = await tx.membership.findFirst({
          where: { id: entry.membershipId, dojoId, status: 'ACTIVE' },
          select: { id: true },
        });
        if (!membership) {
          throw new NotFoundException(`Active membership ${entry.membershipId} not found in this dojo`);
        }

        const existing = await tx.attendanceRecord.findUnique({
          where: { sessionId_membershipId: { sessionId, membershipId: entry.membershipId } },
        });

        if (existing) {
          await tx.attendanceRecord.update({
            where: { id: existing.id },
            data: {
              status: entry.status,
              notes: entry.notes ?? null,
              updatedByUserId: session.userId,
            },
          });
        } else {
          await tx.attendanceRecord.create({
            data: {
              organisationId: orgId,
              dojoId,
              sessionId,
              membershipId: entry.membershipId,
              status: entry.status,
              notes: entry.notes ?? null,
              markedByUserId: session.userId,
            },
          });
        }
        updatedCount += 1;
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'ATTENDANCE_MARKED', 'attendance_sessions', sessionId, {
        entriesCount: updatedCount,
      });

      return this.getAttendanceSessionDetail(session, dojoId, sessionId);
    });
  }

  async qrCheckIn(
    session: AuthUserSession,
    dojoId: string,
    sessionId: string,
    dto: QrCheckInDto,
  ) {
    const secret =
      this.configService.get<string>('QR_SIGNING_SECRET') ||
      this.configService.get<string>('SUPABASE_JWT_SECRET');
    if (!secret) {
      throw new ServiceUnavailableException('QR signing key is not configured on this server');
    }

    const parts = dto.token.trim().split('.');
    if (parts.length !== 2) {
      throw new BadRequestException('Invalid QR code format');
    }
    const [encodedPayload, encodedSig] = parts;
    const expectedSig = createHmac('sha256', secret).update(encodedPayload).digest();
    const actualSig = Buffer.from(encodedSig, 'base64url');
    if (expectedSig.length !== actualSig.length || !timingSafeEqual(expectedSig, actualSig)) {
      throw new BadRequestException('QR signature verification failed');
    }

    let payload: QrTokenPayload;
    try {
      payload = JSON.parse(Buffer.from(encodedPayload, 'base64url').toString('utf8')) as QrTokenPayload;
    } catch {
      throw new BadRequestException('Malformed QR token payload');
    }

    if (payload.typ !== 'KOMS_QR_ID' || payload.exp <= Math.floor(Date.now() / 1000)) {
      throw new BadRequestException('QR code has expired. Ask the student to refresh their QR ID.');
    }
    if (payload.did !== dojoId) {
      throw new ForbiddenException('Student QR ID belongs to another dojo');
    }

    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const attSession = await tx.attendanceSession.findFirst({ where: { id: sessionId, dojoId } });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found');
      }

      const membership = await tx.membership.findFirst({
        where: { id: payload.mid, dojoId, organisationId: orgId, status: 'ACTIVE' },
        include: { user: { select: { fullName: true } } },
      });
      if (!membership) {
        throw new ForbiddenException('Student membership is not active in this dojo');
      }

      const existing = await tx.attendanceRecord.findUnique({
        where: { sessionId_membershipId: { sessionId, membershipId: membership.id } },
      });
      if (existing) {
        throw new ConflictException(
          `${membership.user.fullName} is already marked ${existing.status} for this session`,
        );
      }

      const record = await tx.attendanceRecord.create({
        data: {
          organisationId: orgId,
          dojoId,
          sessionId,
          membershipId: membership.id,
          status: 'PRESENT',
          notes: 'QR Check-in',
          markedByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'QR_ATTENDANCE_CHECKIN', 'attendance_records', record.id, {
        sessionId,
        membershipId: membership.id,
        membershipNumber: membership.membershipNumber,
      });

      return {
        recordId: record.id,
        membershipId: membership.id,
        membershipNumber: membership.membershipNumber,
        studentName: membership.user.fullName,
        status: record.status,
        recordedAt: record.recordedAt.toISOString(),
      };
    });
  }

  // --- BELT & GRADING ---

  async getGradingOverview(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const [beltRanks, records, memberships] = await Promise.all([
        tx.beltRank.findMany({
          where: { organisationId: orgId },
          include: { karateStyle: { select: { id: true, name: true, code: true } } },
          orderBy: [{ karateStyle: { name: 'asc' } }, { rankOrder: 'asc' }],
        }),
        tx.gradingRecord.findMany({
          where: { dojoId },
          include: {
            membership: { include: { user: { select: { fullName: true } } } },
            fromBeltRank: { select: { name: true } },
            toBeltRank: { include: { karateStyle: { select: { name: true } } } },
          },
          orderBy: { gradingDate: 'desc' },
          take: 50,
        }),
        tx.membership.findMany({
          where: { dojoId, status: 'ACTIVE' },
          include: { currentBeltRank: { select: { name: true } } },
        }),
      ]);

      const distribution = new Map<string, number>();
      for (const m of memberships) {
        const key = m.currentBeltRank?.name ?? 'Unranked';
        distribution.set(key, (distribution.get(key) ?? 0) + 1);
      }

      return {
        beltDistribution: Array.from(distribution.entries()).map(([beltName, count]) => ({
          beltName,
          studentCount: count,
        })),
        beltCatalog: beltRanks.map((b) => ({
          id: b.id,
          name: b.name,
          rankOrder: b.rankOrder,
          colorHex: b.colorHex,
          isDan: b.isDan,
          karateStyleId: b.karateStyle.id,
          karateStyleName: b.karateStyle.name,
        })),
        history: records.map((r) => ({
          id: r.id,
          membershipId: r.membershipId,
          studentName: r.membership.user.fullName,
          membershipNumber: r.membership.membershipNumber,
          fromBeltName: r.fromBeltRank?.name ?? null,
          toBeltName: r.toBeltRank.name,
          karateStyleName: r.toBeltRank.karateStyle.name,
          gradingDate: r.gradingDate.toISOString().slice(0, 10),
          passed: r.passed,
          remarks: r.remarks,
        })),
      };
    });
  }

  async recordGrading(session: AuthUserSession, dojoId: string, dto: RecordGradingDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const membership = await tx.membership.findFirst({
        where: { id: dto.membershipId, dojoId, status: 'ACTIVE' },
      });
      if (!membership) {
        throw new NotFoundException('Active student membership not found in this dojo');
      }

      const targetBelt = await tx.beltRank.findFirst({
        where: { id: dto.toBeltRankId, organisationId: orgId },
      });
      if (!targetBelt) {
        throw new NotFoundException('Target belt rank not found for this organisation');
      }

      const created = await tx.gradingRecord.create({
        data: {
          organisationId: orgId,
          dojoId,
          membershipId: membership.id,
          fromBeltRankId: membership.currentBeltRankId,
          toBeltRankId: targetBelt.id,
          assessedByUserId: session.userId,
          gradingDate: new Date(`${dto.gradingDate.slice(0, 10)}T00:00:00.000Z`),
          passed: dto.passed,
          remarks: dto.remarks ?? null,
        },
      });

      if (dto.passed) {
        await tx.membership.update({
          where: { id: membership.id },
          data: { currentBeltRankId: targetBelt.id },
        });
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'GRADING_RECORDED', 'grading_records', created.id, {
        membershipId: membership.id,
        toBeltRankId: targetBelt.id,
        passed: dto.passed,
      });

      return { id: created.id, passed: created.passed };
    });
  }

  // --- ACHIEVEMENTS & CERTIFICATES ---

  async listAchievements(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const rows = await tx.studentAchievement.findMany({
        where: { dojoId },
        include: {
          achievement: true,
          membership: { include: { user: { select: { fullName: true } } } },
        },
        orderBy: { awardedAt: 'desc' },
        take: 50,
      });
      return rows.map((r) => ({
        id: r.id,
        membershipId: r.membershipId,
        studentName: r.membership.user.fullName,
        membershipNumber: r.membership.membershipNumber,
        title: r.achievement.title,
        category: r.achievement.category,
        description: r.achievement.description,
        awardedAt: r.awardedAt.toISOString(),
        notes: r.notes,
      }));
    });
  }

  async awardAchievement(session: AuthUserSession, dojoId: string, dto: AwardAchievementDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const membership = await tx.membership.findFirst({
        where: { id: dto.membershipId, dojoId, status: 'ACTIVE' },
      });
      if (!membership) {
        throw new NotFoundException('Active student membership not found');
      }

      let achievement = await tx.achievement.findFirst({
        where: { organisationId: orgId, title: { equals: dto.title, mode: 'insensitive' } },
      });
      if (!achievement) {
        achievement = await tx.achievement.create({
          data: {
            organisationId: orgId,
            title: dto.title,
            category: dto.category ?? null,
            description: dto.description ?? null,
          },
        });
      }

      const awarded = await tx.studentAchievement.create({
        data: {
          organisationId: orgId,
          dojoId,
          membershipId: membership.id,
          achievementId: achievement.id,
          awardedByUserId: session.userId,
          notes: dto.notes ?? null,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'ACHIEVEMENT_AWARDED', 'student_achievements', awarded.id, {
        membershipId: membership.id,
        title: achievement.title,
      });

      return { id: awarded.id, title: achievement.title };
    });
  }

  async listCertificates(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const rows = await tx.certificate.findMany({
        where: { dojoId },
        include: {
          membership: { include: { user: { select: { fullName: true } } } },
        },
        orderBy: { issuedDate: 'desc' },
        take: 50,
      });
      return rows.map((c) => ({
        id: c.id,
        membershipId: c.membershipId,
        studentName: c.membership.user.fullName,
        membershipNumber: c.membership.membershipNumber,
        certificateNumber: c.certificateNumber,
        title: c.title,
        issuedFor: c.issuedFor,
        issuedDate: c.issuedDate.toISOString().slice(0, 10),
      }));
    });
  }

  async issueCertificate(session: AuthUserSession, dojoId: string, dto: IssueCertificateDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const membership = await tx.membership.findFirst({
        where: { id: dto.membershipId, dojoId, status: 'ACTIVE' },
        include: { dojo: { select: { code: true } } },
      });
      if (!membership) {
        throw new NotFoundException('Active student membership not found');
      }

      const certNumber = `CERT-${membership.dojo.code}-${Date.now().toString(36).toUpperCase()}`;
      const created = await tx.certificate.create({
        data: {
          organisationId: orgId,
          dojoId,
          membershipId: membership.id,
          certificateNumber: certNumber,
          title: dto.title,
          issuedFor: dto.issuedFor ?? null,
          issuedDate: new Date(`${dto.issuedDate.slice(0, 10)}T00:00:00.000Z`),
          issuedByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'CERTIFICATE_ISSUED', 'certificates', created.id, {
        membershipId: membership.id,
        certificateNumber: created.certificateNumber,
        title: created.title,
      });

      return {
        id: created.id,
        certificateNumber: created.certificateNumber,
        title: created.title,
      };
    });
  }

  // --- MANUAL INR FEE MANAGEMENT ---

  async listFeeTypes(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const rows = await tx.feeType.findMany({
        where: { dojoId, isActive: true },
        orderBy: { name: 'asc' },
      });
      return rows.map((ft) => ({
        id: ft.id,
        name: ft.name,
        code: ft.code,
        defaultAmountInr: Number(ft.defaultAmountInr).toFixed(2),
        billingCycle: ft.billingCycle,
      }));
    });
  }

  async createFeeType(session: AuthUserSession, dojoId: string, dto: CreateFeeTypeDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      try {
        const created = await tx.feeType.create({
          data: {
            organisationId: orgId,
            dojoId,
            name: dto.name,
            code: dto.code,
            defaultAmountInr: new Prisma.Decimal(dto.defaultAmountInr),
            billingCycle: dto.billingCycle,
          },
        });
        await this.recordAudit(tx, session, orgId, dojoId, 'FEE_TYPE_CREATED', 'fee_types', created.id, {
          code: created.code,
          defaultAmountInr: dto.defaultAmountInr,
        });
        return {
          id: created.id,
          name: created.name,
          code: created.code,
          defaultAmountInr: Number(created.defaultAmountInr).toFixed(2),
          billingCycle: created.billingCycle,
        };
      } catch (err) {
        if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
          throw new ConflictException(`Fee type code ${dto.code} already exists in this dojo`);
        }
        throw err;
      }
    });
  }

  async listFeeAssessments(session: AuthUserSession, dojoId: string, query: MasterPaginationQueryDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const all = await tx.feeAssessment.findMany({
        where: { dojoId },
        include: {
          feeType: { select: { name: true, code: true } },
          membership: { include: { user: { select: { fullName: true } } } },
        },
        orderBy: [{ dueDate: 'desc' }, { createdAt: 'desc' }],
      });

      const totalAssessedPaise = all.reduce((s, f) => s + Math.round(Number(f.amountDueInr) * 100), 0);
      const totalCollectedPaise = all.reduce((s, f) => s + Math.round(Number(f.amountReceivedInr) * 100), 0);
      const totalOutstandingPaise = all.reduce((s, f) => s + Math.round(Number(f.outstandingBalanceInr) * 100), 0);
      const pendingCount = all.filter((f) => f.status === 'PENDING' || f.status === 'PARTIAL').length;

      const skip = (query.page - 1) * query.limit;
      const paged = all.slice(skip, skip + query.limit).map((f) => ({
        id: f.id,
        membershipId: f.membershipId,
        studentName: f.membership.user.fullName,
        membershipNumber: f.membership.membershipNumber,
        feeTypeName: f.feeType.name,
        billingPeriod: f.billingPeriod,
        amountDueInr: Number(f.amountDueInr).toFixed(2),
        amountReceivedInr: Number(f.amountReceivedInr).toFixed(2),
        outstandingBalanceInr: Number(f.outstandingBalanceInr).toFixed(2),
        status: f.status,
        dueDate: f.dueDate.toISOString().slice(0, 10),
        notes: f.notes,
      }));

      return {
        summary: {
          currencyCode: 'INR',
          totalAssessedInr: this.formatPaise(totalAssessedPaise),
          totalCollectedInr: this.formatPaise(totalCollectedPaise),
          totalOutstandingInr: this.formatPaise(totalOutstandingPaise),
          pendingCount,
        },
        items: paged,
        page: query.page,
        limit: query.limit,
        total: all.length,
        hasMore: skip + paged.length < all.length,
      };
    });
  }

  async createFeeAssessment(session: AuthUserSession, dojoId: string, dto: CreateFeeAssessmentDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const membership = await tx.membership.findFirst({
        where: { id: dto.membershipId, dojoId, status: 'ACTIVE' },
      });
      if (!membership) {
        throw new NotFoundException('Active student membership not found in this dojo');
      }

      const feeType = await tx.feeType.findFirst({
        where: { id: dto.feeTypeId, dojoId, isActive: true },
      });
      if (!feeType) {
        throw new NotFoundException('Fee type not found in this dojo');
      }

      const duePaise = this.toPaise(dto.amountDueInr);
      if (duePaise <= 0) {
        throw new BadRequestException('Assessment amount due must be greater than zero');
      }

      try {
        const created = await tx.feeAssessment.create({
          data: {
            organisationId: orgId,
            dojoId,
            membershipId: membership.id,
            feeTypeId: feeType.id,
            billingPeriod: dto.billingPeriod,
            billingPeriodStart: new Date(`${dto.billingPeriodStart.slice(0, 10)}T00:00:00.000Z`),
            billingPeriodEnd: new Date(`${dto.billingPeriodEnd.slice(0, 10)}T00:00:00.000Z`),
            dueDate: new Date(`${dto.dueDate.slice(0, 10)}T00:00:00.000Z`),
            currencyCode: 'INR',
            amountDueInr: new Prisma.Decimal(this.formatPaise(duePaise)),
            amountReceivedInr: new Prisma.Decimal('0.00'),
            outstandingBalanceInr: new Prisma.Decimal(this.formatPaise(duePaise)),
            status: 'PENDING',
            recordedByUserId: session.userId,
            notes: dto.notes ?? null,
          },
        });

        await this.recordAudit(tx, session, orgId, dojoId, 'FEE_ASSESSMENT_CREATED', 'fee_assessments', created.id, {
          membershipId: membership.id,
          amountDueInr: this.formatPaise(duePaise),
          billingPeriod: dto.billingPeriod,
        });

        return { id: created.id, status: created.status };
      } catch (err) {
        if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
          throw new ConflictException('A fee assessment already exists for this student, fee type, and period');
        }
        throw err;
      }
    });
  }

  async recordManualFeePayment(
    session: AuthUserSession,
    dojoId: string,
    assessmentId: string,
    dto: RecordManualFeePaymentDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const existing = await tx.feeAssessment.findFirst({
        where: { id: assessmentId, dojoId },
      });
      if (!existing) {
        throw new NotFoundException('Fee assessment not found in this dojo');
      }
      if (existing.status === 'PAID' || existing.status === 'WAIVED') {
        throw new ConflictException(`Assessment is already ${existing.status}`);
      }

      const duePaise = Math.round(Number(existing.amountDueInr) * 100);
      const currentReceivedPaise = Math.round(Number(existing.amountReceivedInr) * 100);
      const paymentDeltaPaise = this.toPaise(dto.amountReceivedInr);

      if (paymentDeltaPaise === 0 && !dto.waiveRemaining) {
        throw new BadRequestException('Payment amount must be greater than zero');
      }

      const nextReceivedPaise = currentReceivedPaise + paymentDeltaPaise;
      if (nextReceivedPaise > duePaise) {
        throw new BadRequestException('Total received cannot exceed assessed INR amount due');
      }

      let nextStatus: 'PAID' | 'PARTIAL' | 'PENDING' | 'WAIVED';
      let nextBalancePaise: number;

      if (dto.waiveRemaining) {
        nextStatus = 'WAIVED';
        nextBalancePaise = 0;
      } else if (nextReceivedPaise === duePaise) {
        nextStatus = 'PAID';
        nextBalancePaise = 0;
      } else if (nextReceivedPaise > 0) {
        nextStatus = 'PARTIAL';
        nextBalancePaise = duePaise - nextReceivedPaise;
      } else {
        nextStatus = 'PENDING';
        nextBalancePaise = duePaise;
      }

      const updated = await tx.feeAssessment.update({
        where: { id: existing.id },
        data: {
          amountReceivedInr: new Prisma.Decimal(this.formatPaise(nextReceivedPaise)),
          outstandingBalanceInr: new Prisma.Decimal(this.formatPaise(nextBalancePaise)),
          status: nextStatus,
          recordedByUserId: session.userId,
          notes: dto.notes ?? existing.notes,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'FEE_PAYMENT_RECORDED', 'fee_assessments', existing.id, {
        deltaReceivedInr: this.formatPaise(paymentDeltaPaise),
        newStatus: nextStatus,
        outstandingBalanceInr: this.formatPaise(nextBalancePaise),
      });

      return {
        id: updated.id,
        status: updated.status,
        amountReceivedInr: Number(updated.amountReceivedInr).toFixed(2),
        outstandingBalanceInr: Number(updated.outstandingBalanceInr).toFixed(2),
      };
    });
  }

  async getFeeHistory(session: AuthUserSession, dojoId: string, assessmentId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const history = await tx.feeRecordHistory.findMany({
        where: { dojoId, feeAssessmentId: assessmentId },
        orderBy: { recordedAt: 'desc' },
      });
      return history.map((h) => ({
        id: h.id,
        previousStatus: h.previousStatus,
        newStatus: h.newStatus,
        newAmountReceivedInr: Number(h.newAmountReceivedInr).toFixed(2),
        deltaReceivedInr: Number(h.deltaReceivedInr).toFixed(2),
        reason: h.reason,
        recordedAt: h.recordedAt.toISOString(),
      }));
    });
  }

  // --- EVENTS ---

  async listEvents(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const rows = await tx.event.findMany({
        where: { dojoId },
        include: { registrations: { select: { id: true } } },
        orderBy: { startsAt: 'desc' },
        take: 50,
      });
      return rows.map((e) => ({
        id: e.id,
        title: e.title,
        description: e.description,
        eventType: e.eventType,
        location: e.location,
        startsAt: e.startsAt.toISOString(),
        endsAt: e.endsAt.toISOString(),
        isPublic: e.isPublic,
        maxParticipants: e.maxParticipants,
        registrationCount: e.registrations.length,
      }));
    });
  }

  async createEvent(session: AuthUserSession, dojoId: string, dto: CreateMasterEventDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const startsAt = new Date(dto.startsAt);
      const endsAt = new Date(dto.endsAt);
      if (endsAt < startsAt) {
        throw new BadRequestException('Event end time cannot precede start time');
      }

      const created = await tx.event.create({
        data: {
          organisationId: orgId,
          dojoId,
          title: dto.title,
          description: dto.description ?? null,
          eventType: dto.eventType,
          location: dto.location ?? null,
          startsAt,
          endsAt,
          isPublic: dto.isPublic ?? false,
          maxParticipants: dto.maxParticipants ?? null,
          createdByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'EVENT_CREATED', 'events', created.id, {
        title: created.title,
        isPublic: created.isPublic,
      });

      return { id: created.id, title: created.title, isPublic: created.isPublic };
    });
  }

  async updateEvent(
    session: AuthUserSession,
    dojoId: string,
    eventId: string,
    dto: UpdateMasterEventDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const existing = await tx.event.findFirst({ where: { id: eventId, dojoId } });
      if (!existing) {
        throw new NotFoundException('Event not found in this dojo');
      }

      const updated = await tx.event.update({
        where: { id: existing.id },
        data: {
          ...(dto.title !== undefined ? { title: dto.title } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.location !== undefined ? { location: dto.location } : {}),
          ...(dto.isPublic !== undefined ? { isPublic: dto.isPublic } : {}),
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'EVENT_UPDATED', 'events', updated.id, {
        isPublic: updated.isPublic,
      });

      return { id: updated.id, title: updated.title, isPublic: updated.isPublic };
    });
  }

  async listEventRegistrations(session: AuthUserSession, dojoId: string, eventId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const event = await tx.event.findFirst({
        where: { id: eventId, dojoId },
        select: { id: true },
      });
      if (!event) {
        throw new NotFoundException('Event not found in this dojo');
      }

      const rows = await tx.eventRegistration.findMany({
        where: { eventId, dojoId },
        include: {
          membership: {
            include: { user: { select: { fullName: true } } },
          },
        },
        orderBy: { registeredAt: 'asc' },
      });

      return rows.map((r) => ({
        registrationId: r.id,
        membershipId: r.membershipId,
        membershipNumber: r.membership.membershipNumber,
        studentName: r.membership.user.fullName,
        status: r.status,
        registeredAt: r.registeredAt.toISOString(),
      }));
    });
  }

  // --- TOURNAMENTS & 5-JUDGE SCORING ---

  async listTournaments(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const rows = await tx.tournament.findMany({
        where: { hostDojoId: dojoId },
        include: {
          categories: {
            include: {
              participants: { select: { id: true } },
            },
          },
        },
        orderBy: { tournamentDate: 'desc' },
        take: 50,
      });

      return rows.map((t) => ({
        id: t.id,
        title: t.title,
        description: t.description,
        venue: t.venue,
        tournamentDate: t.tournamentDate.toISOString().slice(0, 10),
        isPublic: t.isPublic,
        status: t.status,
        categoryCount: t.categories.length,
        participantCount: t.categories.reduce((sum, c) => sum + c.participants.length, 0),
      }));
    });
  }

  async createTournament(
    session: AuthUserSession,
    dojoId: string,
    dto: CreateMasterTournamentDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const created = await tx.tournament.create({
        data: {
          organisationId: orgId,
          hostDojoId: dojoId,
          title: dto.title,
          description: dto.description ?? null,
          venue: dto.venue ?? null,
          tournamentDate: new Date(`${dto.tournamentDate.slice(0, 10)}T00:00:00.000Z`),
          isPublic: dto.isPublic ?? false,
          status: 'SCHEDULED',
          createdByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'TOURNAMENT_CREATED', 'tournaments', created.id, {
        title: created.title,
      });

      return { id: created.id, title: created.title };
    });
  }

  async getTournamentDetail(session: AuthUserSession, dojoId: string, tournamentId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const t = await tx.tournament.findFirst({
        where: { id: tournamentId, hostDojoId: dojoId },
        include: {
          categories: {
            include: {
              participants: {
                include: {
                  membership: { include: { user: { select: { fullName: true } } } },
                  scores: true,
                  result: true,
                },
              },
              judgeAssignments: {
                include: { judge: { select: { fullName: true } } },
                orderBy: { judgeSlot: 'asc' },
              },
            },
            orderBy: { divisionName: 'asc' },
          },
        },
      });

      if (!t) {
        throw new NotFoundException('Tournament not found for this dojo');
      }

      return {
        id: t.id,
        title: t.title,
        description: t.description,
        venue: t.venue,
        tournamentDate: t.tournamentDate.toISOString().slice(0, 10),
        isPublic: t.isPublic,
        status: t.status,
        categories: t.categories.map((c) => ({
          id: c.id,
          categoryType: c.categoryType,
          kobudoEquipment: c.kobudoEquipment,
          divisionName: c.divisionName,
          ageGroup: c.ageGroup,
          beltGroup: c.beltGroup,
          judges: c.judgeAssignments.map((j) => ({
            assignmentId: j.id,
            judgeUserId: j.judgeUserId,
            judgeName: j.judge.fullName,
            judgeSlot: j.judgeSlot,
            isCurrentUser: j.judgeUserId === session.userId,
          })),
          participants: c.participants.map((p) => ({
            participantId: p.id,
            membershipId: p.membershipId,
            studentName: p.membership.user.fullName,
            membershipNumber: p.membership.membershipNumber,
            scoresCount: p.scores.length,
            scores: p.scores.map((s) => ({
              judgeAssignmentId: s.judgeAssignmentId,
              rawScore: Number(s.rawScore).toFixed(2),
            })),
            result: p.result
              ? {
                  judgeCount: p.result.judgeCount,
                  droppedLowestScore: Number(p.result.droppedLowestScore).toFixed(2),
                  droppedHighestScore: Number(p.result.droppedHighestScore).toFixed(2),
                  finalScore: Number(p.result.finalScore).toFixed(2),
                }
              : null,
          })),
        })),
      };
    });
  }

  async addTournamentCategory(
    session: AuthUserSession,
    dojoId: string,
    tournamentId: string,
    dto: CreateTournamentCategoryDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const tournament = await tx.tournament.findFirst({
        where: { id: tournamentId, hostDojoId: dojoId },
      });
      if (!tournament) {
        throw new NotFoundException('Tournament not found for this dojo');
      }
      if (dto.categoryType === 'KOBUDO' && !dto.kobudoEquipment) {
        throw new BadRequestException('Kobudo equipment is required for KOBUDO category');
      }
      if (dto.categoryType !== 'KOBUDO' && dto.kobudoEquipment) {
        throw new BadRequestException('Kobudo equipment applies only to KOBUDO category');
      }

      const created = await tx.tournamentCategory.create({
        data: {
          organisationId: orgId,
          tournamentId: tournament.id,
          categoryType: dto.categoryType,
          kobudoEquipment: dto.kobudoEquipment ?? null,
          divisionName: dto.divisionName,
          ageGroup: dto.ageGroup ?? null,
          beltGroup: dto.beltGroup ?? null,
        },
      });

      return { id: created.id, divisionName: created.divisionName };
    });
  }

  async registerTournamentParticipant(
    session: AuthUserSession,
    dojoId: string,
    tournamentId: string,
    dto: RegisterTournamentParticipantDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const category = await tx.tournamentCategory.findFirst({
        where: { id: dto.categoryId, tournamentId, tournament: { hostDojoId: dojoId } },
      });
      if (!category) {
        throw new NotFoundException('Tournament category not found in this dojo');
      }

      const membership = await tx.membership.findFirst({
        where: { id: dto.membershipId, dojoId, status: 'ACTIVE' },
      });
      if (!membership) {
        throw new NotFoundException('Active student membership not found in this dojo');
      }

      try {
        const created = await tx.tournamentParticipant.create({
          data: {
            organisationId: orgId,
            dojoId,
            tournamentId,
            categoryId: category.id,
            membershipId: membership.id,
          },
        });
        return { participantId: created.id };
      } catch (err) {
        if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
          throw new ConflictException('Student is already registered in this division');
        }
        throw err;
      }
    });
  }

  async assignJudgeSlot(
    session: AuthUserSession,
    dojoId: string,
    tournamentId: string,
    dto: AssignJudgeSlotDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const category = await tx.tournamentCategory.findFirst({
        where: { id: dto.categoryId, tournamentId, tournament: { hostDojoId: dojoId } },
      });
      if (!category) {
        throw new NotFoundException('Tournament category not found');
      }

      try {
        const created = await tx.judgeAssignment.create({
          data: {
            organisationId: orgId,
            tournamentId,
            categoryId: category.id,
            judgeUserId: dto.judgeUserId,
            judgeSlot: dto.judgeSlot,
            assignedByUserId: session.userId,
          },
        });
        await this.recordAudit(tx, session, orgId, dojoId, 'TOURNAMENT_JUDGE_ASSIGNED', 'judge_assignments', created.id, {
          categoryId: category.id,
          judgeUserId: dto.judgeUserId,
          judgeSlot: dto.judgeSlot,
        });
        return { assignmentId: created.id, judgeSlot: created.judgeSlot };
      } catch (err) {
        if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
          throw new ConflictException('Judge slot or judge assignment already exists in this division');
        }
        throw err;
      }
    });
  }

  async submitJudgeScore(
    session: AuthUserSession,
    dojoId: string,
    tournamentId: string,
    dto: SubmitJudgeScoreDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const assignment = await tx.judgeAssignment.findFirst({
        where: {
          tournamentId,
          categoryId: dto.categoryId,
          judgeUserId: session.userId,
        },
      });

      // Master is not automatically a judge unless explicitly assigned to a judge slot.
      if (!assignment) {
        throw new ForbiddenException(
          'You are not explicitly assigned as a judge for this division',
        );
      }

      const participant = await tx.tournamentParticipant.findFirst({
        where: { id: dto.participantId, categoryId: dto.categoryId, tournamentId },
      });
      if (!participant) {
        throw new NotFoundException('Tournament participant not found in this division');
      }

      const scoreDecimal = new Prisma.Decimal(dto.rawScore.toFixed(2));
      const existing = await tx.judgeScore.findUnique({
        where: {
          participantId_judgeAssignmentId: {
            participantId: participant.id,
            judgeAssignmentId: assignment.id,
          },
        },
      });

      const saved = existing
        ? await tx.judgeScore.update({
            where: { id: existing.id },
            data: { rawScore: scoreDecimal },
          })
        : await tx.judgeScore.create({
            data: {
              organisationId: orgId,
              categoryId: dto.categoryId,
              participantId: participant.id,
              judgeAssignmentId: assignment.id,
              rawScore: scoreDecimal,
            },
          });

      await this.recordAudit(tx, session, orgId, dojoId, 'TOURNAMENT_SCORE_SUBMITTED', 'judge_scores', saved.id, {
        categoryId: dto.categoryId,
        participantId: participant.id,
        judgeSlot: assignment.judgeSlot,
        rawScore: dto.rawScore.toFixed(2),
      });

      const result = await tx.tournamentResult.findUnique({
        where: { participantId: participant.id },
      });

      return {
        scoreId: saved.id,
        rawScore: Number(saved.rawScore).toFixed(2),
        calculatedResult: result
          ? {
              judgeCount: result.judgeCount,
              droppedLowestScore: Number(result.droppedLowestScore).toFixed(2),
              droppedHighestScore: Number(result.droppedHighestScore).toFixed(2),
              finalScore: Number(result.finalScore).toFixed(2),
            }
          : null,
      };
    });
  }

  // --- REPORTS, ANNOUNCEMENTS, SETTINGS & AUDIT LOGS ---

  async getDojoReports(session: AuthUserSession, dojoId: string, query: MasterReportQueryDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const fromDate = query.from ? new Date(`${query.from.slice(0, 10)}T00:00:00.000Z`) : undefined;
      const toDate = query.to ? new Date(`${query.to.slice(0, 10)}T23:59:59.999Z`) : undefined;

      const [memberships, attendance, gradings, fees, events, tournaments] = await Promise.all([
        tx.membership.findMany({
          where: { dojoId },
          include: { currentBeltRank: { include: { karateStyle: { select: { name: true } } } } },
        }),
        tx.attendanceRecord.findMany({
          where: {
            dojoId,
            ...(fromDate || toDate
              ? {
                  session: {
                    sessionDate: {
                      ...(fromDate ? { gte: fromDate } : {}),
                      ...(toDate ? { lte: toDate } : {}),
                    },
                  },
                }
              : {}),
          },
          select: { status: true },
        }),
        tx.gradingRecord.findMany({
          where: {
            dojoId,
            ...(fromDate || toDate
              ? {
                  gradingDate: {
                    ...(fromDate ? { gte: fromDate } : {}),
                    ...(toDate ? { lte: toDate } : {}),
                  },
                }
              : {}),
          },
          select: { passed: true },
        }),
        tx.feeAssessment.findMany({
          where: { dojoId },
          select: { amountDueInr: true, amountReceivedInr: true, outstandingBalanceInr: true, status: true },
        }),
        tx.event.count({ where: { dojoId } }),
        tx.tournament.count({ where: { hostDojoId: dojoId } }),
      ]);

      const activeCount = memberships.filter((m) => m.status === 'ACTIVE').length;
      const suspendedCount = memberships.filter((m) => m.status === 'SUSPENDED').length;
      const inactiveCount = memberships.filter((m) => m.status === 'INACTIVE').length;

      const presentCount = attendance.filter((a) => a.status === 'PRESENT' || a.status === 'LATE').length;
      const attendanceRate =
        attendance.length > 0 ? Number(((presentCount / attendance.length) * 100).toFixed(1)) : 0;

      const passedGradings = gradings.filter((g) => g.passed).length;

      const assessedPaise = fees.reduce((s, f) => s + Math.round(Number(f.amountDueInr) * 100), 0);
      const collectedPaise = fees.reduce((s, f) => s + Math.round(Number(f.amountReceivedInr) * 100), 0);
      const outstandingPaise = fees.reduce((s, f) => s + Math.round(Number(f.outstandingBalanceInr) * 100), 0);

      return {
        studentReport: {
          totalRegistered: memberships.length,
          active: activeCount,
          suspended: suspendedCount,
          inactive: inactiveCount,
        },
        attendanceReport: {
          totalRecords: attendance.length,
          presentOrLate: presentCount,
          attendancePercentage: attendanceRate,
        },
        gradingReport: {
          totalGradings: gradings.length,
          passed: passedGradings,
          failedOrPending: gradings.length - passedGradings,
        },
        feeReport: {
          currencyCode: 'INR',
          totalAssessedInr: this.formatPaise(assessedPaise),
          totalCollectedInr: this.formatPaise(collectedPaise),
          totalOutstandingInr: this.formatPaise(outstandingPaise),
        },
        eventTournamentReport: {
          totalDojoEvents: events,
          totalHostedTournaments: tournaments,
        },
      };
    });
  }

  async listAnnouncements(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const rows = await tx.announcement.findMany({
        where: { dojoId },
        include: { targets: { select: { targetRole: true } } },
        orderBy: { publishedAt: 'desc' },
        take: 50,
      });
      return rows.map((a) => ({
        id: a.id,
        title: a.title,
        body: a.body,
        isPublic: a.isPublic,
        targetRole: a.targets[0]?.targetRole ?? null,
        publishedAt: a.publishedAt.toISOString(),
        expiresAt: a.expiresAt ? a.expiresAt.toISOString() : null,
      }));
    });
  }

  async createAnnouncement(
    session: AuthUserSession,
    dojoId: string,
    dto: CreateMasterAnnouncementDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      const created = await tx.announcement.create({
        data: {
          organisationId: orgId,
          dojoId,
          title: dto.title,
          body: dto.body,
          isPublic: dto.isPublic ?? false,
          publishedByUserId: session.userId,
          expiresAt: dto.expiresAt ? new Date(dto.expiresAt) : null,
        },
      });

      if (dto.targetRole) {
        await tx.announcementTarget.create({
          data: {
            organisationId: orgId,
            announcementId: created.id,
            targetDojoId: dojoId,
            targetRole: dto.targetRole,
          },
        });
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'ANNOUNCEMENT_PUBLISHED', 'announcements', created.id, {
        title: created.title,
        isPublic: created.isPublic,
        targetRole: dto.targetRole ?? null,
      });

      return { id: created.id, title: created.title };
    });
  }

  async getDojoSettings(session: AuthUserSession, dojoId: string) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const dojo = await tx.dojo.findUnique({
        where: { id: dojoId },
        include: { settings: true },
      });
      if (!dojo) {
        throw new NotFoundException('Dojo not found');
      }
      return {
        dojoId: dojo.id,
        name: dojo.name,
        code: dojo.code,
        address: dojo.address,
        city: dojo.city,
        state: dojo.state,
        country: dojo.country,
        timezone: dojo.settings?.timezone ?? 'Asia/Kolkata',
        currencyCode: dojo.settings?.currencyCode ?? 'INR',
        attendanceGraceMinutes: dojo.settings?.attendanceGraceMinutes ?? 15,
        allowPublicRegistration: dojo.settings?.allowPublicRegistration ?? true,
      };
    });
  }

  async updateDojoSettings(
    session: AuthUserSession,
    dojoId: string,
    dto: UpdateDojoSettingsDto,
  ) {
    return this.withMasterDojoContext(session, dojoId, async (tx, orgId) => {
      await tx.dojo.update({
        where: { id: dojoId },
        data: {
          ...(dto.address !== undefined ? { address: dto.address } : {}),
          ...(dto.city !== undefined ? { city: dto.city } : {}),
          ...(dto.state !== undefined ? { state: dto.state } : {}),
        },
      });

      await tx.dojoSetting.upsert({
        where: { dojoId },
        create: {
          organisationId: orgId,
          dojoId,
          timezone: dto.timezone ?? 'Asia/Kolkata',
          currencyCode: 'INR',
          attendanceGraceMinutes: dto.attendanceGraceMinutes ?? 15,
          allowPublicRegistration: dto.allowPublicRegistration ?? true,
        },
        update: {
          ...(dto.timezone !== undefined ? { timezone: dto.timezone } : {}),
          ...(dto.attendanceGraceMinutes !== undefined
            ? { attendanceGraceMinutes: dto.attendanceGraceMinutes }
            : {}),
          ...(dto.allowPublicRegistration !== undefined
            ? { allowPublicRegistration: dto.allowPublicRegistration }
            : {}),
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'DOJO_SETTINGS_UPDATED', 'dojo_settings', dojoId, {
        ...dto,
      });

      return this.getDojoSettings(session, dojoId);
    });
  }

  async listAuditLogs(session: AuthUserSession, dojoId: string, query: MasterPaginationQueryDto) {
    return this.withMasterDojoContext(session, dojoId, async (tx) => {
      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.auditLog.count({ where: { dojoId } }),
        tx.auditLog.findMany({
          where: { dojoId },
          orderBy: { createdAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((l) => ({
          id: l.id,
          actorUserId: l.actorUserId,
          actorRole: l.actorRole,
          action: l.action,
          entityType: l.entityType,
          entityId: l.entityId,
          metadata: l.metadata,
          createdAt: l.createdAt.toISOString(),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }
}
