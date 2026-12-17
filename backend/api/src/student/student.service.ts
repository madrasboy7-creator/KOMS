import {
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
import { PaginatedResponse } from '../public/public.dto';
import {
  StudentAchievementItemDto,
  StudentAchievementsQueryDto,
  StudentAnnouncementItemDto,
  StudentAttendanceQueryDto,
  StudentAttendanceRecordDto,
  StudentAttendanceResponseDto,
  StudentAttendanceSummaryDto,
  StudentBeltRankDto,
  StudentCertificateFileDto,
  StudentCertificateItemDto,
  StudentDashboardDto,
  StudentFeeAssessmentDto,
  StudentFeesResponseDto,
  StudentGradingRecordDto,
  StudentGradingResponseDto,
  StudentMonthlyAttendanceDto,
  StudentNotificationItemDto,
  StudentNotificationsQueryDto,
  StudentNotificationsResponseDto,
  StudentPaginationQueryDto,
  StudentProfileDto,
  StudentQrTokenDto,
  StudentQrVerificationDto,
  StudentRecentActivityDto,
  UpdateStudentProfileDto,
  VerifyStudentQrDto,
} from './student.dto';

interface QrPayload {
  typ: 'KOMS_QR_ID';
  mid: string;
  uid: string;
  did: string;
  oid: string;
  num: string;
  iat: number;
  exp: number;
}

const QR_TTL_SECONDS = 15 * 60;

@Injectable()
export class StudentService {
  constructor(
    private readonly prismaService: PrismaService,
    private readonly configService: ConfigService,
  ) {}

  private ensureConfigured(): void {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }
  }

  private getQrSigningSecret(): string {
    const secret =
      this.configService.get<string>('QR_SIGNING_SECRET') ||
      this.configService.get<string>('SUPABASE_JWT_SECRET');
    if (!secret) {
      throw new ServiceUnavailableException('QR signing key is not configured on this server');
    }
    return secret;
  }

  private async withStudentContext<T>(
    session: AuthUserSession,
    fn: (tx: Prisma.TransactionClient, membershipId: string, dojoId: string, orgId: string) => Promise<T>,
  ): Promise<T> {
    this.ensureConfigured();
    if (session.portalRole !== PortalRole.STUDENT || !session.dojoId) {
      throw new ForbiddenException('Active student dojo membership is required');
    }

    return this.prismaService.withIdentityContext(
      {
        userId: session.userId,
        portalRole: PortalRole.STUDENT,
        organisationId: session.organisationId,
        dojoId: session.dojoId,
      },
      async (tx) => {
        const membership = await tx.membership.findFirst({
          where: {
            userId: session.userId,
            organisationId: session.organisationId,
            dojoId: session.dojoId!,
            status: 'ACTIVE',
          },
          select: { id: true, dojoId: true, organisationId: true },
        });
        if (!membership) {
          throw new ForbiddenException(
            'Your student membership is not active. Please contact your Dojo Master.',
          );
        }
        return fn(tx, membership.id, membership.dojoId, membership.organisationId);
      },
    );
  }

  async getDashboard(session: AuthUserSession): Promise<StudentDashboardDto> {
    const profile = await this.getProfile(session);
    const qrPreview = this.buildQrToken(profile);

    return this.withStudentContext(session, async (tx, membershipId, dojoId, orgId) => {
      const now = new Date();
      const [
        allAttendance,
        latestGrading,
        achievementsCount,
        certificates,
        feeAssessments,
        unreadNotificationsCount,
        latestAnnouncement,
      ] = await Promise.all([
        tx.attendanceRecord.findMany({
          where: { membershipId },
          include: {
            session: { select: { sessionDate: true, sessionTitle: true } },
          },
          orderBy: [{ session: { sessionDate: 'desc' } }, { recordedAt: 'desc' }],
        }),
        tx.gradingRecord.findFirst({
          where: { membershipId },
          include: {
            toBeltRank: { include: { karateStyle: { select: { name: true } } } },
          },
          orderBy: { gradingDate: 'desc' },
        }),
        tx.studentAchievement.count({ where: { membershipId } }),
        tx.certificate.findMany({
          where: { membershipId },
          orderBy: { issuedDate: 'desc' },
          take: 20,
        }),
        tx.feeAssessment.findMany({
          where: { membershipId },
          include: { feeType: { select: { name: true } } },
          orderBy: { updatedAt: 'desc' },
        }),
        tx.notification.count({
          where: { recipientUserId: session.userId, readAt: null },
        }),
        tx.announcement.findFirst({
          where: {
            organisationId: orgId,
            OR: [{ isPublic: true }, { dojoId }],
            AND: [{ OR: [{ expiresAt: null }, { expiresAt: { gt: now } }] }],
          },
          orderBy: { publishedAt: 'desc' },
        }),
      ]);

      const totalAttendanceSessions = allAttendance.length;
      const presentEquivalent = allAttendance.filter(
        (r) => r.status === 'PRESENT' || r.status === 'LATE',
      ).length;
      const attendancePercentage =
        totalAttendanceSessions > 0
          ? Number(((presentEquivalent / totalAttendanceSessions) * 100).toFixed(1))
          : 0;

      const pendingAssessments = feeAssessments.filter(
        (f) => f.status === 'PENDING' || f.status === 'PARTIAL',
      );
      const totalOutstanding = feeAssessments.reduce(
        (sum, f) => sum + Number(f.outstandingBalanceInr),
        0,
      );

      const recentActivities: StudentRecentActivityDto[] = [];
      const latestAttendance = allAttendance[0];
      if (latestAttendance) {
        recentActivities.push({
          id: `att_${latestAttendance.id}`,
          activityType: 'ATTENDANCE',
          title: `${latestAttendance.status} — ${latestAttendance.session.sessionTitle}`,
          subtitle: `Session on ${latestAttendance.session.sessionDate.toISOString().slice(0, 10)}`,
          occurredAt: latestAttendance.recordedAt.toISOString(),
        });
      }
      if (latestGrading) {
        recentActivities.push({
          id: `grd_${latestGrading.id}`,
          activityType: 'GRADING',
          title: `${latestGrading.passed ? 'Passed' : 'Attempted'} ${latestGrading.toBeltRank.name}`,
          subtitle: latestGrading.toBeltRank.karateStyle.name,
          occurredAt: latestGrading.gradingDate.toISOString(),
        });
      }
      const latestCert = certificates[0];
      if (latestCert) {
        recentActivities.push({
          id: `cert_${latestCert.id}`,
          activityType: 'CERTIFICATE',
          title: latestCert.title,
          subtitle: `Certificate #${latestCert.certificateNumber}`,
          occurredAt: latestCert.issuedDate.toISOString(),
        });
      }
      const latestFee = feeAssessments[0];
      if (latestFee) {
        recentActivities.push({
          id: `fee_${latestFee.id}`,
          activityType: 'FEE',
          title: `${latestFee.feeType.name} (${latestFee.status})`,
          subtitle: `Due ₹${Number(latestFee.amountDueInr).toFixed(2)} • ${latestFee.billingPeriod}`,
          occurredAt: latestFee.updatedAt.toISOString(),
        });
      }
      if (latestAnnouncement) {
        recentActivities.push({
          id: `ann_${latestAnnouncement.id}`,
          activityType: 'ANNOUNCEMENT',
          title: latestAnnouncement.title,
          subtitle: latestAnnouncement.dojoId ? 'Dojo Announcement' : 'Organisation Announcement',
          occurredAt: latestAnnouncement.publishedAt.toISOString(),
        });
      }

      recentActivities.sort((a, b) => b.occurredAt.localeCompare(a.occurredAt));

      return {
        profile,
        qrPreview,
        attendancePercentage,
        totalAttendanceSessions,
        achievementsCount,
        certificatesCount: certificates.length,
        pendingFeesCount: pendingAssessments.length,
        totalOutstandingInr: totalOutstanding.toFixed(2),
        unreadNotificationsCount,
        recentActivities: recentActivities.slice(0, 6),
      };
    });
  }

  async getProfile(session: AuthUserSession): Promise<StudentProfileDto> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const membership = await tx.membership.findUnique({
        where: { id: membershipId },
        include: {
          user: {
            select: {
              id: true,
              fullName: true,
              email: true,
              phone: true,
            },
          },
          dojo: {
            include: {
              organisation: { select: { id: true, name: true } },
            },
          },
          application: {
            select: {
              dateOfBirth: true,
              guardianName: true,
              previousExperience: true,
            },
          },
          currentBeltRank: {
            include: {
              karateStyle: { select: { id: true, name: true, code: true } },
            },
          },
        },
      });

      if (!membership) {
        throw new NotFoundException('Active student membership not found');
      }

      const location = [
        membership.dojo.address,
        membership.dojo.city,
        membership.dojo.state,
        membership.dojo.country,
      ]
        .filter((part): part is string => Boolean(part && part.trim()))
        .join(', ');

      const belt = membership.currentBeltRank
        ? {
            id: membership.currentBeltRank.id,
            name: membership.currentBeltRank.name,
            rankOrder: membership.currentBeltRank.rankOrder,
            colorHex: membership.currentBeltRank.colorHex,
            isDan: membership.currentBeltRank.isDan,
            karateStyleId: membership.currentBeltRank.karateStyle.id,
            karateStyleName: membership.currentBeltRank.karateStyle.name,
            karateStyleCode: membership.currentBeltRank.karateStyle.code,
          }
        : null;

      return {
        userId: membership.user.id,
        membershipId: membership.id,
        membershipNumber: membership.membershipNumber,
        membershipStatus: membership.status,
        fullName: membership.user.fullName,
        email: membership.user.email,
        phone: membership.user.phone,
        dateOfBirth: membership.application?.dateOfBirth
          ? membership.application.dateOfBirth.toISOString().slice(0, 10)
          : null,
        guardianName: membership.application?.guardianName ?? null,
        previousExperience: membership.application?.previousExperience ?? null,
        organisationId: membership.dojo.organisation.id,
        organisationName: membership.dojo.organisation.name,
        dojoId: membership.dojo.id,
        dojoName: membership.dojo.name,
        dojoCode: membership.dojo.code,
        dojoLocation: location,
        joinedAt: membership.joinedAt.toISOString(),
        karateStyleName: belt?.karateStyleName ?? null,
        currentBeltRank: belt,
      };
    });
  }

  async updateProfile(
    session: AuthUserSession,
    dto: UpdateStudentProfileDto,
  ): Promise<StudentProfileDto> {
    try {
      await this.withStudentContext(session, async (tx) => {
        const updates: Prisma.ProfileUpdateInput = {};
        if (dto.phone !== undefined) {
          updates.phone = dto.phone;
        }
        if (dto.email !== undefined) {
          updates.email = dto.email.toLowerCase();
        }
        if (Object.keys(updates).length > 0) {
          await tx.profile.update({
            where: { id: session.userId },
            data: updates,
          });
        }
      });
    } catch (error) {
      if (error instanceof Prisma.PrismaClientKnownRequestError && error.code === 'P2002') {
        throw new ConflictException('That email address is already registered to another account');
      }
      throw error;
    }

    return this.getProfile(session);
  }

  async getQrId(session: AuthUserSession): Promise<StudentQrTokenDto> {
    const profile = await this.getProfile(session);
    return this.buildQrToken(profile);
  }

  async verifyQrId(
    session: AuthUserSession,
    dto: VerifyStudentQrDto,
  ): Promise<StudentQrVerificationDto> {
    const secret = this.getQrSigningSecret();
    const parts = dto.token.split('.');
    if (parts.length !== 2) {
      return {
        valid: false,
        reason: 'Malformed QR verification token',
        membershipNumber: null,
        membershipStatus: null,
        dojoName: null,
        expiresAtEpochMs: null,
      };
    }

    const [encodedPayload, encodedSig] = parts;
    const expectedSig = createHmac('sha256', secret).update(encodedPayload).digest();
    const actualSig = Buffer.from(encodedSig, 'base64url');
    if (expectedSig.length !== actualSig.length || !timingSafeEqual(expectedSig, actualSig)) {
      return {
        valid: false,
        reason: 'QR signature verification failed',
        membershipNumber: null,
        membershipStatus: null,
        dojoName: null,
        expiresAtEpochMs: null,
      };
    }

    let payload: QrPayload;
    try {
      payload = JSON.parse(Buffer.from(encodedPayload, 'base64url').toString('utf8')) as QrPayload;
    } catch {
      return {
        valid: false,
        reason: 'Invalid QR payload',
        membershipNumber: null,
        membershipStatus: null,
        dojoName: null,
        expiresAtEpochMs: null,
      };
    }

    if (payload.typ !== 'KOMS_QR_ID' || payload.uid !== session.userId) {
      return {
        valid: false,
        reason: 'QR token does not belong to the authenticated student',
        membershipNumber: null,
        membershipStatus: null,
        dojoName: null,
        expiresAtEpochMs: payload.exp * 1000,
      };
    }

    if (payload.exp <= Math.floor(Date.now() / 1000)) {
      return {
        valid: false,
        reason: 'QR verification token has expired. Please refresh your Digital ID.',
        membershipNumber: payload.num,
        membershipStatus: null,
        dojoName: null,
        expiresAtEpochMs: payload.exp * 1000,
      };
    }

    return this.withStudentContext(session, async (tx, membershipId) => {
      if (payload.mid !== membershipId) {
        return {
          valid: false,
          reason: 'QR token membership mismatch',
          membershipNumber: null,
          membershipStatus: null,
          dojoName: null,
          expiresAtEpochMs: payload.exp * 1000,
        };
      }

      const membership = await tx.membership.findUnique({
        where: { id: membershipId },
        include: { dojo: { select: { name: true } } },
      });

      if (!membership || membership.status !== 'ACTIVE') {
        return {
          valid: false,
          reason: 'Membership is revoked or no longer active',
          membershipNumber: membership?.membershipNumber ?? null,
          membershipStatus: membership?.status ?? null,
          dojoName: membership?.dojo.name ?? null,
          expiresAtEpochMs: payload.exp * 1000,
        };
      }

      return {
        valid: true,
        reason: 'Active KOMS membership verified',
        membershipNumber: membership.membershipNumber,
        membershipStatus: membership.status,
        dojoName: membership.dojo.name,
        expiresAtEpochMs: payload.exp * 1000,
      };
    });
  }

  async getAttendance(
    session: AuthUserSession,
    query: StudentAttendanceQueryDto,
  ): Promise<StudentAttendanceResponseDto> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const allRecords = await tx.attendanceRecord.findMany({
        where: { membershipId },
        include: {
          session: {
            select: {
              id: true,
              sessionDate: true,
              sessionTitle: true,
              startTime: true,
              endTime: true,
            },
          },
          dojo: { select: { name: true } },
        },
        orderBy: [{ session: { sessionDate: 'desc' } }, { recordedAt: 'desc' }],
      });

      const summary = this.buildAttendanceSummary(allRecords);

      let filtered = allRecords;
      if (query.status) {
        filtered = filtered.filter((r) => r.status === query.status);
      }
      if (query.month) {
        filtered = filtered.filter((r) =>
          r.session.sessionDate.toISOString().slice(0, 7) === query.month,
        );
      }
      if (query.from) {
        filtered = filtered.filter(
          (r) => r.session.sessionDate.toISOString().slice(0, 10) >= query.from!,
        );
      }
      if (query.to) {
        filtered = filtered.filter(
          (r) => r.session.sessionDate.toISOString().slice(0, 10) <= query.to!,
        );
      }

      const total = filtered.length;
      const skip = (query.page - 1) * query.limit;
      const paged = filtered.slice(skip, skip + query.limit).map<StudentAttendanceRecordDto>((r) => ({
        id: r.id,
        sessionId: r.session.id,
        sessionDate: r.session.sessionDate.toISOString().slice(0, 10),
        sessionTitle: r.session.sessionTitle,
        startTime: r.session.startTime,
        endTime: r.session.endTime,
        dojoName: r.dojo.name,
        status: r.status,
        notes: r.notes,
        recordedAt: r.recordedAt.toISOString(),
      }));

      return {
        summary,
        items: paged,
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + paged.length < total,
      };
    });
  }

  async getGradings(session: AuthUserSession): Promise<StudentGradingResponseDto> {
    const profile = await this.getProfile(session);
    return this.withStudentContext(session, async (tx, membershipId, _dojoId, orgId) => {
      const records = await tx.gradingRecord.findMany({
        where: { membershipId },
        include: {
          dojo: { select: { name: true } },
          fromBeltRank: { select: { name: true, colorHex: true } },
          toBeltRank: {
            include: {
              karateStyle: { select: { id: true, name: true, code: true } },
            },
          },
        },
        orderBy: { gradingDate: 'desc' },
      });

      const targetStyleId =
        profile.currentBeltRank?.karateStyleId ?? records[0]?.toBeltRank.karateStyle.id;

      const beltRanks = targetStyleId
        ? await tx.beltRank.findMany({
            where: { organisationId: orgId, karateStyleId: targetStyleId },
            include: { karateStyle: { select: { id: true, name: true, code: true } } },
            orderBy: { rankOrder: 'asc' },
          })
        : [];

      const mappedCatalog: StudentBeltRankDto[] = beltRanks.map((b) => ({
        id: b.id,
        name: b.name,
        rankOrder: b.rankOrder,
        colorHex: b.colorHex,
        isDan: b.isDan,
        karateStyleId: b.karateStyle.id,
        karateStyleName: b.karateStyle.name,
        karateStyleCode: b.karateStyle.code,
      }));

      const history: StudentGradingRecordDto[] = records.map((r) => ({
        id: r.id,
        gradingDate: r.gradingDate.toISOString().slice(0, 10),
        passed: r.passed,
        remarks: r.remarks,
        dojoName: r.dojo.name,
        fromBeltName: r.fromBeltRank?.name ?? null,
        fromBeltColorHex: r.fromBeltRank?.colorHex ?? null,
        toBeltName: r.toBeltRank.name,
        toBeltColorHex: r.toBeltRank.colorHex,
        toBeltIsDan: r.toBeltRank.isDan,
        karateStyleName: r.toBeltRank.karateStyle.name,
      }));

      return {
        karateStyleName: profile.karateStyleName ?? history[0]?.karateStyleName ?? null,
        currentBeltRank: profile.currentBeltRank,
        latestGradingDate: history[0]?.gradingDate ?? null,
        beltCatalog: mappedCatalog,
        history,
      };
    });
  }

  async getAchievements(
    session: AuthUserSession,
    query: StudentAchievementsQueryDto,
  ): Promise<PaginatedResponse<StudentAchievementItemDto>> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const where: Prisma.StudentAchievementWhereInput = { membershipId };
      if (query.category) {
        where.achievement = {
          category: { equals: query.category, mode: 'insensitive' },
        };
      }

      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.studentAchievement.count({ where }),
        tx.studentAchievement.findMany({
          where,
          include: {
            achievement: true,
            dojo: { select: { name: true } },
          },
          orderBy: { awardedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((row) => ({
          id: row.id,
          achievementId: row.achievement.id,
          title: row.achievement.title,
          description: row.achievement.description,
          category: row.achievement.category,
          dojoName: row.dojo.name,
          awardedAt: row.awardedAt.toISOString(),
          notes: row.notes,
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getCertificates(
    session: AuthUserSession,
    query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentCertificateItemDto>> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.certificate.count({ where: { membershipId } }),
        tx.certificate.findMany({
          where: { membershipId },
          include: {
            dojo: {
              include: { organisation: { select: { name: true } } },
            },
          },
          orderBy: { issuedDate: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((row) => ({
          id: row.id,
          certificateNumber: row.certificateNumber,
          title: row.title,
          issuedFor: row.issuedFor,
          issuedDate: row.issuedDate.toISOString().slice(0, 10),
          dojoName: row.dojo.name,
          organisationName: row.dojo.organisation.name,
          hasDownloadableFile: Boolean(row.mediaObjectId),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getCertificateDetail(
    session: AuthUserSession,
    certificateId: string,
  ): Promise<StudentCertificateItemDto> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const row = await tx.certificate.findFirst({
        where: { id: certificateId, membershipId },
        include: {
          dojo: {
            include: { organisation: { select: { name: true } } },
          },
        },
      });
      if (!row) {
        throw new NotFoundException('Certificate not found');
      }
      return {
        id: row.id,
        certificateNumber: row.certificateNumber,
        title: row.title,
        issuedFor: row.issuedFor,
        issuedDate: row.issuedDate.toISOString().slice(0, 10),
        dojoName: row.dojo.name,
        organisationName: row.dojo.organisation.name,
        hasDownloadableFile: Boolean(row.mediaObjectId),
      };
    });
  }

  async getCertificateFile(
    session: AuthUserSession,
    certificateId: string,
  ): Promise<StudentCertificateFileDto> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const cert = await tx.certificate.findFirst({
        where: { id: certificateId, membershipId },
        include: { mediaObject: true },
      });
      if (!cert) {
        throw new NotFoundException('Certificate not found');
      }
      if (!cert.mediaObjectId || !cert.mediaObject) {
        throw new NotFoundException('No downloadable document file is attached to this certificate');
      }

      const supabaseUrl = this.configService.get<string>('SUPABASE_URL')?.replace(/\/+$/, '');
      if (!supabaseUrl) {
        throw new ServiceUnavailableException(
          'Document storage service is not configured on this server',
        );
      }

      const objectPath = cert.mediaObject.objectPath.replace(/^\/+/, '');
      const bucket = cert.mediaObject.bucketName;
      const downloadUrl = `${supabaseUrl}/storage/v1/object/authenticated/${bucket}/${objectPath}`;
      const fileName = objectPath.split('/').pop() || `${cert.certificateNumber}.pdf`;

      return {
        certificateId: cert.id,
        certificateNumber: cert.certificateNumber,
        fileName,
        mimeType: cert.mediaObject.mimeType,
        downloadUrl,
        expiresInSeconds: 300,
      };
    });
  }

  async getFees(
    session: AuthUserSession,
    query: StudentPaginationQueryDto,
  ): Promise<StudentFeesResponseDto> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const allAssessments = await tx.feeAssessment.findMany({
        where: { membershipId },
        include: {
          feeType: {
            select: { name: true, code: true, billingCycle: true },
          },
        },
        orderBy: [{ dueDate: 'desc' }, { createdAt: 'desc' }],
      });

      const totalAssessed = allAssessments.reduce((sum, item) => sum + Number(item.amountDueInr), 0);
      const totalPaid = allAssessments.reduce((sum, item) => sum + Number(item.amountReceivedInr), 0);
      const totalOutstanding = allAssessments.reduce(
        (sum, item) => sum + Number(item.outstandingBalanceInr),
        0,
      );
      const pendingCount = allAssessments.filter(
        (item) => item.status === 'PENDING' || item.status === 'PARTIAL',
      ).length;
      const latestPaid = allAssessments
        .filter((item) => Number(item.amountReceivedInr) > 0)
        .sort((a, b) => b.updatedAt.getTime() - a.updatedAt.getTime())[0];

      const todayStr = new Date().toISOString().slice(0, 10);
      const skip = (query.page - 1) * query.limit;
      const paged = allAssessments.slice(skip, skip + query.limit).map<StudentFeeAssessmentDto>((item) => {
        const dueDateStr = item.dueDate.toISOString().slice(0, 10);
        const isPendingOrPartial = item.status === 'PENDING' || item.status === 'PARTIAL';
        return {
          id: item.id,
          feeTypeName: item.feeType.name,
          feeTypeCode: item.feeType.code,
          billingCycle: item.feeType.billingCycle,
          billingPeriod: item.billingPeriod,
          billingPeriodStart: item.billingPeriodStart.toISOString().slice(0, 10),
          billingPeriodEnd: item.billingPeriodEnd.toISOString().slice(0, 10),
          currencyCode: item.currencyCode,
          amountDueInr: Number(item.amountDueInr).toFixed(2),
          amountReceivedInr: Number(item.amountReceivedInr).toFixed(2),
          outstandingBalanceInr: Number(item.outstandingBalanceInr).toFixed(2),
          status: item.status,
          dueDate: dueDateStr,
          isOverdue: isPendingOrPartial && dueDateStr < todayStr,
          notes: item.notes,
          updatedAt: item.updatedAt.toISOString(),
        };
      });

      return {
        summary: {
          currencyCode: 'INR',
          totalAssessedInr: totalAssessed.toFixed(2),
          totalPaidInr: totalPaid.toFixed(2),
          totalOutstandingInr: totalOutstanding.toFixed(2),
          pendingCount,
          latestPaymentDate: latestPaid ? latestPaid.updatedAt.toISOString() : null,
        },
        items: paged,
        page: query.page,
        limit: query.limit,
        total: allAssessments.length,
        hasMore: skip + paged.length < allAssessments.length,
      };
    });
  }

  async getAnnouncements(
    session: AuthUserSession,
    query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentAnnouncementItemDto>> {
    return this.withStudentContext(session, async (tx, _membershipId, dojoId, orgId) => {
      const now = new Date();
      const where: Prisma.AnnouncementWhereInput = {
        organisationId: orgId,
        OR: [{ isPublic: true }, { dojoId }],
        AND: [{ OR: [{ expiresAt: null }, { expiresAt: { gt: now } }] }],
      };

      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.announcement.count({ where }),
        tx.announcement.findMany({
          where,
          include: { dojo: { select: { name: true } } },
          orderBy: { publishedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((row) => ({
          id: row.id,
          organisationId: row.organisationId,
          dojoId: row.dojoId,
          dojoName: row.dojo?.name ?? null,
          scope: row.dojoId ? 'DOJO' : 'ORGANISATION',
          isPublic: row.isPublic,
          title: row.title,
          body: row.body,
          publishedAt: row.publishedAt.toISOString(),
          expiresAt: row.expiresAt ? row.expiresAt.toISOString() : null,
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getAnnouncementDetail(
    session: AuthUserSession,
    announcementId: string,
  ): Promise<StudentAnnouncementItemDto> {
    return this.withStudentContext(session, async (tx, _membershipId, dojoId, orgId) => {
      const row = await tx.announcement.findFirst({
        where: {
          id: announcementId,
          organisationId: orgId,
          OR: [{ isPublic: true }, { dojoId }],
        },
        include: { dojo: { select: { name: true } } },
      });
      if (!row) {
        throw new NotFoundException('Announcement not found');
      }
      return {
        id: row.id,
        organisationId: row.organisationId,
        dojoId: row.dojoId,
        dojoName: row.dojo?.name ?? null,
        scope: row.dojoId ? 'DOJO' : 'ORGANISATION',
        isPublic: row.isPublic,
        title: row.title,
        body: row.body,
        publishedAt: row.publishedAt.toISOString(),
        expiresAt: row.expiresAt ? row.expiresAt.toISOString() : null,
      };
    });
  }

  async getNotifications(
    session: AuthUserSession,
    query: StudentNotificationsQueryDto,
  ): Promise<StudentNotificationsResponseDto> {
    return this.withStudentContext(session, async (tx) => {
      const where: Prisma.NotificationWhereInput = {
        recipientUserId: session.userId,
      };
      if (query.unreadOnly) {
        where.readAt = null;
      }

      const skip = (query.page - 1) * query.limit;
      const [unreadCount, total, rows] = await Promise.all([
        tx.notification.count({
          where: { recipientUserId: session.userId, readAt: null },
        }),
        tx.notification.count({ where }),
        tx.notification.findMany({
          where,
          include: { dojo: { select: { name: true } } },
          orderBy: { createdAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        unreadCount,
        items: rows.map((row) => ({
          id: row.id,
          organisationId: row.organisationId,
          dojoId: row.dojoId,
          dojoName: row.dojo?.name ?? null,
          title: row.title,
          body: row.body,
          notificationType: row.notificationType,
          referenceType: row.referenceType,
          referenceId: row.referenceId,
          isRead: row.readAt !== null,
          readAt: row.readAt ? row.readAt.toISOString() : null,
          createdAt: row.createdAt.toISOString(),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async markNotificationRead(
    session: AuthUserSession,
    notificationId: string,
  ): Promise<StudentNotificationItemDto> {
    return this.withStudentContext(session, async (tx) => {
      const existing = await tx.notification.findFirst({
        where: { id: notificationId, recipientUserId: session.userId },
        include: { dojo: { select: { name: true } } },
      });
      if (!existing) {
        throw new NotFoundException('Notification not found');
      }

      const updated = existing.readAt
        ? existing
        : await tx.notification.update({
            where: { id: existing.id },
            data: { readAt: new Date() },
            include: { dojo: { select: { name: true } } },
          });

      return {
        id: updated.id,
        organisationId: updated.organisationId,
        dojoId: updated.dojoId,
        dojoName: updated.dojo?.name ?? null,
        title: updated.title,
        body: updated.body,
        notificationType: updated.notificationType,
        referenceType: updated.referenceType,
        referenceId: updated.referenceId,
        isRead: updated.readAt !== null,
        readAt: updated.readAt ? updated.readAt.toISOString() : null,
        createdAt: updated.createdAt.toISOString(),
      };
    });
  }

  async markAllNotificationsRead(session: AuthUserSession): Promise<{ updatedCount: number }> {
    return this.withStudentContext(session, async (tx) => {
      const result = await tx.notification.updateMany({
        where: { recipientUserId: session.userId, readAt: null },
        data: { readAt: new Date() },
      });
      return { updatedCount: result.count };
    });
  }

  private buildQrToken(profile: StudentProfileDto): StudentQrTokenDto {
    const secret = this.getQrSigningSecret();
    const nowSec = Math.floor(Date.now() / 1000);
    const expSec = nowSec + QR_TTL_SECONDS;
    const payload: QrPayload = {
      typ: 'KOMS_QR_ID',
      mid: profile.membershipId,
      uid: profile.userId,
      did: profile.dojoId,
      oid: profile.organisationId,
      num: profile.membershipNumber,
      iat: nowSec,
      exp: expSec,
    };

    const encodedPayload = Buffer.from(JSON.stringify(payload)).toString('base64url');
    const signature = createHmac('sha256', secret).update(encodedPayload).digest('base64url');

    return {
      token: `${encodedPayload}.${signature}`,
      membershipId: profile.membershipId,
      membershipNumber: profile.membershipNumber,
      membershipStatus: profile.membershipStatus,
      fullName: profile.fullName,
      organisationName: profile.organisationName,
      dojoName: profile.dojoName,
      karateStyleName: profile.karateStyleName,
      currentBeltName: profile.currentBeltRank?.name ?? null,
      currentBeltColorHex: profile.currentBeltRank?.colorHex ?? null,
      issuedAtEpochMs: nowSec * 1000,
      expiresAtEpochMs: expSec * 1000,
      ttlSeconds: QR_TTL_SECONDS,
    };
  }

  private buildAttendanceSummary(
    records: Array<{
      status: string;
      session: { sessionDate: Date };
    }>,
  ): StudentAttendanceSummaryDto {
    let presentCount = 0;
    let absentCount = 0;
    let lateCount = 0;
    let excusedCount = 0;
    const monthBuckets = new Map<
      string,
      { present: number; late: number; absent: number; excused: number; total: number }
    >();

    for (const r of records) {
      const month = r.session.sessionDate.toISOString().slice(0, 7);
      const bucket = monthBuckets.get(month) ?? {
        present: 0,
        late: 0,
        absent: 0,
        excused: 0,
        total: 0,
      };
      bucket.total += 1;

      switch (r.status) {
        case 'PRESENT':
          presentCount += 1;
          bucket.present += 1;
          break;
        case 'ABSENT':
          absentCount += 1;
          bucket.absent += 1;
          break;
        case 'LATE':
          lateCount += 1;
          bucket.late += 1;
          break;
        case 'EXCUSED':
          excusedCount += 1;
          bucket.excused += 1;
          break;
      }

      monthBuckets.set(month, bucket);
    }

    const totalSessions = records.length;
    const attended = presentCount + lateCount;
    const attendancePercentage =
      totalSessions > 0 ? Number(((attended / totalSessions) * 100).toFixed(1)) : 0;

    const monthlyBreakdown: StudentMonthlyAttendanceDto[] = Array.from(monthBuckets.entries())
      .sort(([a], [b]) => b.localeCompare(a))
      .map(([month, b]) => ({
        month,
        presentCount: b.present,
        lateCount: b.late,
        absentCount: b.absent,
        excusedCount: b.excused,
        totalCount: b.total,
        attendancePercentage:
          b.total > 0 ? Number((((b.present + b.late) / b.total) * 100).toFixed(1)) : 0,
      }));

    return {
      totalSessions,
      presentCount,
      absentCount,
      lateCount,
      excusedCount,
      attendancePercentage,
      latestAttendanceDate: records[0] ? records[0].session.sessionDate.toISOString().slice(0, 10) : null,
      monthlyBreakdown,
    };
  }
}
