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
import { calculateAgeYears, computeAttendanceStats } from '../common/student-management.helpers';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { PaginatedResponse } from '../public/public.dto';
import {
  DeactivateDeviceTokenDto,
  RegisterDeviceTokenDto,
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
  StudentDeviceTokenDto,
  StudentDojoDto,
  StudentEventRegistrationDto,
  StudentFeeAssessmentDto,
  StudentFeeHistoryItemDto,
  StudentFeeReceiptDto,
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
  StudentTournamentParticipationDto,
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
const IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000;

@Injectable()
export class StudentService {
  constructor(
    private readonly prismaService: PrismaService,
    private readonly configService: ConfigService,
  ) {}

  private toPaise(amountStr: string): number {
    const parsed = Number(amountStr);
    return Number.isFinite(parsed) ? Math.round(parsed * 100) : 0;
  }

  private formatPaise(paise: number): string {
    return (paise / 100).toFixed(2);
  }

  private formatIstDate(date: Date): string {
    return new Date(date.getTime() + IST_OFFSET_MS).toISOString().slice(0, 10);
  }

  private formatIstMonth(date: Date): string {
    return new Date(date.getTime() + IST_OFFSET_MS).toISOString().slice(0, 7);
  }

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
            user: { isActive: true },
          },
          select: { id: true, dojoId: true, organisationId: true, user: { select: { isActive: true } } },
        });
        if (!membership || membership.user?.isActive === false) {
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

      const attStats = computeAttendanceStats(allAttendance);
      const totalAttendanceSessions = attStats.totalSessions;
      const attendancePercentage = attStats.attendancePercentage;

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
              avatarUrl: true,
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
              trainingBatch: { select: { id: true, name: true, scheduleSummary: true } },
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

      const sp = membership.studentProfile;
      const app = membership.application;
      const dob = sp?.dateOfBirth ?? app?.dateOfBirth ?? null;

      return {
        userId: membership.user.id,
        membershipId: membership.id,
        membershipNumber: membership.membershipNumber,
        membershipStatus: membership.status,
        fullName: membership.user.fullName,
        email: membership.user.email,
        phone: membership.user.phone,
        dateOfBirth: dob ? dob.toISOString().slice(0, 10) : null,
        ageYears: calculateAgeYears(dob),
        dateOfJoining: membership.joinedAt.toISOString().slice(0, 10),
        registrationDate: (sp?.registrationDate ?? membership.joinedAt).toISOString().slice(0, 10),
        gender: sp?.gender ?? app?.gender ?? null,
        bloodGroup: sp?.bloodGroup ?? app?.bloodGroup ?? null,
        photoUrl: sp?.photoUrl ?? app?.profilePhotoUrl ?? membership.user.avatarUrl ?? null,
        fatherName: sp?.fatherName ?? app?.fatherName ?? app?.guardianName ?? null,
        motherName: sp?.motherName ?? app?.motherName ?? null,
        primaryWhatsapp: sp?.primaryWhatsapp ?? app?.whatsappNumber ?? membership.user.phone ?? null,
        alternatePhone: sp?.alternatePhone ?? app?.alternateNumber ?? null,
        residentialAddress: sp?.residentialAddress ?? app?.address ?? null,
        branchCode: sp?.branchCode ?? membership.dojo.branchIdentifier ?? membership.dojo.code,
        assignedMasterName: sp?.assignedMaster?.fullName ?? null,
        assignedSeniorName: sp?.assignedSenior?.fullName ?? null,
        danKyuGrade: sp?.danKyuGrade ?? (belt ? `${belt.isDan ? 'Dan' : 'Kyu'} — ${belt.name}` : null),
        previousGradingDate: sp?.previousGradingDate ? sp.previousGradingDate.toISOString().slice(0, 10) : null,
        nextGradingEligibleDate: sp?.nextGradingEligibleDate
          ? sp.nextGradingEligibleDate.toISOString().slice(0, 10)
          : null,
        trainingBatchName: sp?.trainingBatch?.name ?? null,
        trainingBatchSchedule: sp?.trainingBatch?.scheduleSummary ?? null,
        guardianName: app?.guardianName ?? sp?.fatherName ?? null,
        previousExperience: app?.previousExperience ?? null,
        organisationId: membership.dojo.organisation.id,
        organisationName: membership.dojo.organisation.name,
        dojoId: membership.dojo.id,
        dojoName: membership.dojo.name,
        dojoCode: membership.dojo.code,
        dojoLocation: location,
        joinedAt: membership.joinedAt.toISOString(),
        karateStyleName: sp?.karateStyle?.name ?? belt?.karateStyleName ?? null,
        currentBeltRank: belt,
      };
    });
  }

  async updateProfile(
    session: AuthUserSession,
    dto: UpdateStudentProfileDto,
  ): Promise<StudentProfileDto> {
    try {
      await this.withStudentContext(session, async (tx, membershipId, dojoId, orgId) => {
        const updates: Prisma.ProfileUpdateInput = {};
        if (dto.phone !== undefined) {
          updates.phone = dto.phone;
        }
        if (dto.email !== undefined) {
          updates.email = dto.email.toLowerCase();
        }
        const updatedFields: string[] = [...Object.keys(updates)];
        if (Object.keys(updates).length > 0) {
          await tx.profile.update({
            where: { id: session.userId },
            data: updates,
          });
        }
        if (
          dto.primaryWhatsapp !== undefined ||
          dto.alternatePhone !== undefined ||
          dto.residentialAddress !== undefined
        ) {
          const existingSp = await tx.studentProfile.findUnique({ where: { membershipId } });
          if (existingSp) {
            await tx.studentProfile.update({
              where: { membershipId },
              data: {
                ...(dto.primaryWhatsapp !== undefined ? { primaryWhatsapp: dto.primaryWhatsapp } : {}),
                ...(dto.alternatePhone !== undefined ? { alternatePhone: dto.alternatePhone } : {}),
                ...(dto.residentialAddress !== undefined ? { residentialAddress: dto.residentialAddress } : {}),
                updatedByUserId: session.userId,
              },
            });
          } else {
            await tx.studentProfile.create({
              data: {
                organisationId: orgId,
                dojoId,
                membershipId,
                userId: session.userId,
                primaryWhatsapp: dto.primaryWhatsapp ?? null,
                alternatePhone: dto.alternatePhone ?? null,
                residentialAddress: dto.residentialAddress ?? null,
                createdByUserId: session.userId,
                updatedByUserId: session.userId,
              },
            });
          }
          if (dto.primaryWhatsapp !== undefined) updatedFields.push('primaryWhatsapp');
          if (dto.alternatePhone !== undefined) updatedFields.push('alternatePhone');
          if (dto.residentialAddress !== undefined) updatedFields.push('residentialAddress');
        }
        if (updatedFields.length > 0) {
          await tx.auditLog.create({
            data: {
              organisationId: orgId,
              dojoId,
              actorUserId: session.userId,
              actorRole: 'STUDENT',
              action: 'STUDENT_PROFILE_UPDATED',
              entityType: 'profiles',
              entityId: session.userId,
              metadata: {
                membershipId,
                updatedFields,
              },
            },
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

  async getDojo(session: AuthUserSession): Promise<StudentDojoDto> {
    return this.withStudentContext(session, async (tx, _membershipId, dojoId) => {
      const dojo = await tx.dojo.findUnique({
        where: { id: dojoId },
        include: {
          organisation: { select: { id: true, name: true } },
          settings: true,
        },
      });
      if (!dojo) {
        throw new NotFoundException('Assigned dojo not found');
      }
      return {
        dojoId: dojo.id,
        organisationId: dojo.organisation.id,
        organisationName: dojo.organisation.name,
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
    if (query.from && query.to && query.from.slice(0, 10) > query.to.slice(0, 10)) {
      throw new BadRequestException('Invalid date filter: from date must not exceed to date');
    }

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
          this.formatIstMonth(r.session.sessionDate) === query.month,
        );
      }
      if (query.from) {
        const fromStr = query.from.slice(0, 10);
        filtered = filtered.filter(
          (r) => this.formatIstDate(r.session.sessionDate) >= fromStr,
        );
      }
      if (query.to) {
        const toStr = query.to.slice(0, 10);
        filtered = filtered.filter(
          (r) => this.formatIstDate(r.session.sessionDate) <= toStr,
        );
      }

      const total = filtered.length;
      const skip = (query.page - 1) * query.limit;
      const paged = filtered.slice(skip, skip + query.limit).map<StudentAttendanceRecordDto>((r) => ({
        id: r.id,
        sessionId: r.session.id,
        sessionDate: this.formatIstDate(r.session.sessionDate),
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

  async getAttendanceSummary(session: AuthUserSession): Promise<StudentAttendanceSummaryDto> {
    return this.withStudentContext(session, async (tx, membershipId) => {
      const allRecords = await tx.attendanceRecord.findMany({
        where: { membershipId },
        include: { session: { select: { sessionDate: true } } },
        orderBy: [{ session: { sessionDate: 'desc' } }, { recordedAt: 'desc' }],
      });
      return this.buildAttendanceSummary(allRecords);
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

      const totalAssessedPaise = allAssessments.reduce((sum, item) => sum + this.toPaise(item.amountDueInr.toString()), 0);
      const totalPaidPaise = allAssessments.reduce((sum, item) => sum + this.toPaise(item.amountReceivedInr.toString()), 0);
      const totalOutstandingPaise = allAssessments.reduce(
        (sum, item) => sum + this.toPaise(item.outstandingBalanceInr.toString()),
        0,
      );
      const pendingCount = allAssessments.filter(
        (item) => item.status === 'PENDING' || item.status === 'PARTIAL',
      ).length;
      const latestPaid = allAssessments
        .filter((item) => this.toPaise(item.amountReceivedInr.toString()) > 0)
        .sort((a, b) => b.updatedAt.getTime() - a.updatedAt.getTime())[0];

      const todayStr = this.formatIstDate(new Date());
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
          amountDueInr: this.formatPaise(this.toPaise(item.amountDueInr.toString())),
          amountReceivedInr: this.formatPaise(this.toPaise(item.amountReceivedInr.toString())),
          outstandingBalanceInr: this.formatPaise(this.toPaise(item.outstandingBalanceInr.toString())),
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
          totalAssessedInr: this.formatPaise(totalAssessedPaise),
          totalPaidInr: this.formatPaise(totalPaidPaise),
          totalOutstandingInr: this.formatPaise(totalOutstandingPaise),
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

  async getFeeHistory(
    session: AuthUserSession,
    query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentFeeHistoryItemDto>> {
    return this.withStudentContext(session, async (tx, membershipId, dojoId) => {
      const where: Prisma.FeeRecordHistoryWhereInput = {
        dojoId,
        feeAssessment: { membershipId },
      };
      const skip = (query.page - 1) * query.limit;
      const [total, rows] = await Promise.all([
        tx.feeRecordHistory.count({ where }),
        tx.feeRecordHistory.findMany({
          where,
          include: {
            feeAssessment: {
              select: {
                id: true,
                billingPeriod: true,
                feeType: { select: { name: true, code: true } },
              },
            },
            recordedBy: { select: { fullName: true } },
          },
          orderBy: { recordedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((h) => ({
          id: h.id,
          assessmentId: h.feeAssessmentId,
          feeTypeName: h.feeAssessment.feeType.name,
          feeTypeCode: h.feeAssessment.feeType.code,
          billingPeriod: h.feeAssessment.billingPeriod,
          previousStatus: h.previousStatus,
          newStatus: h.newStatus,
          previousAmountReceivedInr:
            h.previousAmountReceivedInr !== null
              ? this.formatPaise(this.toPaise(h.previousAmountReceivedInr.toString()))
              : null,
          newAmountReceivedInr: this.formatPaise(this.toPaise(h.newAmountReceivedInr.toString())),
          deltaReceivedInr: this.formatPaise(this.toPaise(h.deltaReceivedInr.toString())),
          recordedByName: h.recordedBy.fullName,
          reason: h.reason,
          recordedAt: h.recordedAt.toISOString(),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getFeeReceipts(
    session: AuthUserSession,
    query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentFeeReceiptDto>> {
    return this.withStudentContext(session, async (tx, membershipId, dojoId) => {
      const receiptWhere: Prisma.FeeReceiptWhereInput = { dojoId, membershipId };
      const skip = (query.page - 1) * query.limit;
      const [receiptTotal, receiptRows] = await Promise.all([
        tx.feeReceipt.count({ where: receiptWhere }),
        tx.feeReceipt.findMany({
          where: receiptWhere,
          include: {
            feeAssessment: {
              select: { id: true, billingPeriod: true, amountReceivedInr: true, status: true, feeType: { select: { name: true } } },
            },
            issuedBy: { select: { fullName: true } },
            feePayment: { select: { remarks: true } },
          },
          orderBy: { issuedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      if (receiptTotal > 0) {
        return {
          items: receiptRows.map((r) => ({
            receiptId: r.id,
            receiptNumber: r.receiptNumber,
            historyId: r.feePaymentId,
            assessmentId: r.feeAssessmentId,
            feeTypeName: r.feeAssessment.feeType.name,
            billingPeriod: r.feeAssessment.billingPeriod,
            currencyCode: 'INR' as const,
            amountPaidInr: Number(r.amountPaidInr).toFixed(2),
            cumulativePaidInr: Number(r.feeAssessment.amountReceivedInr).toFixed(2),
            balanceAfterInr: Number(r.balanceAfterInr).toFixed(2),
            paymentMethod: r.paymentMethod,
            paymentDate: r.paymentDate.toISOString().slice(0, 10),
            status: r.feeAssessment.status,
            issuedByName: r.issuedBy.fullName,
            notes: r.feePayment.remarks ?? null,
            issuedAt: r.issuedAt.toISOString(),
          })),
          page: query.page,
          limit: query.limit,
          total: receiptTotal,
          hasMore: skip + receiptRows.length < receiptTotal,
        };
      }

      const where: Prisma.FeeRecordHistoryWhereInput = {
        dojoId,
        feeAssessment: { membershipId },
        OR: [{ deltaReceivedInr: { gt: 0 } }, { newStatus: 'WAIVED' }],
      };
      const [total, rows] = await Promise.all([
        tx.feeRecordHistory.count({ where }),
        tx.feeRecordHistory.findMany({
          where,
          include: {
            feeAssessment: {
              select: {
                id: true,
                billingPeriod: true,
                feeType: { select: { name: true } },
              },
            },
            recordedBy: { select: { fullName: true } },
          },
          orderBy: { recordedAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((h) => ({
          receiptNumber: `RCPT-${h.feeAssessmentId.slice(0, 6).toUpperCase()}-${h.id.slice(0, 6).toUpperCase()}`,
          historyId: h.id,
          assessmentId: h.feeAssessmentId,
          feeTypeName: h.feeAssessment.feeType.name,
          billingPeriod: h.feeAssessment.billingPeriod,
          currencyCode: 'INR' as const,
          amountPaidInr: this.formatPaise(this.toPaise(h.deltaReceivedInr.toString())),
          cumulativePaidInr: this.formatPaise(this.toPaise(h.newAmountReceivedInr.toString())),
          status: h.newStatus,
          issuedByName: h.recordedBy.fullName,
          notes: h.reason,
          issuedAt: h.recordedAt.toISOString(),
        })),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getFeeReceiptDetail(session: AuthUserSession, receiptId: string): Promise<StudentFeeReceiptDto> {
    return this.withStudentContext(session, async (tx, membershipId, dojoId) => {
      const r = await tx.feeReceipt.findFirst({
        where: { id: receiptId, membershipId, dojoId },
        include: {
          feeAssessment: {
            select: { billingPeriod: true, amountReceivedInr: true, status: true, feeType: { select: { name: true } } },
          },
          issuedBy: { select: { fullName: true } },
          feePayment: { select: { remarks: true } },
        },
      });
      if (!r) {
        throw new NotFoundException('Receipt not found for your account');
      }
      return {
        receiptId: r.id,
        receiptNumber: r.receiptNumber,
        historyId: r.feePaymentId,
        assessmentId: r.feeAssessmentId,
        feeTypeName: r.feeAssessment.feeType.name,
        billingPeriod: r.feeAssessment.billingPeriod,
        currencyCode: 'INR',
        amountPaidInr: Number(r.amountPaidInr).toFixed(2),
        cumulativePaidInr: Number(r.feeAssessment.amountReceivedInr).toFixed(2),
        balanceAfterInr: Number(r.balanceAfterInr).toFixed(2),
        paymentMethod: r.paymentMethod,
        paymentDate: r.paymentDate.toISOString().slice(0, 10),
        status: r.feeAssessment.status,
        issuedByName: r.issuedBy.fullName,
        notes: r.feePayment.remarks ?? null,
        issuedAt: r.issuedAt.toISOString(),
      };
    });
  }

  async getTournaments(session: AuthUserSession): Promise<StudentTournamentParticipationDto[]> {
    return this.withStudentContext(session, async (tx, membershipId, dojoId) => {
      const rows = await tx.tournamentParticipant.findMany({
        where: { membershipId, dojoId },
        include: {
          category: {
            include: {
              tournament: {
                select: { id: true, title: true, venue: true, tournamentDate: true, status: true },
              },
            },
          },
          scores: { select: { id: true } },
          result: true,
        },
        orderBy: { createdAt: 'desc' },
      });

      return rows.map((row) => ({
        participantId: row.id,
        tournamentId: row.category.tournament.id,
        tournamentTitle: row.category.tournament.title,
        venue: row.category.tournament.venue,
        tournamentDate: row.category.tournament.tournamentDate.toISOString().slice(0, 10),
        tournamentStatus: row.category.tournament.status,
        categoryId: row.categoryId,
        categoryType: row.category.categoryType,
        kobudoEquipment: row.category.kobudoEquipment,
        divisionName: row.category.divisionName,
        seedNumber: row.seedNumber,
        participationStatus: row.status,
        scoresSubmittedCount: row.scores.length,
        result: row.result
          ? {
              judgeCount: row.result.judgeCount,
              droppedLowestScore: Number(row.result.droppedLowestScore).toFixed(2),
              droppedHighestScore: Number(row.result.droppedHighestScore).toFixed(2),
              finalScore: Number(row.result.finalScore).toFixed(2),
              placementRank: row.result.placementRank,
            }
          : null,
      }));
    });
  }

  async getEvents(session: AuthUserSession): Promise<StudentEventRegistrationDto[]> {
    return this.withStudentContext(session, async (tx, membershipId, dojoId) => {
      const rows = await tx.eventRegistration.findMany({
        where: { membershipId, dojoId },
        include: {
          event: {
            select: { id: true, title: true, eventType: true, location: true, startsAt: true, endsAt: true },
          },
        },
        orderBy: { registeredAt: 'desc' },
      });

      return rows.map((r) => ({
        registrationId: r.id,
        eventId: r.event.id,
        title: r.event.title,
        eventType: r.event.eventType,
        location: r.event.location,
        startsAt: r.event.startsAt.toISOString(),
        endsAt: r.event.endsAt.toISOString(),
        status: r.status,
        registeredAt: r.registeredAt.toISOString(),
      }));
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

  async registerDeviceToken(
    session: AuthUserSession,
    dto: RegisterDeviceTokenDto,
  ): Promise<StudentDeviceTokenDto> {
    return this.withStudentContext(session, async (tx) => {
      const now = new Date();
      const existing = await tx.deviceToken.findUnique({
        where: { fcmToken: dto.fcmToken },
      });

      const saved = existing
        ? await tx.deviceToken.update({
            where: { id: existing.id },
            data: {
              userId: session.userId,
              platform: dto.platform,
              isActive: true,
              lastSeenAt: now,
            },
          })
        : await tx.deviceToken.create({
            data: {
              userId: session.userId,
              platform: dto.platform,
              fcmToken: dto.fcmToken,
              isActive: true,
              lastSeenAt: now,
            },
          });

      return {
        id: saved.id,
        platform: saved.platform,
        isActive: saved.isActive,
        lastSeenAt: saved.lastSeenAt.toISOString(),
      };
    });
  }

  async deactivateDeviceToken(
    session: AuthUserSession,
    dto: DeactivateDeviceTokenDto,
  ): Promise<{ deactivatedCount: number }> {
    return this.withStudentContext(session, async (tx) => {
      const result = await tx.deviceToken.updateMany({
        where: { userId: session.userId, fcmToken: dto.fcmToken, isActive: true },
        data: { isActive: false },
      });
      return { deactivatedCount: result.count };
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
    const overall = computeAttendanceStats(records);

    const monthBuckets = new Map<string, Array<{ status: string }>>();
    for (const r of records) {
      const month = this.formatIstMonth(r.session.sessionDate);
      const list = monthBuckets.get(month) ?? [];
      list.push({ status: r.status });
      monthBuckets.set(month, list);
    }

    const monthlyBreakdown: StudentMonthlyAttendanceDto[] = Array.from(monthBuckets.entries())
      .sort(([a], [b]) => b.localeCompare(a))
      .map(([month, recs]) => {
        const stats = computeAttendanceStats(recs);
        return {
          month,
          presentCount: stats.presentCount,
          lateCount: stats.lateCount,
          absentCount: stats.absentCount,
          excusedCount: stats.excusedCount,
          totalCount: stats.totalSessions,
          attendancePercentage: stats.attendancePercentage,
        };
      });

    return {
      totalSessions: overall.totalSessions,
      presentCount: overall.presentCount,
      absentCount: overall.absentCount,
      lateCount: overall.lateCount,
      excusedCount: overall.excusedCount,
      attendancePercentage: overall.attendancePercentage,
      latestAttendanceDate: records[0] ? this.formatIstDate(records[0].session.sessionDate) : null,
      monthlyBreakdown,
    };
  }
}
