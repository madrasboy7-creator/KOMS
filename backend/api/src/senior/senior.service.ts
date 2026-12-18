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
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  MasterApplicationQueryDto,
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

  // --- STUDENTS (STUDENT_VIEW - read-only) ---

  async listStudents(
    session: AuthUserSession,
    query: MasterStudentQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'STUDENT_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const where: Prisma.MembershipWhereInput = { dojoId };
      if (query.status) where.status = query.status;
      if (query.beltRankId) where.currentBeltRankId = query.beltRankId;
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
            currentBeltRank: { include: { karateStyle: { select: { name: true } } } },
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

  async getStudentDetail(session: AuthUserSession, membershipId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'STUDENT_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const m = await tx.membership.findFirst({
        where: { id: membershipId, dojoId },
        include: {
          user: { select: { id: true, fullName: true, email: true, phone: true } },
          currentBeltRank: { include: { karateStyle: { select: { name: true } } } },
          attendanceRecords: { select: { status: true } },
        },
      });
      if (!m) {
        throw new NotFoundException('Student membership not found in your assigned dojo');
      }

      const presentCount = m.attendanceRecords.filter((a) => a.status === 'PRESENT' || a.status === 'LATE').length;
      const attendancePercentage =
        m.attendanceRecords.length > 0 ? Number(((presentCount / m.attendanceRecords.length) * 100).toFixed(1)) : 0;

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
          totalSessions: m.attendanceRecords.length,
          presentCount,
          attendancePercentage,
        },
      };
    });
  }

  // --- ATTENDANCE (ATTENDANCE_VIEW / ATTENDANCE_MARK) ---

  async listAttendanceSessions(
    session: AuthUserSession,
    query: MasterPaginationQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'ATTENDANCE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const skip = (query.page - 1) * query.limit;
      const [total, sessions] = await Promise.all([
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
        items: sessions.map((s) => ({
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
      const created = await tx.attendanceSession.create({
        data: {
          organisationId: orgId,
          dojoId,
          sessionDate: new Date(`${dto.sessionDate.slice(0, 10)}T00:00:00.000Z`),
          sessionTitle: dto.sessionTitle,
          startTime: dto.startTime ?? null,
          endTime: dto.endTime ?? null,
          createdByUserId: session.userId,
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_ATTENDANCE_SESSION_CREATED', 'attendance_sessions', created.id, {
        sessionTitle: created.sessionTitle,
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

  async getAttendanceSessionDetail(session: AuthUserSession, sessionId: string, requestedDojoId?: string) {
    return this.withSeniorContext(session, 'ATTENDANCE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const attSession = await tx.attendanceSession.findFirst({
        where: { id: sessionId, dojoId },
        include: { records: true },
      });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found in your assigned dojo');
      }

      const activeMembers = await tx.membership.findMany({
        where: { dojoId, status: 'ACTIVE' },
        include: { user: { select: { fullName: true } } },
        orderBy: { membershipNumber: 'asc' },
      });

      const byMember = new Map(attSession.records.map((r) => [r.membershipId, r]));

      return {
        id: attSession.id,
        sessionDate: attSession.sessionDate.toISOString().slice(0, 10),
        sessionTitle: attSession.sessionTitle,
        startTime: attSession.startTime,
        endTime: attSession.endTime,
        roster: activeMembers.map((m) => {
          const rec = byMember.get(m.id);
          return {
            membershipId: m.id,
            membershipNumber: m.membershipNumber,
            studentName: m.user.fullName,
            status: rec?.status ?? null,
            notes: rec?.notes ?? null,
            recordedAt: rec ? rec.recordedAt.toISOString() : null,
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
    await this.withSeniorContext(session, 'ATTENDANCE_MARK', requestedDojoId, async (tx, orgId, dojoId) => {
      const attSession = await tx.attendanceSession.findFirst({ where: { id: sessionId, dojoId } });
      if (!attSession) {
        throw new NotFoundException('Attendance session not found in your assigned dojo');
      }

      for (const entry of dto.entries) {
        const membership = await tx.membership.findFirst({
          where: { id: entry.membershipId, dojoId, status: 'ACTIVE' },
        });
        if (!membership) {
          throw new BadRequestException(`Active membership ${entry.membershipId} not found in dojo`);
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
      }

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_ATTENDANCE_MARKED', 'attendance_sessions', sessionId, {
        entriesCount: dto.entries.length,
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

  // --- MANUAL INR FEES (FEE_VIEW / FEE_RECORD) ---

  async listFeeAssessments(
    session: AuthUserSession,
    query: MasterPaginationQueryDto,
    requestedDojoId?: string,
  ) {
    return this.withSeniorContext(session, 'FEE_VIEW', requestedDojoId, async (tx, _orgId, dojoId) => {
      const skip = (query.page - 1) * query.limit;
      const [total, allForSummary, rows, feeTypes] = await Promise.all([
        tx.feeAssessment.count({ where: { dojoId } }),
        tx.feeAssessment.findMany({
          where: { dojoId },
          select: { amountDueInr: true, amountReceivedInr: true, outstandingBalanceInr: true, status: true },
        }),
        tx.feeAssessment.findMany({
          where: { dojoId },
          include: {
            feeType: { select: { name: true } },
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
      const existing = await tx.feeAssessment.findFirst({ where: { id: assessmentId, dojoId } });
      if (!existing) throw new NotFoundException('Fee assessment not found in your assigned dojo');

      const duePaise = this.toPaise(existing.amountDueInr.toString());
      const alreadyPaise = this.toPaise(existing.amountReceivedInr.toString());
      const paymentPaise = this.toPaise(dto.amountReceivedInr);
      const newReceivedPaise = alreadyPaise + paymentPaise;

      if (newReceivedPaise > duePaise) {
        throw new BadRequestException('Total received INR amount cannot exceed assessed amount due');
      }

      const newOutstandingPaise = duePaise - newReceivedPaise;
      const newStatus =
        dto.waiveRemaining && newOutstandingPaise > 0
          ? 'WAIVED'
          : newOutstandingPaise === 0
            ? 'PAID'
            : newReceivedPaise > 0
              ? 'PARTIAL'
              : 'PENDING';

      const updated = await tx.feeAssessment.update({
        where: { id: existing.id },
        data: {
          amountReceivedInr: new Prisma.Decimal(this.formatPaise(newReceivedPaise)),
          outstandingBalanceInr: new Prisma.Decimal(this.formatPaise(newStatus === 'WAIVED' ? 0 : newOutstandingPaise)),
          status: newStatus,
          recordedByUserId: session.userId,
          notes: dto.notes ?? existing.notes,
        },
      });

      await tx.feeRecordHistory.create({
        data: {
          organisationId: orgId,
          dojoId,
          feeAssessmentId: updated.id,
          previousStatus: existing.status,
          newStatus,
          previousAmountReceivedInr: existing.amountReceivedInr,
          newAmountReceivedInr: updated.amountReceivedInr,
          deltaReceivedInr: new Prisma.Decimal(this.formatPaise(paymentPaise)),
          recordedByUserId: session.userId,
          reason: dto.notes ?? 'Manual INR collection (Senior)',
        },
      });

      await this.recordAudit(tx, session, orgId, dojoId, 'SENIOR_FEE_PAYMENT_RECORDED', 'fee_assessments', updated.id, {
        amountAddedInr: this.formatPaise(paymentPaise),
        newStatus,
      });

      return {
        id: updated.id,
        status: updated.status,
        amountDueInr: Number(updated.amountDueInr).toFixed(2),
        amountReceivedInr: Number(updated.amountReceivedInr).toFixed(2),
        outstandingBalanceInr: Number(updated.outstandingBalanceInr).toFixed(2),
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
