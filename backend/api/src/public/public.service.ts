import {
  BadRequestException,
  ConflictException,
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
  CreatePublicMasterApplicationDto,
  CreatePublicStudentApplicationDto,
  CreateTransferRequestDto,
  DojoQueryDto,
  MasterApplicationAcknowledgement,
  PaginatedResponse,
  PublicAnnouncementItem,
  PublicCategorySummary,
  PublicDojoDetail,
  PublicDojoMasterSummary,
  PublicDojoSummary,
  PublicEventItem,
  PublicEventQueryDto,
  PublicGalleryItem,
  PublicHomeResponse,
  PublicKarateStyleSummary,
  PublicPaginationQueryDto,
  PublicTournamentItem,
  PublicTournamentQueryDto,
  StudentApplicationAcknowledgement,
} from './public.dto';

@Injectable()
export class PublicService {
  constructor(private readonly prismaService: PrismaService) {}

  private ensureDatabaseConfigured(): void {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }
  }

  async getHome(): Promise<PublicHomeResponse> {
    this.ensureDatabaseConfigured();
    const now = new Date();
    const todayDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const [organisations, dojos, events, tournaments, announcements] = await Promise.all([
        tx.organisation.findMany({
          where: { isActive: true },
          include: {
            karateStyles: {
              where: { isActive: true },
              orderBy: { name: 'asc' },
            },
          },
          orderBy: { name: 'asc' },
        }),
        tx.dojo.findMany({
          where: {
            isActive: true,
            isPublic: true,
            approvalStatus: { in: ['APPROVED', 'PENDING'] },
            organisation: { isActive: true },
          },
          include: {
            organisation: {
              select: {
                id: true,
                name: true,
                karateStyles: {
                  where: { isActive: true },
                  orderBy: { name: 'asc' },
                },
              },
            },
            roleAssignments: {
              where: { isActive: true, role: { code: RoleCode.MASTER } },
              select: { user: { select: { fullName: true } } },
              orderBy: { assignedAt: 'asc' as const },
              take: 1,
            },
            instructors: {
              where: { status: 'ACTIVE', isPrimary: true },
              select: { fullName: true, beltRank: true, experienceYears: true },
              take: 1,
            },
          },
          orderBy: { createdAt: 'desc' },
          take: 10,
        }),
        tx.event.findMany({
          where: { isPublic: true, status: 'PUBLISHED', endsAt: { gte: now } },
          include: { dojo: { select: { name: true } } },
          orderBy: { startsAt: 'asc' },
          take: 5,
        }),
        tx.tournament.findMany({
          where: { isPublic: true, tournamentDate: { gte: todayDate } },
          include: {
            hostDojo: { select: { name: true } },
            categories: { orderBy: { divisionName: 'asc' } },
          },
          orderBy: { tournamentDate: 'asc' },
          take: 5,
        }),
        tx.announcement.findMany({
          where: {
            isPublic: true,
            status: 'PUBLISHED',
            publishedAt: { lte: now },
            AND: [
              { OR: [{ scheduledAt: null }, { scheduledAt: { lte: now } }] },
              { OR: [{ expiresAt: null }, { expiresAt: { gt: now } }] },
            ],
          },
          include: { dojo: { select: { name: true } } },
          orderBy: { publishedAt: 'desc' },
          take: 5,
        }),
      ]);

      return {
        organisations: organisations.map((org) => ({
          id: org.id,
          name: org.name,
          slug: org.slug,
          karateStyles: org.karateStyles.map(this.mapKarateStyle),
        })),
        featuredDojos: dojos.map((dojo) => this.mapDojoSummary(dojo)),
        upcomingEvents: events.map((event) => this.mapEvent(event)),
        upcomingTournaments: tournaments.map((tournament) => this.mapTournament(tournament)),
        announcements: announcements.map((announcement) => this.mapAnnouncement(announcement)),
      };
    });
  }

  async getPublishedCms() {
    this.ensureDatabaseConfigured();
    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const pages = await tx.publicContentPage.findMany({
        where: {
          status: 'PUBLISHED',
          organisation: { isActive: true },
        },
        include: {
          sections: {
            where: { isVisible: true },
            orderBy: { sortOrder: 'asc' },
          },
        },
        orderBy: { pageKey: 'asc' },
      });
      return {
        pages: pages.map((p) => {
          // Always serve publishedConfig snapshot when present so uncommitted drafts never leak live.
          const pub = (p.publishedConfig ?? {}) as {
            title?: string;
            subtitle?: string | null;
            config?: Record<string, unknown>;
            sections?: Array<{
              sectionKey: string;
              sectionType: string;
              title?: string | null;
              sortOrder: number;
              isVisible?: boolean;
              config: Record<string, unknown>;
            }>;
          };
          const pubSections = Array.isArray(pub.sections)
            ? pub.sections
                .filter((s) => s.isVisible !== false)
                .sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0))
            : p.sections.map((s) => ({
                sectionKey: s.sectionKey,
                sectionType: s.sectionType,
                title: s.title,
                sortOrder: s.sortOrder,
                config: s.config,
              }));
          return {
            pageKey: p.pageKey,
            title: pub.title ?? p.title,
            subtitle: pub.subtitle !== undefined ? pub.subtitle : p.subtitle,
            version: p.version,
            config: pub.config ?? pub,
            publishedAt: p.publishedAt?.toISOString() ?? null,
            sections: pubSections.map((s) => ({
              sectionKey: s.sectionKey,
              sectionType: s.sectionType,
              title: s.title ?? null,
              sortOrder: s.sortOrder,
              config: s.config,
            })),
          };
        }),
      };
    });
  }

  async listDojos(query: DojoQueryDto): Promise<PaginatedResponse<PublicDojoSummary>> {
    this.ensureDatabaseConfigured();

    const where: Prisma.DojoWhereInput = {
      isActive: true,
      isPublic: true,
      approvalStatus: { in: ['APPROVED', 'PENDING'] },
      organisation: { isActive: true },
    };

    if (query.city) {
      where.city = { equals: query.city, mode: 'insensitive' };
    }
    if (query.area) {
      where.area = { contains: query.area, mode: 'insensitive' };
    }
    if (query.state) {
      where.state = { equals: query.state, mode: 'insensitive' };
    }
    if (query.style) {
      where.organisation = {
        isActive: true,
        karateStyles: {
          some: {
            isActive: true,
            OR: [
              { code: { equals: query.style, mode: 'insensitive' } },
              { name: { contains: query.style, mode: 'insensitive' } },
            ],
          },
        },
      };
    }
    if (query.q) {
      where.OR = [
        { name: { contains: query.q, mode: 'insensitive' } },
        { code: { contains: query.q, mode: 'insensitive' } },
        { area: { contains: query.q, mode: 'insensitive' } },
        { pinCode: { contains: query.q, mode: 'insensitive' } },
        { city: { contains: query.q, mode: 'insensitive' } },
        { district: { contains: query.q, mode: 'insensitive' } },
        { state: { contains: query.q, mode: 'insensitive' } },
      ];
    }

    const skip = (query.page - 1) * query.limit;
    const hasCoords =
      typeof query.lat === 'number' &&
      Number.isFinite(query.lat) &&
      typeof query.lng === 'number' &&
      Number.isFinite(query.lng);
    const sortByNearest = query.sort === 'nearest' && hasCoords;
    const orderBy: Prisma.DojoOrderByWithRelationInput =
      query.sort === 'newest' ? { createdAt: 'desc' } : { name: 'asc' };

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const includeDojo = {
        organisation: {
          select: {
            id: true,
            name: true,
            karateStyles: {
              where: { isActive: true },
              orderBy: { name: 'asc' as const },
            },
          },
        },
        roleAssignments: {
          where: { isActive: true, role: { code: RoleCode.MASTER } },
          select: {
            user: { select: { fullName: true } },
          },
          orderBy: { assignedAt: 'asc' as const },
          take: 1,
        },
        instructors: {
          where: { status: 'ACTIVE', isPrimary: true },
          select: { fullName: true, beltRank: true, experienceYears: true },
          take: 1,
        },
      };

      if (sortByNearest) {
        const allRows = await tx.dojo.findMany({
          where,
          include: includeDojo,
          orderBy: { name: 'asc' },
        });
        const withDistance = allRows
          .map((dojo) => {
            const distanceKm =
              dojo.latitude != null && dojo.longitude != null
                ? this.haversineKm(query.lat!, query.lng!, dojo.latitude, dojo.longitude)
                : null;
            return { dojo, distanceKm };
          })
          .sort((a, b) => {
            if (a.distanceKm != null && b.distanceKm != null) {
              return a.distanceKm - b.distanceKm;
            }
            if (a.distanceKm != null) return -1;
            if (b.distanceKm != null) return 1;
            return a.dojo.name.localeCompare(b.dojo.name);
          });

        const total = withDistance.length;
        const paged = withDistance.slice(skip, skip + query.limit);
        return {
          items: paged.map(({ dojo, distanceKm }) => this.mapDojoSummary(dojo, distanceKm)),
          page: query.page,
          limit: query.limit,
          total,
          hasMore: skip + paged.length < total,
        };
      }

      const [total, rows] = await Promise.all([
        tx.dojo.count({ where }),
        tx.dojo.findMany({
          where,
          include: includeDojo,
          orderBy,
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((dojo) => {
          const distanceKm =
            hasCoords && dojo.latitude != null && dojo.longitude != null
              ? this.haversineKm(query.lat!, query.lng!, dojo.latitude, dojo.longitude)
              : null;
          return this.mapDojoSummary(dojo, distanceKm);
        }),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getDojoDetail(dojoId: string): Promise<PublicDojoDetail> {
    this.ensureDatabaseConfigured();
    const now = new Date();

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const dojo = await tx.dojo.findFirst({
        where: { id: dojoId, isActive: true, organisation: { isActive: true } },
        include: {
          organisation: {
            select: {
              id: true,
              name: true,
              karateStyles: {
                where: { isActive: true },
                orderBy: { name: 'asc' },
              },
            },
          },
          roleAssignments: {
            where: { isActive: true, role: { code: RoleCode.MASTER } },
            select: {
              user: {
                select: {
                  id: true,
                  fullName: true,
                  avatarUrl: true,
                  age: true,
                  professionalWork: true,
                },
              },
            },
            orderBy: { assignedAt: 'asc' },
            take: 1,
          },
          instructors: {
            where: { status: 'ACTIVE' },
            orderBy: [{ isPrimary: 'desc' }, { createdAt: 'asc' }],
          },
          events: {
            where: { isPublic: true, endsAt: { gte: now } },
            include: { dojo: { select: { name: true } } },
            orderBy: { startsAt: 'asc' },
            take: 10,
          },
        },
      });

      if (!dojo) {
        throw new NotFoundException('Dojo not found or is not publicly active');
      }

      const masterUser = dojo.roleAssignments?.[0]?.user ?? null;
      let master: PublicDojoMasterSummary | null = null;
      if (masterUser) {
        const masterAuth = await tx.masterAuthorisation.findFirst({
          where: { organisationId: dojo.organisationId, userId: masterUser.id },
          select: {
            qualification: true,
            experienceYears: true,
            trainedUnder: true,
            achievements: true,
            age: true,
            professionalWork: true,
            profileImageUrl: true,
          },
        });
        master = {
          fullName: masterUser.fullName,
          rank: masterAuth?.qualification ?? null,
          experienceYears: masterAuth?.experienceYears ?? null,
          trainedUnder: masterAuth?.trainedUnder ?? null,
          achievements: masterAuth?.achievements ?? null,
          age: masterAuth?.age ?? masterUser.age ?? null,
          professionalWork: masterAuth?.professionalWork ?? masterUser.professionalWork ?? null,
          avatarUrl: masterAuth?.profileImageUrl ?? masterUser.avatarUrl ?? null,
        };
      }

      return {
        ...this.mapDojoSummary(dojo, null),
        contactNumber: dojo.contactNumber ?? null,
        email: dojo.email ?? null,
        master,
        instructors: (dojo.instructors ?? []).map((inst) => ({
          id: inst.id,
          fullName: inst.fullName,
          beltRank: inst.beltRank ?? null,
          experienceYears: inst.experienceYears ?? null,
          profileImageUrl: inst.profileImageUrl ?? null,
          isPrimary: inst.isPrimary,
          status: inst.status,
        })),
        upcomingEvents: dojo.events.map((event) => this.mapEvent(event)),
      };
    });
  }

  async listGallery(query: PublicPaginationQueryDto): Promise<PaginatedResponse<PublicGalleryItem>> {
    this.ensureDatabaseConfigured();
    const skip = (query.page - 1) * query.limit;
    const where: Prisma.MediaObjectWhereInput = {
      visibility: 'PUBLIC',
      organisation: { isActive: true },
    };
    const supabaseUrl = (process.env.SUPABASE_URL ?? '').replace(/\/+$/, '');

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const [total, rows] = await Promise.all([
        tx.mediaObject.count({ where }),
        tx.mediaObject.findMany({
          where,
          include: { dojo: { select: { name: true } } },
          orderBy: { createdAt: 'desc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((item) => {
          const imageUrl = item.objectPath.startsWith('http')
            ? item.objectPath
            : supabaseUrl
              ? `${supabaseUrl}/storage/v1/object/public/${item.bucketName}/${item.objectPath.replace(/^\/+/, '')}`
              : item.objectPath;
          const fileName = item.objectPath.split('/').pop() || 'KOMS Gallery';
          return {
            id: item.id,
            organisationId: item.organisationId,
            dojoId: item.dojoId,
            dojoName: item.dojo?.name ?? null,
            title: fileName.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' '),
            imageUrl,
            mimeType: item.mimeType,
            createdAt: item.createdAt.toISOString(),
          };
        }),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async listEvents(query: PublicEventQueryDto): Promise<PaginatedResponse<PublicEventItem>> {
    this.ensureDatabaseConfigured();
    const now = new Date();

    const where: Prisma.EventWhereInput = {
      isPublic: true,
    };
    if (query.dojoId) {
      where.dojoId = query.dojoId;
    }
    if (query.timeframe === 'upcoming') {
      where.endsAt = { gte: now };
    } else if (query.timeframe === 'past') {
      where.endsAt = { lt: now };
    }

    const skip = (query.page - 1) * query.limit;
    const orderBy: Prisma.EventOrderByWithRelationInput =
      query.timeframe === 'past' ? { startsAt: 'desc' } : { startsAt: 'asc' };

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const [total, rows] = await Promise.all([
        tx.event.count({ where }),
        tx.event.findMany({
          where,
          include: { dojo: { select: { name: true } } },
          orderBy,
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((event) => this.mapEvent(event)),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getEventDetail(eventId: string): Promise<PublicEventItem> {
    this.ensureDatabaseConfigured();

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const event = await tx.event.findFirst({
        where: { id: eventId, isPublic: true },
        include: { dojo: { select: { name: true } } },
      });

      if (!event) {
        throw new NotFoundException('Public event not found');
      }

      return this.mapEvent(event);
    });
  }

  async listTournaments(
    query: PublicTournamentQueryDto,
  ): Promise<PaginatedResponse<PublicTournamentItem>> {
    this.ensureDatabaseConfigured();
    const now = new Date();
    const todayDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));

    const where: Prisma.TournamentWhereInput = {
      isPublic: true,
    };
    if (query.dojoId) {
      where.hostDojoId = query.dojoId;
    }
    if (query.timeframe === 'upcoming') {
      where.tournamentDate = { gte: todayDate };
    } else if (query.timeframe === 'past') {
      where.tournamentDate = { lt: todayDate };
    }

    const skip = (query.page - 1) * query.limit;
    const orderBy: Prisma.TournamentOrderByWithRelationInput =
      query.timeframe === 'past' ? { tournamentDate: 'desc' } : { tournamentDate: 'asc' };

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const [total, rows] = await Promise.all([
        tx.tournament.count({ where }),
        tx.tournament.findMany({
          where,
          include: {
            hostDojo: { select: { name: true } },
            categories: { orderBy: { divisionName: 'asc' } },
          },
          orderBy,
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((tournament) => this.mapTournament(tournament)),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async getTournamentDetail(tournamentId: string): Promise<PublicTournamentItem> {
    this.ensureDatabaseConfigured();

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const tournament = await tx.tournament.findFirst({
        where: { id: tournamentId, isPublic: true },
        include: {
          hostDojo: { select: { name: true } },
          categories: { orderBy: { divisionName: 'asc' } },
        },
      });

      if (!tournament) {
        throw new NotFoundException('Public tournament not found');
      }

      return this.mapTournament(tournament);
    });
  }

  async submitStudentApplication(
    dto: CreatePublicStudentApplicationDto,
  ): Promise<StudentApplicationAcknowledgement> {
    this.ensureDatabaseConfigured();

    let parsedDob: Date | undefined;
    if (dto.dateOfBirth) {
      parsedDob = new Date(`${dto.dateOfBirth}T00:00:00.000Z`);
      if (Number.isNaN(parsedDob.getTime())) {
        throw new BadRequestException('Invalid date of birth');
      }
      const now = new Date();
      if (parsedDob > now) {
        throw new BadRequestException('Date of birth cannot be in the future');
      }
      const age = this.calculateAge(parsedDob, now);
      if (age < 18 && !dto.guardianName) {
        throw new BadRequestException('Parent or guardian name is required for applicants under 18');
      }
    }

    try {
      return await this.prismaService.withIdentityContext(
        { portalRole: PortalRole.PUBLIC },
        async (tx) => {
          const dojo = await tx.dojo.findFirst({
            where: { id: dto.dojoId, isActive: true, organisation: { isActive: true } },
            select: { id: true, name: true, organisationId: true },
          });

          if (!dojo) {
            throw new NotFoundException('Selected dojo was not found or is inactive');
          }

          const created = await tx.studentApplication.create({
            data: {
              organisationId: dojo.organisationId,
              dojoId: dojo.id,
              applicantUserId: null,
              applicantName: dto.applicantName,
              applicantEmail: dto.applicantEmail.toLowerCase(),
              applicantPhone: dto.applicantPhone,
              dateOfBirth: parsedDob ?? null,
              gender: dto.gender ?? null,
              bloodGroup: dto.bloodGroup ?? null,
              fatherName: dto.fatherName ?? null,
              motherName: dto.motherName ?? null,
              whatsappNumber: dto.whatsappNumber ?? null,
              alternateNumber: dto.alternateNumber ?? null,
              address: dto.address ?? null,
              profilePhotoUrl: dto.profilePhotoUrl ?? null,
              isTransferRequest: false,
              guardianName: dto.guardianName ?? null,
              previousExperience: dto.previousExperience ?? null,
              status: 'PENDING',
              reviewedByMasterId: null,
              reviewedAt: null,
            },
          });

          const referenceCode = `KOMS-APP-${created.id.slice(0, 8).toUpperCase()}`;

          return {
            applicationId: created.id,
            referenceCode,
            organisationId: created.organisationId,
            dojoId: created.dojoId,
            dojoName: dojo.name,
            applicantName: created.applicantName,
            applicantEmail: created.applicantEmail,
            status: 'PENDING',
            submittedAt: created.submittedAt.toISOString(),
            message:
              'Application submitted and pending Dojo Master review. Membership activates only after approval.',
          };
        },
      );
    } catch (error) {
      if (error instanceof Prisma.PrismaClientKnownRequestError && error.code === 'P2002') {
        throw new ConflictException(
          'An active application with this email already exists for the selected dojo.',
        );
      }
      throw error;
    }
  }

  async listCategories(): Promise<PublicCategorySummary[]> {
    this.ensureDatabaseConfigured();
    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const cats = await tx.publicCategory.findMany({
        where: { status: 'PUBLISHED', organisation: { isActive: true } },
        orderBy: [{ displayOrder: 'asc' }, { name: 'asc' }],
      });
      return cats.map((c) => ({
        id: c.id,
        name: c.name,
        code: c.code,
        description: c.description,
        imageUrl: c.imageUrl,
        displayOrder: c.displayOrder,
      }));
    });
  }

  async listStyles(): Promise<PublicKarateStyleSummary[]> {
    this.ensureDatabaseConfigured();
    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const styles = await tx.karateStyle.findMany({
        where: { isActive: true, status: 'PUBLISHED', organisation: { isActive: true } },
        orderBy: [{ displayOrder: 'asc' }, { name: 'asc' }],
      });
      return styles.map(this.mapKarateStyle);
    });
  }

  async listAnnouncements(query: PublicPaginationQueryDto): Promise<PaginatedResponse<PublicAnnouncementItem>> {
    this.ensureDatabaseConfigured();
    const now = new Date();
    const skip = (query.page - 1) * query.limit;
    const where: Prisma.AnnouncementWhereInput = {
      isPublic: true,
      status: 'PUBLISHED',
      publishedAt: { lte: now },
      AND: [
        { OR: [{ scheduledAt: null }, { scheduledAt: { lte: now } }] },
        { OR: [{ expiresAt: null }, { expiresAt: { gt: now } }] },
      ],
    };

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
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
        items: rows.map((a) => this.mapAnnouncement(a)),
        page: query.page,
        limit: query.limit,
        total,
        hasMore: skip + rows.length < total,
      };
    });
  }

  async submitTransferRequest(
    session: AuthUserSession,
    dto: CreateTransferRequestDto,
  ): Promise<StudentApplicationAcknowledgement> {
    this.ensureDatabaseConfigured();
    return this.prismaService.withIdentityContext(
      { userId: session.userId, portalRole: session.portalRole },
      async (tx) => {
        const dojo = await tx.dojo.findFirst({
          where: { id: dto.targetDojoId, isActive: true, approvalStatus: 'APPROVED', organisation: { isActive: true } },
          select: { id: true, name: true, organisationId: true },
        });
        if (!dojo) {
          throw new NotFoundException('Target dojo not found or not approved for transfers');
        }
        if (session.dojoId === dojo.id) {
          throw new BadRequestException('You are already assigned to this dojo');
        }

        const existingPending = await tx.studentApplication.findFirst({
          where: { dojoId: dojo.id, applicantUserId: session.userId, status: 'PENDING' },
          select: { id: true },
        });
        if (existingPending) {
          throw new ConflictException('You already have a pending transfer request for this dojo');
        }

        const created = await tx.studentApplication.create({
          data: {
            organisationId: dojo.organisationId,
            dojoId: dojo.id,
            applicantUserId: session.userId,
            applicantName: session.fullName,
            applicantEmail: session.email,
            applicantPhone: session.phone ?? '',
            previousExperience: dto.reason ?? 'Existing student dojo transfer request',
            isTransferRequest: true,
            status: 'PENDING',
          },
        });

        const referenceCode = `KOMS-TRF-${created.id.slice(0, 8).toUpperCase()}`;
        return {
          applicationId: created.id,
          referenceCode,
          organisationId: created.organisationId,
          dojoId: created.dojoId,
          dojoName: dojo.name,
          applicantName: created.applicantName,
          applicantEmail: created.applicantEmail,
          status: 'PENDING',
          submittedAt: created.submittedAt.toISOString(),
          message:
            'Transfer request submitted to the destination Dojo Master. Your existing student identity and history are preserved.',
        };
      },
    );
  }

  private calculateAge(dob: Date, reference: Date): number {
    let age = reference.getUTCFullYear() - dob.getUTCFullYear();
    const monthDiff = reference.getUTCMonth() - dob.getUTCMonth();
    if (monthDiff < 0 || (monthDiff === 0 && reference.getUTCDate() < dob.getUTCDate())) {
      age -= 1;
    }
    return age;
  }

  private mapKarateStyle = (style: {
    id: string;
    categoryId?: string | null;
    name: string;
    code: string;
    description: string | null;
    imageUrl?: string | null;
    features?: Prisma.JsonValue;
    displayOrder?: number;
  }): PublicKarateStyleSummary => ({
    id: style.id,
    categoryId: style.categoryId ?? null,
    name: style.name,
    code: style.code,
    description: style.description,
    imageUrl: style.imageUrl ?? null,
    features: Array.isArray(style.features)
      ? style.features.filter((f): f is string => typeof f === 'string')
      : [],
    displayOrder: style.displayOrder ?? 0,
  });

  private haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
    const toRad = (deg: number) => (deg * Math.PI) / 180;
    const earthRadiusKm = 6371;
    const dLat = toRad(lat2 - lat1);
    const dLon = toRad(lon2 - lon1);
    const a =
      Math.sin(dLat / 2) * Math.sin(dLat / 2) +
      Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
    const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    return Math.round(earthRadiusKm * c * 10) / 10;
  }

  private mapDojoSummary(
    dojo: {
      id: string;
      organisationId: string;
      name: string;
      code: string;
      address: string | null;
      area?: string | null;
      city: string | null;
      district?: string | null;
      state: string | null;
      pinCode?: string | null;
      country: string;
      latitude?: number | null;
      longitude?: number | null;
      coverImageUrl?: string | null;
      logoUrl?: string | null;
      description?: string | null;
      categoryId?: string | null;
      styleNames?: Prisma.JsonValue;
      socialLinks?: Prisma.JsonValue;
      trainingInfo?: string | null;
      entryFeeInr?: Prisma.Decimal | number | null;
      monthlyFeeInr?: Prisma.Decimal | number | null;
      approvalStatus?: string;
      googleMapsUrl?: string | null;
      classDays?: Prisma.JsonValue;
      contactNumber?: string | null;
      roleAssignments?: Array<{ user: { fullName: string } }>;
      instructors?: Array<{ fullName: string; beltRank: string | null; experienceYears: number | null }>;
      organisation: {
        id: string;
        name: string;
        karateStyles: Array<{ id: string; name: string; code: string; description: string | null }>;
      };
    },
    distanceKm: number | null = null,
  ): PublicDojoSummary {
    const primaryInstructor = dojo.instructors?.[0];
    const classDaysList = Array.isArray(dojo.classDays)
      ? dojo.classDays.filter((d): d is string => typeof d === 'string')
      : [];
    return {
      id: dojo.id,
      organisationId: dojo.organisationId,
      organisationName: dojo.organisation.name,
      name: dojo.name,
      code: dojo.code,
      address: dojo.address,
      area: dojo.area ?? null,
      city: dojo.city,
      district: dojo.district ?? null,
      state: dojo.state,
      pinCode: dojo.pinCode ?? null,
      country: dojo.country,
      latitude: dojo.latitude ?? null,
      longitude: dojo.longitude ?? null,
      distanceKm,
      coverImageUrl: dojo.coverImageUrl ?? null,
      logoUrl: dojo.logoUrl ?? null,
      description: dojo.description ?? null,
      categoryId: dojo.categoryId ?? null,
      styleNames: Array.isArray(dojo.styleNames)
        ? dojo.styleNames.filter((s): s is string => typeof s === 'string')
        : [],
      socialLinks:
        dojo.socialLinks && typeof dojo.socialLinks === 'object' && !Array.isArray(dojo.socialLinks)
          ? (dojo.socialLinks as Record<string, string>)
          : {},
      trainingInfo: dojo.trainingInfo ?? null,
      entryFeeInr: dojo.entryFeeInr != null ? Number(dojo.entryFeeInr) : null,
      monthlyFeeInr: dojo.monthlyFeeInr != null ? Number(dojo.monthlyFeeInr) : null,
      masterName: primaryInstructor?.fullName ?? dojo.roleAssignments?.[0]?.user?.fullName ?? null,
      masterBeltRank: primaryInstructor?.beltRank ?? null,
      masterExperienceYears: primaryInstructor?.experienceYears ?? null,
      approvalStatus: dojo.approvalStatus ?? 'APPROVED',
      googleMapsUrl: dojo.googleMapsUrl ?? null,
      classDays: classDaysList,
      contactNumber: dojo.contactNumber ?? null,
      karateStyles: dojo.organisation.karateStyles.map(this.mapKarateStyle),
    };
  }

  private mapEvent(event: {
    id: string;
    organisationId: string;
    dojoId: string | null;
    dojo: { name: string } | null;
    title: string;
    description: string | null;
    eventType: string;
    location: string | null;
    startsAt: Date;
    endsAt: Date;
    maxParticipants: number | null;
    bannerUrl?: string | null;
    registrationInfo?: string | null;
    contactInfo?: string | null;
  }): PublicEventItem {
    return {
      id: event.id,
      organisationId: event.organisationId,
      dojoId: event.dojoId,
      dojoName: event.dojo?.name ?? null,
      title: event.title,
      description: event.description,
      eventType: event.eventType,
      location: event.location,
      startsAt: event.startsAt.toISOString(),
      endsAt: event.endsAt.toISOString(),
      maxParticipants: event.maxParticipants,
      bannerUrl: event.bannerUrl ?? null,
      registrationInfo: event.registrationInfo ?? null,
      contactInfo: event.contactInfo ?? null,
    };
  }

  private mapTournament(tournament: {
    id: string;
    organisationId: string;
    hostDojoId: string | null;
    hostDojo: { name: string } | null;
    title: string;
    description: string | null;
    venue: string | null;
    tournamentDate: Date;
    status: string;
    categories: Array<{
      id: string;
      categoryType: string;
      kobudoEquipment: string | null;
      divisionName: string;
      ageGroup: string | null;
      beltGroup: string | null;
    }>;
  }): PublicTournamentItem {
    return {
      id: tournament.id,
      organisationId: tournament.organisationId,
      hostDojoId: tournament.hostDojoId,
      hostDojoName: tournament.hostDojo?.name ?? null,
      title: tournament.title,
      description: tournament.description,
      venue: tournament.venue,
      tournamentDate: tournament.tournamentDate.toISOString().slice(0, 10),
      status: tournament.status,
      categories: tournament.categories.map((cat) => ({
        id: cat.id,
        categoryType: cat.categoryType,
        kobudoEquipment: cat.kobudoEquipment,
        divisionName: cat.divisionName,
        ageGroup: cat.ageGroup,
        beltGroup: cat.beltGroup,
      })),
    };
  }

  private mapAnnouncement(announcement: {
    id: string;
    organisationId: string;
    dojoId: string | null;
    dojo: { name: string } | null;
    title: string;
    shortDescription?: string | null;
    body: string;
    coverImageUrl?: string | null;
    publishedAt: Date;
    expiresAt: Date | null;
  }): PublicAnnouncementItem {
    return {
      id: announcement.id,
      organisationId: announcement.organisationId,
      dojoId: announcement.dojoId,
      dojoName: announcement.dojo?.name ?? null,
      title: announcement.title,
      shortDescription: announcement.shortDescription ?? null,
      body: announcement.body,
      coverImageUrl: announcement.coverImageUrl ?? null,
      publishedAt: announcement.publishedAt.toISOString(),
      expiresAt: announcement.expiresAt ? announcement.expiresAt.toISOString() : null,
    };
  }

  async submitMasterApplication(
    dto: CreatePublicMasterApplicationDto,
  ): Promise<MasterApplicationAcknowledgement> {
    this.ensureDatabaseConfigured();
    const email = dto.email.trim().toLowerCase();
    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const org = await tx.organisation.findFirst({
        where: { isActive: true },
        orderBy: { createdAt: 'asc' },
      });
      if (!org) {
        throw new NotFoundException('Active organisation not configured');
      }

      const existingProfile = await tx.profile.findUnique({ where: { email } });
      if (existingProfile) {
        const existingAuth = await tx.masterAuthorisation.findUnique({
          where: { organisationId_userId: { organisationId: org.id, userId: existingProfile.id } },
        });
        if (existingAuth) {
          throw new ConflictException(
            `A Master application (${existingAuth.applicationCode ?? existingAuth.id}) already exists with status ${existingAuth.status}.`,
          );
        }
      }

      const userId = existingProfile?.id ?? crypto.randomUUID();
      if (!existingProfile) {
        await tx.profile.create({
          data: {
            id: userId,
            fullName: dto.fullName.trim(),
            email,
            phone: dto.phone.trim(),
            avatarUrl: dto.profilePhotoUrl?.trim() || null,
            mustChangePassword: true,
            isActive: false, // Never active or privileged until Grand Master approves
          },
        });
      }

      const count = await tx.masterAuthorisation.count({ where: { organisationId: org.id } });
      const applicationCode = `APP-MASTER-${String(count + 1).padStart(6, '0')}`;

      const auth = await tx.masterAuthorisation.create({
        data: {
          organisationId: org.id,
          userId,
          applicationCode,
          status: 'PENDING',
          qualification: dto.qualification?.trim() || null,
          experienceYears: dto.experienceYears ?? null,
          profileImageUrl: dto.profilePhotoUrl?.trim() || null,
          address: dto.address?.trim() || null,
          categoryId: dto.categoryId ?? null,
          categoryName: dto.categoryName?.trim() || null,
          styleId: dto.styleId ?? null,
          styleName: dto.styleName?.trim() || null,
          dojoName: dto.dojoName.trim(),
          dojoLogoUrl: dto.dojoLogoUrl?.trim() || null,
          dojoAddress: dto.dojoAddress.trim(),
          dojoDescription: dto.dojoDescription?.trim() || null,
          supportingDocs: dto.supportingDocs ?? [],
          emailVerified: false,
          phoneVerified: false,
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: org.id,
          authorisationId: auth.id,
          previousStatus: null,
          newStatus: 'PENDING',
          remarks: 'New Dojo Master application submitted',
        },
      });

      const gmAssignments = await tx.userRoleAssignment.findMany({
        where: { organisationId: org.id, isActive: true, revokedAt: null, role: { code: RoleCode.GRAND_MASTER } },
        select: { userId: true },
      });
      for (const gm of gmAssignments) {
        const notif = await tx.notification.create({
          data: {
            organisationId: org.id,
            recipientUserId: gm.userId,
            title: 'New Dojo Master Application',
            body: `${dto.fullName.trim()} applied for ${dto.dojoName.trim()} (${applicationCode}).`,
            notificationType: 'MASTER_APPLICATION',
            referenceType: 'MASTER_AUTHORISATION',
            referenceId: auth.id,
          },
        });
        await tx.notificationOutbox.create({
          data: {
            organisationId: org.id,
            notificationId: notif.id,
            status: 'PENDING',
            payload: { title: notif.title, body: notif.body, authorisationId: auth.id },
          },
        });
      }

      return {
        authorisationId: auth.id,
        applicationCode,
        applicantName: dto.fullName.trim(),
        applicantEmail: email,
        dojoName: dto.dojoName.trim(),
        status: 'PENDING',
        submittedAt: auth.createdAt.toISOString(),
        message: 'Dojo Master application submitted as PENDING for Grand Master review.',
      };
    });
  }

  async resubmitMasterApplication(
    applicationCode: string,
    dto: CreatePublicMasterApplicationDto,
  ): Promise<MasterApplicationAcknowledgement> {
    this.ensureDatabaseConfigured();
    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const auth = await tx.masterAuthorisation.findFirst({
        where: {
          OR: [{ applicationCode }, { id: applicationCode }],
        },
        include: { user: true },
      });
      if (!auth) throw new NotFoundException('Master application not found');
      if (auth.status !== 'ACTION_REQUIRED') {
        throw new BadRequestException('Only applications with ACTION_REQUIRED status can be resubmitted');
      }

      await tx.profile.update({
        where: { id: auth.userId },
        data: {
          fullName: dto.fullName.trim(),
          phone: dto.phone.trim(),
          avatarUrl: dto.profilePhotoUrl?.trim() || auth.user.avatarUrl,
        },
      });

      const updated = await tx.masterAuthorisation.update({
        where: { id: auth.id },
        data: {
          status: 'PENDING',
          qualification: dto.qualification?.trim() || auth.qualification,
          experienceYears: dto.experienceYears ?? auth.experienceYears,
          profileImageUrl: dto.profilePhotoUrl?.trim() || auth.profileImageUrl,
          address: dto.address?.trim() || auth.address,
          categoryId: dto.categoryId ?? auth.categoryId,
          categoryName: dto.categoryName?.trim() || auth.categoryName,
          styleId: dto.styleId ?? auth.styleId,
          styleName: dto.styleName?.trim() || auth.styleName,
          dojoName: dto.dojoName.trim(),
          dojoLogoUrl: dto.dojoLogoUrl?.trim() || auth.dojoLogoUrl,
          dojoAddress: dto.dojoAddress.trim(),
          dojoDescription: dto.dojoDescription?.trim() || auth.dojoDescription,
          supportingDocs: dto.supportingDocs ?? (auth.supportingDocs as Prisma.InputJsonValue),
        },
      });

      await tx.masterApprovalHistory.create({
        data: {
          organisationId: auth.organisationId,
          authorisationId: auth.id,
          previousStatus: 'ACTION_REQUIRED',
          newStatus: 'PENDING',
          remarks: 'Applicant updated and resubmitted application',
        },
      });

      return {
        authorisationId: updated.id,
        applicationCode: updated.applicationCode ?? updated.id,
        applicantName: dto.fullName.trim(),
        applicantEmail: auth.user.email,
        dojoName: dto.dojoName.trim(),
        status: 'PENDING',
        submittedAt: updated.updatedAt.toISOString(),
        message: 'Application resubmitted as PENDING for Grand Master review.',
      };
    });
  }
}
