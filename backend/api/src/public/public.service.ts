import {
  BadRequestException,
  ConflictException,
  Injectable,
  NotFoundException,
  ServiceUnavailableException,
} from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import {
  CreatePublicStudentApplicationDto,
  DojoQueryDto,
  PaginatedResponse,
  PublicAnnouncementItem,
  PublicDojoDetail,
  PublicDojoSummary,
  PublicEventItem,
  PublicEventQueryDto,
  PublicHomeResponse,
  PublicKarateStyleSummary,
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
          where: { isActive: true, organisation: { isActive: true } },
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
          },
          orderBy: { name: 'asc' },
          take: 5,
        }),
        tx.event.findMany({
          where: { isPublic: true, endsAt: { gte: now } },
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
            OR: [{ expiresAt: null }, { expiresAt: { gt: now } }],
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
        pages: pages.map((p) => ({
          pageKey: p.pageKey,
          title: p.title,
          subtitle: p.subtitle,
          version: p.version,
          config: p.publishedConfig ?? {},
          publishedAt: p.publishedAt?.toISOString() ?? null,
          sections: p.sections.map((s) => ({
            sectionKey: s.sectionKey,
            sectionType: s.sectionType,
            title: s.title,
            sortOrder: s.sortOrder,
            config: s.config,
          })),
        })),
      };
    });
  }

  async listDojos(query: DojoQueryDto): Promise<PaginatedResponse<PublicDojoSummary>> {
    this.ensureDatabaseConfigured();

    const where: Prisma.DojoWhereInput = {
      isActive: true,
      organisation: { isActive: true },
    };

    if (query.city) {
      where.city = { equals: query.city, mode: 'insensitive' };
    }
    if (query.state) {
      where.state = { equals: query.state, mode: 'insensitive' };
    }
    if (query.q) {
      where.OR = [
        { name: { contains: query.q, mode: 'insensitive' } },
        { code: { contains: query.q, mode: 'insensitive' } },
        { city: { contains: query.q, mode: 'insensitive' } },
        { state: { contains: query.q, mode: 'insensitive' } },
      ];
    }

    const skip = (query.page - 1) * query.limit;

    return this.prismaService.withIdentityContext({ portalRole: PortalRole.PUBLIC }, async (tx) => {
      const [total, rows] = await Promise.all([
        tx.dojo.count({ where }),
        tx.dojo.findMany({
          where,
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
          },
          orderBy: { name: 'asc' },
          skip,
          take: query.limit,
        }),
      ]);

      return {
        items: rows.map((dojo) => this.mapDojoSummary(dojo)),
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

      return {
        ...this.mapDojoSummary(dojo),
        upcomingEvents: dojo.events.map((event) => this.mapEvent(event)),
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
    name: string;
    code: string;
    description: string | null;
  }): PublicKarateStyleSummary => ({
    id: style.id,
    name: style.name,
    code: style.code,
    description: style.description,
  });

  private mapDojoSummary(dojo: {
    id: string;
    organisationId: string;
    name: string;
    code: string;
    address: string | null;
    city: string | null;
    state: string | null;
    country: string;
    organisation: {
      id: string;
      name: string;
      karateStyles: Array<{ id: string; name: string; code: string; description: string | null }>;
    };
  }): PublicDojoSummary {
    return {
      id: dojo.id,
      organisationId: dojo.organisationId,
      organisationName: dojo.organisation.name,
      name: dojo.name,
      code: dojo.code,
      address: dojo.address,
      city: dojo.city,
      state: dojo.state,
      country: dojo.country,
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
    body: string;
    publishedAt: Date;
    expiresAt: Date | null;
  }): PublicAnnouncementItem {
    return {
      id: announcement.id,
      organisationId: announcement.organisationId,
      dojoId: announcement.dojoId,
      dojoName: announcement.dojo?.name ?? null,
      title: announcement.title,
      body: announcement.body,
      publishedAt: announcement.publishedAt.toISOString(),
      expiresAt: announcement.expiresAt ? announcement.expiresAt.toISOString() : null,
    };
  }
}
