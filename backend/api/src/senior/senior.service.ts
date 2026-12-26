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
import {
  applyIdempotentBulkAttendance,
  buildDojoAttendanceDashboard,
  buildDojoAttendanceReport,
  buildFullStudentDetailPayload,
  createOrUpdateStudentBiodata,
  executeManualFeePaymentTransaction,
} from '../common/dojo-operations.helpers';
import { computeAttendanceStats, formatPaiseAsInr, paiseFromDecimalLike } from '../common/student-management.helpers';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import {
  AttendanceReportQueryDto,
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateFeeTypeDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  MasterApplicationQueryDto,
  MasterAttendanceQueryDto,
  MasterFeeQueryDto,
  MasterFeeReportQueryDto,
  MasterPaginationQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RejectApplicationDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
  UpdateMasterEventDto,
  UpdateMasterStudentDto,
} from './senior.dto';
import { SENIOR_PERMISSIONS } from './senior.permissions';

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
export class SeniorService {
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

  /**
   * Resolves the Senior's verified active dojo assignment and enforces explicit
   * SeniorPermissionGrant verification (zero automatic privileges).
   */
  private async withSeniorContext<T>(
    session: AuthUserSession,
    requiredPermission: string | null,
    requestedDojoId: string | undefined,
    fn: (tx: Prisma.TransactionClient, orgId: string, dojoId: string, grantedCodes: string[]) => Promise<T>,
  ): Promise<T> {
    this.ensureDatabaseConfigured();

    if (session.portalRole !== PortalRole.SENIOR) {
      throw new ForbiddenException('Senior Instructor portal assignment is required');
    }

    const seniorAssignments = session.assignments.filter(
      (a) => a.portalRole === PortalRole.SENIOR && Boolean(a.dojoId),
    );
    const chosen = requestedDojoId
      ? seniorAssignments.find((a) => a.dojoId === requestedDojoId)
      : seniorAssignments.find((a) => a.dojoId === session.dojoId) ?? seniorAssignments[0];

    const resolvedDojoId = chosen?.dojoId ?? (requestedDojoId && requestedDojoId === session.dojoId ? session.dojoId : (!requestedDojoId ? session.dojoId : null));
    const resolvedOrgId = chosen?.organisationId ?? (resolvedDojoId ? session.organisationId : null);

    if (!resolvedDojoId || !resolvedOrgId) {
      throw new ForbiddenException('You do not have an active Senior assignment for the requested dojo');
    }

    return this.prismaService.withIdentityContext(
      {
        userId: session.userId,
        portalRole: PortalRole.SENIOR,
        organisationId: resolvedOrgId,
        dojoId: resolvedDojoId,
      },
      async (tx) => {
        const activeRole = await tx.userRoleAssignment.findFirst({
          where: {
            userId: session.userId,
            organisationId: resolvedOrgId,
            dojoId: resolvedDojoId,
            isActive: true,
            revokedAt: null,
            role: { code: 'SENIOR' },
          },
          select: { id: true },
        });
        if (!activeRole) {
          throw new ForbiddenException('Active Senior role assignment for this dojo could not be verified');
        }

        const now = new Date();
        const grants = await tx.seniorPermissionGrant.findMany({
          where: {
            seniorUserId: session.userId,
            organisationId: resolvedOrgId,
            dojoId: resolvedDojoId,
            isActive: true,
            revokedAt: null,
            OR: [{ expiresAt: null }, { expiresAt: { gt: now } }],
          },
          include: { permission: { select: { code: true } } },
        });

        const grantedCodes = grants.map((g) => g.permission.code).sort();
        if (requiredPermission && !grantedCodes.includes(requiredPermission)) {
          throw new ForbiddenException(`Missing required Senior permission: ${requiredPermission}`);
        }

        return fn(tx, resolvedOrgId, resolvedDojoId, grantedCodes);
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
        actorRole: 'SENIOR',
        action,
        entityType,
        entityId,
        metadata: metadata as Prisma.InputJsonValue,
      },
    });
  }

  async getDashboard(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, null, requestedDojoId, async (tx, orgId, dojoId, grantedCodes) => {
      const dojo = await tx.dojo.findUnique({
        where: { id: dojoId },
        include: { organisation: { select: { name: true } } },
      });
      if (!dojo) {
        throw new NotFoundException('Assigned dojo not found');
      }

      const [pendingApps, activeStudents, todaySessions, pendingFees] = await Promise.all([
        grantedCodes.includes('APPLICATION_VIEW') || grantedCodes.includes('STUDENT_APPROVE')
          ? tx.studentApplication.count({ where: { dojoId, status: { in: ['PENDING', 'NEEDS_CORRECTION'] } } })
          : Promise.resolve(0),
        grantedCodes.includes('STUDENT_VIEW')
          ? tx.membership.count({ where: { dojoId, status: 'ACTIVE' } })
          : Promise.resolve(0),
        grantedCodes.includes('ATTENDANCE_VIEW') || grantedCodes.includes('ATTENDANCE_MARK')
          ? tx.attendanceSession.count({
              where: {
                dojoId,
                sessionDate: new Date(new Date().toISOString().slice(0, 10)),
              },
            })
          : Promise.resolve(0),
        grantedCodes.includes('FEE_VIEW') || grantedCodes.includes('FEE_RECORD')
          ? tx.feeAssessment.count({ where: { dojoId, status: { in: ['PENDING', 'PARTIAL'] } } })
          : Promise.resolve(0),
      ]);

      return {
        senior: {
          userId: session.userId,
          fullName: session.fullName,
          email: session.email,
        },
        dojo: {
          id: dojo.id,
          organisationId: orgId,
          organisationName: dojo.organisation.name,
          name: dojo.name,
          code: dojo.code,
          city: dojo.city,
          state: dojo.state,
          country: dojo.country,
        },
        grantedPermissions: grantedCodes,
        statistics: {
          pendingApplications: pendingApps,
          activeStudents,
          todayAttendanceSessions: todaySessions,
          pendingFeeAssessments: pendingFees,
        },
      };
    });
  }

  // --- APPLICATIONS (APPLICATION_VIEW / STUDENT_APPROVE) ---

  async listApplications(
    session: AuthUserSession,
    query: MasterApplicationQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'APPLICATION_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const where: Prisma.StudentApplicationWhereInput = { dojoId };
      if (query.status) where.status = query.status;

      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.studentApplication.count({ where }),
        tx.studentApplication.findMany({
          where,
          include: { membership: { select: { id: true, membershipNumber: true, status: true } } },
          orderBy: { submittedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((a) => ({
          id: a.id,
          referenceCode: `KOMS-APP-${a.id.slice(0, 8).toUpperCase()}`,
          dojoId: a.dojoId,
          applicantUserId: a.applicantUserId,
          applicantName: a.applicantName,
          applicantEmail: a.applicantEmail,
          applicantPhone: a.applicantPhone,
          dateOfBirth: a.dateOfBirth ? a.dateOfBirth.toISOString().slice(0, 10) : null,
          guardianName: a.guardianName,
          previousExperience: a.previousExperience,
          status: a.status,
          reviewNotes: a.reviewNotes,
          reviewedAt: a.reviewedAt ? a.reviewedAt.toISOString() : null,
          submittedAt: a.submittedAt.toISOString(),
          membership: a.membership,
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async approveApplication(
    session: AuthUserSession,
    applicationId: string,
    dto: ReviewApplicationDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, SENIOR_PERMISSIONS.STUDENT_APPROVE, requestedDojoId, async (tx, orgId, dojoId) => {
      const app = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
        include: { dojo: { select: { code: true } }, membership: true },
      });
      if (!app) {
        throw new NotFoundException('Application not found in your assigned dojo');
      }
      if (app.status === 'APPROVED' || app.membership) {
        throw new ConflictException('Application has already been approved');
      }
      if (app.status === 'REJECTED') {
        throw new ConflictException('Rejected applications cannot be approved');
      }

      await tx.studentApplication.update({
        where: { id: app.id },
        data: {
          status: 'APPROVED',
          reviewNotes: dto.reviewNotes ?? null,
          reviewedByMasterId: session.userId,
          reviewedAt: new Date(),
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

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_APPLICATION_APPROVED', 'student_applications', app.id, {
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
          : 'Application approved.',
      };
    });
  }

  async requestCorrection(
    session: AuthUserSession,
    applicationId: string,
    dto: RequestCorrectionDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'STUDENT_APPROVE', requestedDojoId, async (tx, orgId, dojoId) => {
      const app = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
      });
      if (!app) {
        throw new NotFoundException('Application not found in your assigned dojo');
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
        'SENIOR_APPLICATION_CORRECTION_REQUESTED',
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

  async rejectApplication(
    session: AuthUserSession,
    applicationId: string,
    dto: RejectApplicationDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, SENIOR_PERMISSIONS.STUDENT_APPROVE, requestedDojoId, async (tx, orgId, dojoId) => {
      const app = await tx.studentApplication.findFirst({
        where: { id: applicationId, dojoId },
      });
      if (!app) {
        throw new NotFoundException('Application not found in your assigned dojo');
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

      if (app.applicantUserId) {
        await tx.notification.create({
          data: {
            organisationId: orgId,
            dojoId,
            recipientUserId: app.applicantUserId,
            title: 'Registration Application Update',
            body: dto.reason,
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
        'SENIOR_APPLICATION_REJECTED',
        'student_applications',
        app.id,
        { reason: dto.reason },
      );

      return {
        applicationId: app.id,
        status: 'REJECTED',
        message: 'Application rejected.',
      };
    });
  }

  // --- TRAINING BATCHES (Requires STUDENT_VIEW or ATTENDANCE_VIEW or ATTENDANCE_MARK) ---

  async listTrainingBatches(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, null, requestedDojoId, async (tx, _orgId, dojoId, grantedCodes) => {
      if (
        !grantedCodes.includes(SENIOR_PERMISSIONS.STUDENT_VIEW) &&
        !grantedCodes.includes(SENIOR_PERMISSIONS.ATTENDANCE_VIEW) &&
        !grantedCodes.includes(SENIOR_PERMISSIONS.ATTENDANCE_MARK)
      ) {
        throw new ForbiddenException('Missing permission to view dojo training batches');
      }
      const batches = await tx.trainingBatch.findMany({
        where: { dojoId, isActive: true },
        orderBy: { name: 'asc' },
      });
      return batches.map((b) => ({
        id: b.id,
        name: b.name,
        code: b.code,
        scheduleSummary: b.scheduleSummary,
        startTime: b.startTime,
        endTime: b.endTime,
        instructorName: b.instructorName,
        maxCapacity: b.maxCapacity,
        isActive: b.isActive,
      }));
    });
  }

  // --- STUDENTS (STUDENT_VIEW / STUDENT_EDIT) ---

  async listStudents(
    session: AuthUserSession,
    query: MasterStudentQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'STUDENT_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const where: Prisma.MembershipWhereInput = { dojoId };
      if (query.status) where.status = query.status;
      if (query.beltRankId) where.currentBeltRankId = query.beltRankId;
      if (query.batchId) where.studentProfile = { trainingBatchId: query.batchId };
      if (query.q) {
        where.OR = [
          { membershipNumber: { contains: query.q, mode: 'insensitive' } },
          { user: { fullName: { contains: query.q, mode: 'insensitive' } } },
          { user: { email: { contains: query.q, mode: 'insensitive' } } },
          { user: { phone: { contains: query.q, mode: 'insensitive' } } },
        ];
      }

      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.membership.count({ where }),
        tx.membership.findMany({
          where,
          include: {
            user: { select: { id: true, fullName: true, email: true, phone: true, avatarUrl: true } },
            currentBeltRank: { include: { karateStyle: { select: { name: true } } } },
            studentProfile: {
              select: {
                photoUrl: true,
                trainingBatchId: true,
                trainingBatch: { select: { name: true } },
              },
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
          photoUrl: m.studentProfile?.photoUrl ?? m.user.avatarUrl ?? null,
          trainingBatchId: m.studentProfile?.trainingBatchId ?? null,
          trainingBatchName: m.studentProfile?.trainingBatch?.name ?? null,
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

  async getStudentDetail(session: AuthUserSession, membershipId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'STUDENT_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const m = await tx.membership.findFirst({
        where: { id: membershipId, dojoId },
        include: {
          user: { select: { id: true, fullName: true, email: true, phone: true, avatarUrl: true } },
          dojo: { select: { id: true, name: true, code: true, branchIdentifier: true } },
          application: {
            select: {
              dateOfBirth: true,
              guardianName: true,
              previousExperience: true,
              gender: true,
              bloodGroup: true,
              fatherName: true,
              motherName: true,
              whatsappNumber: true,
              alternateNumber: true,
              address: true,
              profilePhotoUrl: true,
            },
          },
          studentProfile: {
            include: {
              assignedMaster: { select: { fullName: true } },
              assignedSenior: { select: { fullName: true } },
              karateStyle: { select: { id: true, name: true } },
              trainingBatch: { select: { id: true, name: true, code: true, scheduleSummary: true } },
            },
          },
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
        throw new NotFoundException('Student membership not found in your assigned dojo');
      }

      if (!m.dojo && !m.studentProfile && !m.application && !m.gradingRecords) {
        const stats = computeAttendanceStats(m.attendanceRecords);
        return {
          membershipId: m.id,
          userId: m.userId,
          membershipNumber: m.membershipNumber,
          status: m.status,
          fullName: m.user.fullName,
          email: m.user.email,
          phone: m.user.phone,
          karateStyleName: m.currentBeltRank?.karateStyle.name ?? null,
          currentBeltName: m.currentBeltRank?.name ?? null,
          joinedAt: m.joinedAt.toISOString(),
          attendanceSummary: {
            totalSessions: stats.totalSessions,
            presentCount: stats.presentCount + stats.lateCount,
            attendancePercentage: stats.attendancePercentage,
          },
        };
      }

      return buildFullStudentDetailPayload({
        ...m,
        gradingRecords: m.gradingRecords ?? [],
        studentAchievements: m.studentAchievements ?? [],
        certificates: m.certificates ?? [],
        feeAssessments: m.feeAssessments ?? [],
      });
    });
  }

  async updateStudentProfile(
    session: AuthUserSession,
    membershipId: string,
    dto: UpdateMasterStudentDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(
      session,
      SENIOR_PERMISSIONS.STUDENT_EDIT,
      requestedDojoId,
      async (tx, orgId, dojoId) => {
        const m = await tx.membership.findFirst({ where: { id: membershipId, dojoId } });
        if (!m) throw new NotFoundException('Student membership not found in your assigned dojo');

        if (dto.phone !== undefined || dto.email !== undefined || dto.fullName !== undefined) {
          await tx.profile.update({
            where: { id: m.userId },
            data: {
              ...(dto.fullName !== undefined ? { fullName: dto.fullName } : {}),
              ...(dto.phone !== undefined ? { phone: dto.phone } : {}),
              ...(dto.email !== undefined ? { email: dto.email } : {}),
            },
          });
        }

        await createOrUpdateStudentBiodata(tx, {
          organisationId: orgId,
          dojoId,
          membershipId: m.id,
          userId: m.userId,
          actorUserId: session.userId,
          data: dto,
        });

        await this.recordAudit(
          tx,
          session,
          orgId,
          dojoId,
          'SENIOR_STUDENT_PROFILE_UPDATED',
          'memberships',
          m.id,
          { updatedFields: Object.keys(dto) },
        );

        return this.getStudentDetail(session, membershipId, dojoId);
      },
    );
  }

  // --- ATTENDANCE (ATTENDANCE_VIEW / ATTENDANCE_MARK / ATTENDANCE_EDIT / REPORT_VIEW) ---

  async getAttendanceDashboard(
    session: AuthUserSession,
    requestedDojoId?: string,
    date?: string,
    batchId?: string,
  ) {
    return this.withSeniorContext(session, 'ATTENDANCE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) =>
      buildDojoAttendanceDashboard(tx, dojoId, date, batchId),
    );
  }

  async getAttendanceReport(
    session: AuthUserSession,
    query: AttendanceReportQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(
      session,
      SENIOR_PERMISSIONS.REPORT_VIEW,
      requestedDojoId,
      async (tx, _orgId, dojoId) => buildDojoAttendanceReport(tx, dojoId, query),
    );
  }

  async listAttendanceSessions(
    session: AuthUserSession,
    query: MasterAttendanceQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'ATTENDANCE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const where: Prisma.AttendanceSessionWhereInput = { dojoId };
      if (query.batchId) where.trainingBatchId = query.batchId;
      if (query.date) {
        where.sessionDate = new Date(`${query.date.slice(0, 10)}T00:00:00.000Z`);
      } else if (query.from || query.to) {
        where.sessionDate = {
          ...(query.from ? { gte: new Date(`${query.from.slice(0, 10)}T00:00:00.000Z`) } : {}),
          ...(query.to ? { lte: new Date(`${query.to.slice(0, 10)}T00:00:00.000Z`) } : {}),
        };
      }

      const skip = (query.page - 1) * query.limit;
      const [total, sessions] = await Promise.all([
        tx.attendanceSession.count({ where }),
        tx.attendanceSession.findMany({
          where,
          include: {
            trainingBatch: { select: { id: true, name: true } },
            records: { select: { status: true } },
          },
          orderBy: [{ sessionDate: 'desc' }, { createdAt: 'desc' }],
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: sessions.map((s) => ({
          id: s.id,
          sessionDate: s.sessionDate.toISOString().slice(0, 10),
          sessionTitle: s.sessionTitle,
          startTime: s.startTime,
          endTime: s.endTime,
          trainingBatchId: s.trainingBatch?.id ?? null,
          trainingBatchName: s.trainingBatch?.name ?? null,
          totalMarked: s.records.length,
          presentCount: s.records.filter((r) => r.status === 'PRESENT' || r.status === 'LATE').length,
          absentCount: s.records.filter((r) => r.status === 'ABSENT').length,
          leaveCount: s.records.filter((r) => r.status === 'EXCUSED').length,
          lateCount: s.records.filter((r) => r.status === 'LATE').length,
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + sessions.length < total,
      };
    });
  }

  async createAttendanceSession(
    session: AuthUserSession,
    dto: CreateAttendanceSessionDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'ATTENDANCE_MARK', requestedDojoId, async (tx, orgId, dojoId) => {
      const sessionDate = new Date(`${dto.sessionDate.slice(0, 10)}T00:00:00.000Z`);
      if (dto.trainingBatchId) {
        const duplicateSession = await tx.attendanceSession.findFirst({
          where: { dojoId, sessionDate, trainingBatchId: dto.trainingBatchId },
          select: { id: true },
        });
        if (duplicateSession) {
          throw new ConflictException('An attendance session already exists for this batch on this date');
        }
      }

      const created = await tx.attendanceSession.create({
        data: {
          organisationId: orgId,
          dojoId,
          trainingBatchId: dto.trainingBatchId ?? null,
          sessionDate,
          sessionTitle: dto.sessionTitle,
          startTime: dto.startTime ?? null,
          endTime: dto.endTime ?? null,
          createdByUserId: session.userId,
        },
        include: { trainingBatch: { select: { id: true, name: true } } },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_ATTENDANCE_SESSION_CREATED', 'attendance_sessions', created.id, {
        sessionTitle: created.sessionTitle,
        trainingBatchId: dto.trainingBatchId ?? null,
      });

      return {
        id: created.id,
        sessionDate: created.sessionDate.toISOString().slice(0, 10),
        sessionTitle: created.sessionTitle,
        startTime: created.startTime,
        endTime: created.endTime,
        trainingBatchId: created.trainingBatch?.id ?? null,
        trainingBatchName: created.trainingBatch?.name ?? null,
        totalMarked: 0,
        presentCount: 0,
      };
    });
  }

  async getAttendanceSessionDetail(session: AuthUserSession, sessionId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'ATTENDANCE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const attSession = await tx.attendanceSession.findFirst({
        where: { id: sessionId, dojoId },
        include: {
          trainingBatch: { select: { id: true, name: true } },
          records: true,
        },
      });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found in your assigned dojo');
      }

      const activeMembers = await tx.membership.findMany({
        where: { dojoId, status: 'ACTIVE' },
        include: {
          user: { select: { fullName: true } },
          studentProfile: {
            select: { trainingBatchId: true, trainingBatch: { select: { name: true } } },
          },
        },
        orderBy: { membershipNumber: 'asc' },
      });

      const byMember = new Map(attSession.records.map((r) => [r.membershipId, r]));

      return {
        id: attSession.id,
        sessionDate: attSession.sessionDate.toISOString().slice(0, 10),
        sessionTitle: attSession.sessionTitle,
        startTime: attSession.startTime,
        endTime: attSession.endTime,
        trainingBatchId: attSession.trainingBatch?.id ?? null,
        trainingBatchName: attSession.trainingBatch?.name ?? null,
        roster: activeMembers.map((m) => {
          const rec = byMember.get(m.id);
          return {
            membershipId: m.id,
            membershipNumber: m.membershipNumber,
            studentName: m.user.fullName,
            trainingBatchId: m.studentProfile?.trainingBatchId ?? null,
            trainingBatchName: m.studentProfile?.trainingBatch?.name ?? null,
            status: rec?.status ?? null,
            notes: rec?.notes ?? null,
            recordedAt: rec ? rec.recordedAt.toISOString() : null,
            updatedAt: rec?.updatedAt?.toISOString() ?? null,
          };
        }),
      };
    });
  }

  async markAttendance(
    session: AuthUserSession,
    sessionId: string,
    dto: BulkMarkAttendanceDto,
    requestedDojoId?: string,
  ) {
    await this.withSeniorContext(session, 'ATTENDANCE_MARK', requestedDojoId, async (tx, orgId, dojoId, grantedCodes) => {
      const attSession = await tx.attendanceSession.findFirst({ where: { id: sessionId, dojoId } });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found in your assigned dojo');
      }

      const result = await applyIdempotentBulkAttendance(tx, {
        organisationId: orgId,
        dojoId,
        sessionId,
        actorUserId: session.userId,
        entries: dto.entries,
        allowEditExisting: grantedCodes.includes(SENIOR_PERMISSIONS.ATTENDANCE_EDIT),
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_ATTENDANCE_MARKED', 'attendance_sessions', sessionId, {
        entriesCount: result.processedCount,
        deduplicatedCount: result.deduplicatedCount,
        skippedStaleCount: result.skippedStaleCount,
      });
    });

    return this.getAttendanceSessionDetail(session, sessionId, requestedDojoId);
  }

  async qrCheckIn(session: AuthUserSession, sessionId: string, dto: QrCheckInDto, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'ATTENDANCE_MARK', requestedDojoId, async (tx, orgId, dojoId) => {
      const attSession = await tx.attendanceSession.findFirst({ where: { id: sessionId, dojoId } });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found in your assigned dojo');
      }

      const qrPayload = this.verifyQrPayload(dto.token);
      if (qrPayload.did !== dojoId) {
        throw new ForbiddenException('Student QR ID belongs to another dojo');
      }

      const membership = await tx.membership.findFirst({
        where: { id: qrPayload.mid, dojoId, status: 'ACTIVE' },
        include: { user: { select: { fullName: true } } },
      });
      if (!membership) {
        throw new ForbiddenException('Student membership is not active in this dojo');
      }

      const existing = await tx.attendanceRecord.findUnique({
        where: { sessionId_membershipId: { sessionId, membershipId: membership.id } },
      });
      if (existing) {
        throw new ConflictException(`Attendance already marked (${existing.status}) for ${membership.user.fullName}`);
      }

      const record = await tx.attendanceRecord.create({
        data: {
          organisationId: orgId,
          dojoId,
          sessionId,
          membershipId: membership.id,
          status: 'PRESENT',
          notes: 'QR Check-in (Senior)',
          markedByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_QR_CHECKIN_RECORDED', 'attendance_records', record.id, {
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

  private verifyQrPayload(token: string): QrTokenPayload {
    const parts = token.trim().split('.');
    if (parts.length !== 2) {
      throw new BadRequestException('Invalid KOMS QR token format');
    }
    const [encodedBody, signature] = parts;
    const secret =
      this.configService.get<string>('QR_SIGNING_SECRET') ??
      this.configService.get<string>('SUPABASE_JWT_SECRET') ??
      'koms-dev-qr-secret';
    const expectedSig = createHmac('sha256', secret).update(encodedBody).digest('base64url');
    const a = Buffer.from(signature);
    const b = Buffer.from(expectedSig);
    if (a.length !== b.length || !timingSafeEqual(a, b)) {
      throw new ForbiddenException('QR signature verification failed');
    }

    const parsed = JSON.parse(Buffer.from(encodedBody, 'base64url').toString('utf8')) as QrTokenPayload;
    if (parsed.typ !== 'KOMS_QR_V1' || !parsed.mid || !parsed.did) {
      throw new BadRequestException('Unsupported QR payload');
    }
    if (typeof parsed.exp === 'number' && parsed.exp < Math.floor(Date.now() / 1000)) {
      throw new ForbiddenException('Student QR ID token has expired');
    }
    return parsed;
  }

  // --- MANUAL INR FEES (FEE_VIEW / FEE_RECORD / FEE_CONFIG) ---

  async listFeeTypes(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, null, requestedDojoId, async (tx, _orgId, dojoId, grantedCodes) => {
      if (
        !grantedCodes.includes(SENIOR_PERMISSIONS.FEE_VIEW) &&
        !grantedCodes.includes(SENIOR_PERMISSIONS.FEE_RECORD) &&
        !grantedCodes.includes(SENIOR_PERMISSIONS.FEE_CONFIG)
      ) {
        throw new ForbiddenException('Missing required Senior fee permission');
      }
      const rows = await tx.feeType.findMany({ where: { dojoId, isActive: true }, orderBy: { name: 'asc' } });
      return rows.map((ft) => ({
        id: ft.id,
        name: ft.name,
        code: ft.code,
        feeCategory: ft.feeCategory,
        description: ft.description,
        defaultAmountInr: Number(ft.defaultAmountInr).toFixed(2),
        billingCycle: ft.billingCycle,
        isActive: ft.isActive,
      }));
    });
  }

  async createFeeType(session: AuthUserSession, dto: CreateFeeTypeDto, requestedDojoId?: string) {
    return this.withSeniorContext(session, SENIOR_PERMISSIONS.FEE_CONFIG, requestedDojoId, async (tx, orgId, dojoId) => {
      try {
        const created = await tx.feeType.create({
          data: {
            organisationId: orgId,
            dojoId,
            name: dto.name,
            code: dto.code,
            feeCategory: dto.feeCategory ?? 'OTHER',
            description: dto.description ?? null,
            defaultAmountInr: new Prisma.Decimal(dto.defaultAmountInr),
            billingCycle: dto.billingCycle,
          },
        });
        await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_FEE_TYPE_CREATED', 'fee_types', created.id, {
          code: created.code,
        });
        return {
          id: created.id,
          name: created.name,
          code: created.code,
          feeCategory: created.feeCategory,
          description: created.description,
          defaultAmountInr: Number(created.defaultAmountInr).toFixed(2),
          billingCycle: created.billingCycle,
          isActive: created.isActive,
        };
      } catch (err) {
        if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
          throw new ConflictException(`Fee type code ${dto.code} already exists in this dojo`);
        }
        throw err;
      }
    });
  }

  async listFeeAssessments(
    session: AuthUserSession,
    query: MasterFeeQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'FEE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const where: Prisma.FeeAssessmentWhereInput = {
        dojoId,
        ...(query.status ? { status: query.status } : {}),
        ...(query.billingPeriod ? { billingPeriod: query.billingPeriod } : {}),
        ...(query.membershipId ? { membershipId: query.membershipId } : {}),
      };
      const skip = (query.page - 1) * query.limit;
      const [total, allForSummary, rows, feeTypes] = await Promise.all([
        tx.feeAssessment.count({ where }),
        tx.feeAssessment.findMany({
          where: { dojoId },
          select: { amountDueInr: true, amountReceivedInr: true, outstandingBalanceInr: true, status: true },
        }),
        tx.feeAssessment.findMany({
          where,
          include: {
            feeType: { select: { name: true, feeCategory: true } },
            membership: { include: { user: { select: { fullName: true } } } },
          },
          orderBy: [{ dueDate: 'desc' }, { createdAt: 'desc' }],
          skip,
          take: query.limit,
        }),
        tx.feeType.findMany({ where: { dojoId, isActive: true }, orderBy: { name: 'asc' } }),
      ]);

      let assessedPaise = 0;
      let collectedPaise = 0;
      let outstandingPaise = 0;
      let pendingCount = 0;
      for (const f of allForSummary) {
        assessedPaise += this.toPaise(f.amountDueInr.toString());
        collectedPaise += this.toPaise(f.amountReceivedInr.toString());
        outstandingPaise += this.toPaise(f.outstandingBalanceInr.toString());
        if (f.status === 'PENDING' || f.status === 'PARTIAL') pendingCount += 1;
      }

      return {
        summary: {
          currencyCode: 'INR',
          totalAssessedInr: this.formatPaise(assessedPaise),
          totalCollectedInr: this.formatPaise(collectedPaise),
          totalOutstandingInr: this.formatPaise(outstandingPaise),
          pendingCount,
        },
        feeTypes: feeTypes.map((ft) => ({
          id: ft.id,
          name: ft.name,
          code: ft.code,
          defaultAmountInr: Number(ft.defaultAmountInr).toFixed(2),
          billingCycle: ft.billingCycle,
        })),
        items: rows.map((f) => ({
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
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async createFeeAssessment(
    session: AuthUserSession,
    dto: CreateFeeAssessmentDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'FEE_RECORD', requestedDojoId, async (tx, orgId, dojoId) => {
      const [membership, feeType] = await Promise.all([
        tx.membership.findFirst({ where: { id: dto.membershipId, dojoId } }),
        tx.feeType.findFirst({ where: { id: dto.feeTypeId, dojoId } }),
      ]);
      if (!membership) throw new NotFoundException('Student membership not found in your assigned dojo');
      if (!feeType) throw new NotFoundException('Fee category not found in your assigned dojo');

      const duePaise = this.toPaise(dto.amountDueInr);
      const dueStr = this.formatPaise(duePaise);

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
            currencyCode: 'INR',
            amountDueInr: new Prisma.Decimal(dueStr),
            amountReceivedInr: new Prisma.Decimal('0.00'),
            outstandingBalanceInr: new Prisma.Decimal(dueStr),
            status: 'PENDING',
            dueDate: new Date(`${dto.dueDate.slice(0, 10)}T00:00:00.000Z`),
            recordedByUserId: session.userId,
            notes: dto.notes ?? null,
          },
        });

        await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_FEE_ASSESSMENT_CREATED', 'fee_assessments', created.id, {
          membershipId: membership.id,
          amountDueInr: dueStr,
          billingPeriod: dto.billingPeriod,
        });

        return { id: created.id, status: created.status, amountDueInr: dueStr };
      } catch (err) {
        if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
          throw new ConflictException('Fee assessment already exists for this student and billing period');
        }
        throw err;
      }
    });
  }

  async recordManualFeePayment(
    session: AuthUserSession,
    assessmentId: string,
    dto: RecordManualFeePaymentDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'FEE_RECORD', requestedDojoId, async (tx, orgId, dojoId) => {
      const dojo = await tx.dojo.findUnique({ where: { id: dojoId }, select: { name: true, code: true } });
      const outcome = await executeManualFeePaymentTransaction(tx, {
        organisationId: orgId,
        dojoId,
        dojoCode: dojo?.code ?? 'DOJO',
        dojoName: dojo?.name ?? session.dojoName ?? 'Dojo',
        assessmentId,
        actorUserId: session.userId,
        actorName: session.fullName,
        dto,
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_FEE_PAYMENT_RECORDED', 'fee_assessments', assessmentId, {
        amountAddedInr: outcome.deltaPaidInr,
        newStatus: outcome.status,
        receiptNumber: outcome.receiptNumber,
      });

      return outcome;
    });
  }

  async listFeePayments(
    session: AuthUserSession,
    requestedDojoId?: string,
    membershipId?: string,
    page = 1,
    limit = 20,
  ) {
    return this.withSeniorContext(session, 'FEE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const where: Prisma.FeePaymentWhereInput = { dojoId, ...(membershipId ? { membershipId } : {}) };
      const skip = (page - 1) * limit;
      const [total, rows] = await Promise.all([
        tx.feePayment.count({ where }),
        tx.feePayment.findMany({
          where,
          include: {
            membership: { include: { user: { select: { fullName: true } } } },
            feeAssessment: { include: { feeType: { select: { name: true } } } },
            recordedBy: { select: { fullName: true } },
            receipt: true,
          },
          orderBy: [{ paymentDate: 'desc' }, { recordedAt: 'desc' }],
          skip,
          take: limit,
        }),
      ]);
      return {
        items: rows.map((p) => ({
          id: p.id,
          assessmentId: p.feeAssessmentId,
          membershipId: p.membershipId,
          studentName: p.membership.user.fullName,
          membershipNumber: p.membership.membershipNumber,
          feeTypeName: p.feeAssessment.feeType.name,
          billingPeriod: p.feeAssessment.billingPeriod,
          amountPaidInr: Number(p.amountPaidInr).toFixed(2),
          paymentMethod: p.paymentMethod,
          paymentDate: p.paymentDate.toISOString().slice(0, 10),
          referenceNote: p.referenceNote,
          remarks: p.remarks,
          isWaiver: p.isWaiver,
          recordedByName: p.recordedBy.fullName,
          receiptId: p.receipt?.id ?? null,
          receiptNumber: p.receipt?.receiptNumber ?? null,
          recordedAt: p.recordedAt.toISOString(),
        })),
        page,
        limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getFeeReceipt(session: AuthUserSession, receiptId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'FEE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const r = await tx.feeReceipt.findFirst({
        where: { id: receiptId, dojoId },
        include: {
          dojo: { select: { name: true, code: true, address: true, city: true, state: true } },
          membership: { include: { user: { select: { fullName: true, phone: true, email: true } } } },
          feeAssessment: { include: { feeType: { select: { name: true } } } },
          issuedBy: { select: { fullName: true } },
          feePayment: { select: { referenceNote: true, remarks: true, isWaiver: true } },
        },
      });
      if (!r) throw new NotFoundException('Fee receipt not found in your assigned dojo');
      return {
        id: r.id,
        receiptNumber: r.receiptNumber,
        currencyCode: r.currencyCode,
        amountPaidInr: Number(r.amountPaidInr).toFixed(2),
        balanceAfterInr: Number(r.balanceAfterInr).toFixed(2),
        totalAmountInr: Number(r.feeAssessment.amountDueInr).toFixed(2),
        assessmentStatus: r.feeAssessment.status,
        paymentMethod: r.paymentMethod,
        paymentDate: r.paymentDate.toISOString().slice(0, 10),
        billingPeriod: r.feeAssessment.billingPeriod,
        feeTypeName: r.feeAssessment.feeType.name,
        studentName: r.membership.user.fullName,
        membershipNumber: r.membership.membershipNumber,
        studentPhone: r.membership.user.phone,
        dojoName: r.dojo.name,
        dojoCode: r.dojo.code,
        dojoAddress: [r.dojo.address, r.dojo.city, r.dojo.state].filter(Boolean).join(', '),
        issuedByName: r.issuedBy.fullName,
        referenceNote: r.feePayment.referenceNote,
        remarks: r.feePayment.remarks,
        isWaiver: r.feePayment.isWaiver,
        issuedAt: r.issuedAt.toISOString(),
      };
    });
  }

  async getMonthlyFeeReport(
    session: AuthUserSession,
    query: MasterFeeReportQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, SENIOR_PERMISSIONS.REPORT_VIEW, requestedDojoId, async (tx, _orgId, dojoId) => {
      const assessments = await tx.feeAssessment.findMany({
        where: { dojoId, ...(query.month ? { billingPeriod: query.month } : {}) },
        select: { amountDueInr: true, amountReceivedInr: true, outstandingBalanceInr: true, status: true },
      });
      return {
        currencyCode: 'INR',
        summary: {
          totalExpectedInr: formatPaiseAsInr(assessments.reduce((s, a) => s + paiseFromDecimalLike(a.amountDueInr), 0)),
          totalCollectedInr: formatPaiseAsInr(assessments.reduce((s, a) => s + paiseFromDecimalLike(a.amountReceivedInr), 0)),
          totalOutstandingInr: formatPaiseAsInr(assessments.reduce((s, a) => s + paiseFromDecimalLike(a.outstandingBalanceInr), 0)),
          paidCount: assessments.filter((a) => a.status === 'PAID').length,
          pendingCount: assessments.filter((a) => a.status === 'PENDING').length,
          partialCount: assessments.filter((a) => a.status === 'PARTIAL').length,
          waivedCount: assessments.filter((a) => a.status === 'WAIVED').length,
        },
      };
    });
  }

  // --- GRADINGS (GRADING_VIEW / GRADING_RECORD) ---

  async listGradings(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'GRADING_VIEW', requestedDojoId, async (tx, orgId, dojoId) => {
      const [belts, history] = await Promise.all([
        tx.beltRank.findMany({
          where: { organisationId: orgId },
          include: { karateStyle: { select: { name: true } } },
          orderBy: { rankOrder: 'asc' },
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
      ]);

      return {
        beltCatalog: belts.map((b) => ({
          id: b.id,
          name: b.name,
          rankOrder: b.rankOrder,
          colorHex: b.colorHex,
          isDan: b.isDan,
          karateStyleId: b.karateStyleId,
          karateStyleName: b.karateStyle.name,
        })),
        history: history.map((g) => ({
          id: g.id,
          membershipId: g.membershipId,
          studentName: g.membership.user.fullName,
          membershipNumber: g.membership.membershipNumber,
          fromBeltName: g.fromBeltRank?.name ?? null,
          toBeltName: g.toBeltRank.name,
          karateStyleName: g.toBeltRank.karateStyle.name,
          gradingDate: g.gradingDate.toISOString().slice(0, 10),
          passed: g.passed,
          remarks: g.remarks,
        })),
      };
    });
  }

  async recordGrading(session: AuthUserSession, dto: RecordGradingDto, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'GRADING_RECORD', requestedDojoId, async (tx, orgId, dojoId) => {
      const [membership, toBelt] = await Promise.all([
        tx.membership.findFirst({ where: { id: dto.membershipId, dojoId } }),
        tx.beltRank.findFirst({ where: { id: dto.toBeltRankId, organisationId: orgId } }),
      ]);
      if (!membership) throw new NotFoundException('Student membership not found in your assigned dojo');
      if (!toBelt) throw new NotFoundException('Target belt rank not found');

      const record = await tx.gradingRecord.create({
        data: {
          organisationId: orgId,
          dojoId,
          membershipId: membership.id,
          fromBeltRankId: membership.currentBeltRankId,
          toBeltRankId: toBelt.id,
          assessedByUserId: session.userId,
          gradingDate: new Date(`${dto.gradingDate.slice(0, 10)}T00:00:00.000Z`),
          passed: dto.passed,
          remarks: dto.remarks ?? null,
        },
      });

      if (dto.passed) {
        await tx.membership.update({
          where: { id: membership.id },
          data: { currentBeltRankId: toBelt.id },
        });
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_GRADING_RECORDED', 'grading_records', record.id, {
        membershipId: membership.id,
        toBeltRankId: toBelt.id,
        passed: dto.passed,
      });

      return { id: record.id, passed: record.passed };
    });
  }

  // --- EVENTS (EVENT_MANAGE) ---

  async listEvents(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'EVENT_MANAGE', requestedDojoId, async (tx, _orgId, dojoId) => {
      const rows = await tx.event.findMany({
        where: { dojoId },
        include: { registrations: { select: { id: true } } },
        orderBy: { startsAt: 'asc' },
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

  async listEventRegistrations(session: AuthUserSession, eventId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'EVENT_MANAGE', requestedDojoId, async (tx, _orgId, dojoId) => {
      const event = await tx.event.findFirst({ where: { id: eventId, dojoId }, select: { id: true } });
      if (!event) throw new NotFoundException('Event not found in your assigned dojo');

      const rows = await tx.eventRegistration.findMany({
        where: { eventId, dojoId },
        include: { membership: { include: { user: { select: { fullName: true } } } } },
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

  async createEvent(
    session: AuthUserSession,
    dto: CreateMasterEventDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, SENIOR_PERMISSIONS.EVENT_MANAGE, requestedDojoId, async (tx, orgId, dojoId) => {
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

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_EVENT_CREATED', 'events', created.id, {
        title: created.title,
        isPublic: created.isPublic,
      });

      return {
        id: created.id,
        title: created.title,
        description: created.description,
        eventType: created.eventType,
        location: created.location,
        startsAt: created.startsAt.toISOString(),
        endsAt: created.endsAt.toISOString(),
        isPublic: created.isPublic,
        maxParticipants: created.maxParticipants,
        registrationCount: 0,
      };
    });
  }

  async updateEvent(
    session: AuthUserSession,
    eventId: string,
    dto: UpdateMasterEventDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, SENIOR_PERMISSIONS.EVENT_MANAGE, requestedDojoId, async (tx, orgId, dojoId) => {
      const existing = await tx.event.findFirst({ where: { id: eventId, dojoId } });
      if (!existing) {
        throw new NotFoundException('Event not found in your assigned dojo');
      }

      const updated = await tx.event.update({
        where: { id: existing.id },
        data: {
          ...(dto.title !== undefined ? { title: dto.title } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.location !== undefined ? { location: dto.location } : {}),
          ...(dto.isPublic !== undefined ? { isPublic: dto.isPublic } : {}),
        },
        include: { registrations: { select: { id: true } } },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_EVENT_UPDATED', 'events', updated.id, {
        isPublic: updated.isPublic,
      });

      return {
        id: updated.id,
        title: updated.title,
        description: updated.description,
        eventType: updated.eventType,
        location: updated.location,
        startsAt: updated.startsAt.toISOString(),
        endsAt: updated.endsAt.toISOString(),
        isPublic: updated.isPublic,
        maxParticipants: updated.maxParticipants,
        registrationCount: updated.registrations.length,
      };
    });
  }

  // --- TOURNAMENTS & 5-JUDGE SCORING (TOURNAMENT_SCORE + Explicit JudgeAssignment) ---

  async listTournaments(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'TOURNAMENT_SCORE', requestedDojoId, async (tx, _orgId, dojoId) => {
      const rows = await tx.tournament.findMany({
        where: { hostDojoId: dojoId },
        include: {
          categories: { include: { participants: { select: { id: true } } } },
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

  async getTournamentDetail(session: AuthUserSession, tournamentId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'TOURNAMENT_SCORE', requestedDojoId, async (tx, _orgId, dojoId) => {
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
      if (!t) throw new NotFoundException('Tournament not found in your assigned dojo');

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

  async submitJudgeScore(
    session: AuthUserSession,
    tournamentId: string,
    dto: SubmitJudgeScoreDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'TOURNAMENT_SCORE', requestedDojoId, async (tx, orgId, dojoId) => {
      const assignment = await tx.judgeAssignment.findFirst({
        where: {
          tournamentId,
          categoryId: dto.categoryId,
          judgeUserId: session.userId,
        },
      });
      if (!assignment) {
        throw new ForbiddenException('You are not assigned to any judge slot (1..5) for this category');
      }

      const participant = await tx.tournamentParticipant.findFirst({
        where: { id: dto.participantId, categoryId: dto.categoryId, tournamentId, dojoId },
      });
      if (!participant) {
        throw new NotFoundException('Tournament participant not found in this dojo category');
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
      if (existing) {
        throw new ConflictException('Duplicate score rejected: you have already scored this participant');
      }

      const saved = await tx.judgeScore.create({
        data: {
          organisationId: orgId,
          categoryId: dto.categoryId,
          participantId: participant.id,
          judgeAssignmentId: assignment.id,
          rawScore: scoreDecimal,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_TOURNAMENT_SCORE_SUBMITTED', 'judge_scores', saved.id, {
        categoryId: dto.categoryId,
        participantId: participant.id,
        judgeSlot: assignment.judgeSlot,
        rawScore: dto.rawScore.toFixed(2),
      });

      const result = await tx.tournamentResult.findUnique({ where: { participantId: participant.id } });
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

  // --- ANNOUNCEMENTS & SETTINGS (ANNOUNCEMENT_PUBLISH / DOJO_SETTINGS_VIEW) ---

  async listAnnouncements(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'ANNOUNCEMENT_PUBLISH', requestedDojoId, async (tx, _orgId, dojoId) => {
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
    dto: CreateMasterAnnouncementDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'ANNOUNCEMENT_PUBLISH', requestedDojoId, async (tx, orgId, dojoId) => {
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

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_ANNOUNCEMENT_PUBLISHED', 'announcements', created.id, {
        title: created.title,
      });

      return { id: created.id, title: created.title };
    });
  }

  async getDojoSettings(session: AuthUserSession, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'DOJO_SETTINGS_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const dojo = await tx.dojo.findUnique({
        where: { id: dojoId },
        include: { settings: true },
      });
      if (!dojo) throw new NotFoundException('Assigned dojo not found');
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
}
