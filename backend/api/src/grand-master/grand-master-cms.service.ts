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
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { FcmDispatcherService } from './fcm-dispatcher.service';
import {
  ALLOWED_CMS_PAGE_KEYS,
  AddGmTournamentCategoryDto,
  ApproveGradingProgressionDto,
  AssignGmJudgeDto,
  CreateGmEventDto,
  CreateGmGradingEventDto,
  CreateGmTournamentDto,
  CreatePublicCategoryDto,
  CreatePublicStyleDto,
  PublishCmsPageDto,
  RegisterMediaAssetDto,
  ReplaceMediaAssetDto,
  SaveCmsDraftDto,
  SendGmNotificationDto,
  TournamentCandidateDecisionDto,
  UpdateGmEventDto,
  UpdateGmTournamentDto,
  UpdatePublicCategoryDto,
  UpdatePublicDojoInfoDto,
  UpdatePublicStyleDto,
} from './grand-master-cms.dto';

const FORBIDDEN_MARKUP_REGEX = /<\s*(script|style|iframe|object|embed|svg|link|meta)\b|javascript\s*:|on\w+\s*=/i;

@Injectable()
export class GrandMasterCmsService {
  constructor(
    private readonly prismaService: PrismaService,
    @Optional() private readonly fcmDispatcherService?: FcmDispatcherService,
  ) {}

  private ensureSafeStructuredValue(value: unknown, path = 'config'): void {
    if (typeof value === 'string') {
      if (FORBIDDEN_MARKUP_REGEX.test(value)) {
        throw new BadRequestException(
          `Executable HTML, CSS, or JavaScript is forbidden in structured CMS field "${path}"`,
        );
      }
      return;
    }
    if (Array.isArray(value)) {
      value.forEach((v, i) => this.ensureSafeStructuredValue(v, `${path}[${i}]`));
      return;
    }
    if (value && typeof value === 'object') {
      for (const [k, v] of Object.entries(value as Record<string, unknown>)) {
        this.ensureSafeStructuredValue(v, `${path}.${k}`);
      }
    }
  }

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

  private assertValidPageKey(pageKey: string): string {
    const key = pageKey.trim().toLowerCase();
    if (!(ALLOWED_CMS_PAGE_KEYS as readonly string[]).includes(key)) {
      throw new BadRequestException(
        `Unsupported CMS pageKey "${pageKey}". Allowed: ${ALLOWED_CMS_PAGE_KEYS.join(', ')}`,
      );
    }
    return key;
  }

  // ==========================================================================
  // PUBLIC PORTAL CMS (Draft / Preview / Publish / Revisions / Archive)
  // ==========================================================================

  async getCmsSummary(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const now = new Date();
      const [pages, activeAnnouncements, upcomingEvents] = await Promise.all([
        tx.publicContentPage.findMany({
          where: { organisationId: orgId },
          include: {
            sections: { select: { id: true } },
            updatedBy: { select: { fullName: true } },
          },
          orderBy: { updatedAt: 'desc' },
        }),
        tx.announcement.count({
          where: {
            organisationId: orgId,
            isPublic: true,
            status: 'PUBLISHED',
            OR: [{ expiresAt: null }, { expiresAt: { gt: now } }],
          },
        }),
        tx.event.count({
          where: {
            organisationId: orgId,
            isPublic: true,
            status: 'PUBLISHED',
            endsAt: { gte: now },
          },
        }),
      ]);

      let publishedPages = 0;
      let draftPages = 0;
      let publishedSections = 0;
      let draftSections = 0;
      let lastPublishedAt: Date | null = null;
      let lastPublishedBy: string | null = null;

      for (const p of pages) {
        if (p.status === 'PUBLISHED') {
          publishedPages += 1;
          publishedSections += p.sections.length;
          if (p.publishedAt && (!lastPublishedAt || p.publishedAt > lastPublishedAt)) {
            lastPublishedAt = p.publishedAt;
            lastPublishedBy = p.updatedBy?.fullName ?? null;
          }
        } else {
          draftPages += 1;
          draftSections += p.sections.length;
        }
      }

      const lastUpdated = pages[0]?.updatedAt?.toISOString() ?? null;
      return {
        publishedPages,
        draftPages,
        publishedSections,
        draftSections,
        activeAnnouncements,
        upcomingEvents,
        lastUpdated,
        lastPublishedAt: lastPublishedAt?.toISOString() ?? null,
        lastPublishedBy,
      };
    });
  }

  async listCmsPages(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const pages = await tx.publicContentPage.findMany({
        where: { organisationId: orgId },
        include: {
          sections: { orderBy: { sortOrder: 'asc' } },
          updatedBy: { select: { fullName: true } },
        },
        orderBy: { pageKey: 'asc' },
      });
      return {
        availablePageKeys: ALLOWED_CMS_PAGE_KEYS,
        items: pages.map((p) => ({
          id: p.id,
          pageKey: p.pageKey,
          title: p.title,
          subtitle: p.subtitle,
          status: p.status,
          version: p.version,
          sectionCount: p.sections.length,
          publishedAt: p.publishedAt?.toISOString() ?? null,
          updatedByName: p.updatedBy?.fullName ?? null,
          updatedAt: p.updatedAt.toISOString(),
        })),
      };
    });
  }

  async getCmsPage(session: AuthUserSession, pageKey: string) {
    const key = this.assertValidPageKey(pageKey);
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.findUnique({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
        include: { sections: { orderBy: { sortOrder: 'asc' } } },
      });
      if (!page) {
        return {
          pageKey: key,
          exists: false,
          title: key.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase()),
          subtitle: null,
          status: 'DRAFT',
          version: 0,
          draftConfig: {},
          publishedConfig: null,
          sections: [],
        };
      }
      return {
        id: page.id,
        exists: true,
        pageKey: page.pageKey,
        title: page.title,
        subtitle: page.subtitle,
        status: page.status,
        version: page.version,
        draftConfig: page.draftConfig,
        publishedConfig: page.publishedConfig,
        publishedAt: page.publishedAt?.toISOString() ?? null,
        updatedAt: page.updatedAt.toISOString(),
        sections: page.sections.map((s) => ({
          id: s.id,
          sectionKey: s.sectionKey,
          sectionType: s.sectionType,
          title: s.title,
          sortOrder: s.sortOrder,
          isVisible: s.isVisible,
          config: s.config,
        })),
      };
    });
  }

  async saveCmsDraft(session: AuthUserSession, pageKey: string, dto: SaveCmsDraftDto) {
    const key = this.assertValidPageKey(pageKey);
    this.ensureSafeStructuredValue(dto.title, 'title');
    this.ensureSafeStructuredValue(dto.subtitle ?? '', 'subtitle');
    if (dto.draftConfig) this.ensureSafeStructuredValue(dto.draftConfig, 'draftConfig');
    if (dto.sections) {
      dto.sections.forEach((s, idx) => {
        this.ensureSafeStructuredValue(s.title ?? '', `sections[${idx}].title`);
        this.ensureSafeStructuredValue(s.config, `sections[${idx}].config`);
      });
    }

    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.upsert({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
        update: {
          title: dto.title,
          subtitle: dto.subtitle ?? null,
          draftConfig: (dto.draftConfig ?? {}) as Prisma.InputJsonValue,
          updatedByUserId: session.userId,
        },
        create: {
          organisationId: orgId,
          pageKey: key,
          title: dto.title,
          subtitle: dto.subtitle ?? null,
          status: 'DRAFT',
          draftConfig: (dto.draftConfig ?? {}) as Prisma.InputJsonValue,
          version: 1,
          updatedByUserId: session.userId,
        },
      });

      if (dto.sections) {
        await tx.publicContentSection.deleteMany({ where: { pageId: page.id } });
        if (dto.sections.length > 0) {
          await tx.publicContentSection.createMany({
            data: dto.sections.map((s) => ({
              pageId: page.id,
              sectionKey: s.sectionKey,
              sectionType: s.sectionType,
              title: s.title ?? null,
              sortOrder: s.sortOrder,
              isVisible: s.isVisible,
              config: s.config as Prisma.InputJsonValue,
            })),
          });
        }
      }

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'CMS_DRAFT_SAVED',
          entityType: 'PUBLIC_CONTENT_PAGE',
          entityId: page.id,
          metadata: { pageKey: key, sectionCount: dto.sections?.length ?? null },
        },
      });

      return this.getCmsPage(session, key);
    });
  }

  async publishCmsPage(session: AuthUserSession, pageKey: string, dto: PublishCmsPageDto) {
    const key = this.assertValidPageKey(pageKey);
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.findUnique({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
        include: { sections: { orderBy: { sortOrder: 'asc' } } },
      });
      if (!page) {
        throw new NotFoundException(`Save a draft for "${key}" before publishing`);
      }

      const nextVersion = page.status === 'PUBLISHED' ? page.version + 1 : page.version;
      const snapshot = {
        title: page.title,
        subtitle: page.subtitle,
        config: page.draftConfig,
        sections: page.sections.map((s) => ({
          sectionKey: s.sectionKey,
          sectionType: s.sectionType,
          title: s.title,
          sortOrder: s.sortOrder,
          isVisible: s.isVisible,
          config: s.config,
        })),
      };

      const publishedAt = new Date();
      await tx.contentRevision.create({
        data: {
          pageId: page.id,
          version: nextVersion,
          snapshot: snapshot as Prisma.InputJsonValue,
          changeNote: dto.changeNote ?? `Published version ${nextVersion}`,
          createdByUserId: session.userId,
        },
      });

      await tx.publicContentPage.update({
        where: { id: page.id },
        data: {
          status: 'PUBLISHED',
          version: nextVersion,
          publishedConfig: snapshot as Prisma.InputJsonValue,
          publishedAt,
          updatedByUserId: session.userId,
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'CMS_PAGE_PUBLISHED',
          entityType: 'PUBLIC_CONTENT_PAGE',
          entityId: page.id,
          metadata: { pageKey: key, version: nextVersion, changeNote: dto.changeNote ?? null },
        },
      });

      const fcmPush = await this.fcmDispatcherService?.dispatchPublicContentUpdate({
        contentType: 'CMS_PAGE',
        action: 'PUBLISHED',
        pageKey: key,
        entityId: page.id,
        title: `KOMS ${key.toUpperCase()} Updated`,
        body: page.title,
      });

      return {
        pageKey: key,
        status: 'PUBLISHED',
        version: nextVersion,
        publishedAt: publishedAt.toISOString(),
        cacheInvalidated: true,
        pushStatus: fcmPush?.status ?? 'FCM_NOT_CONFIGURED',
      };
    });
  }

  async unpublishCmsPage(session: AuthUserSession, pageKey: string) {
    const key = this.assertValidPageKey(pageKey);
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.findUnique({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
      });
      if (!page) throw new NotFoundException(`CMS page "${key}" not found`);

      await tx.publicContentPage.update({
        where: { id: page.id },
        data: { status: 'DRAFT', updatedByUserId: session.userId },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'CMS_PAGE_UNPUBLISHED',
          entityType: 'PUBLIC_CONTENT_PAGE',
          entityId: page.id,
          metadata: { pageKey: key },
        },
      });

      await this.fcmDispatcherService?.dispatchPublicContentUpdate({
        contentType: 'CMS_PAGE',
        action: 'UNPUBLISHED',
        pageKey: key,
        entityId: page.id,
      });

      return { pageKey: key, status: 'DRAFT', cacheInvalidated: true };
    });
  }

  async archiveCmsPage(session: AuthUserSession, pageKey: string) {
    const key = this.assertValidPageKey(pageKey);
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.findUnique({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
      });
      if (!page) throw new NotFoundException(`CMS page "${key}" not found`);

      await tx.publicContentPage.update({
        where: { id: page.id },
        data: { status: 'ARCHIVED', updatedByUserId: session.userId },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'CMS_PAGE_ARCHIVED',
          entityType: 'PUBLIC_CONTENT_PAGE',
          entityId: page.id,
          metadata: { pageKey: key },
        },
      });

      return { pageKey: key, status: 'ARCHIVED' };
    });
  }

  async listRevisions(session: AuthUserSession, pageKey: string) {
    const key = this.assertValidPageKey(pageKey);
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.findUnique({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
        select: { id: true },
      });
      if (!page) return { items: [] };
      const revisions = await tx.contentRevision.findMany({
        where: { pageId: page.id },
        include: { createdBy: { select: { fullName: true } } },
        orderBy: { version: 'desc' },
      });
      return {
        items: revisions.map((r) => ({
          id: r.id,
          version: r.version,
          changeNote: r.changeNote,
          createdByName: r.createdBy?.fullName ?? null,
          createdAt: r.createdAt.toISOString(),
        })),
      };
    });
  }

  async restoreRevision(session: AuthUserSession, pageKey: string, revisionId: string) {
    const key = this.assertValidPageKey(pageKey);
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const page = await tx.publicContentPage.findUnique({
        where: { organisationId_pageKey: { organisationId: orgId, pageKey: key } },
      });
      if (!page) throw new NotFoundException(`CMS page "${key}" not found`);
      const rev = await tx.contentRevision.findFirst({
        where: { id: revisionId, pageId: page.id },
      });
      if (!rev) throw new NotFoundException('Revision not found');

      const snap = rev.snapshot as {
        title?: string;
        subtitle?: string | null;
        config?: Record<string, unknown>;
        sections?: Array<{
          sectionKey: string;
          sectionType: string;
          title?: string | null;
          sortOrder: number;
          isVisible: boolean;
          config: Record<string, unknown>;
        }>;
      };

      await tx.publicContentPage.update({
        where: { id: page.id },
        data: {
          title: snap.title ?? page.title,
          subtitle: snap.subtitle ?? null,
          draftConfig: (snap.config ?? {}) as Prisma.InputJsonValue,
          updatedByUserId: session.userId,
        },
      });

      if (Array.isArray(snap.sections)) {
        await tx.publicContentSection.deleteMany({ where: { pageId: page.id } });
        if (snap.sections.length > 0) {
          await tx.publicContentSection.createMany({
            data: snap.sections.map((s) => ({
              pageId: page.id,
              sectionKey: s.sectionKey,
              sectionType: s.sectionType,
              title: s.title ?? null,
              sortOrder: s.sortOrder,
              isVisible: s.isVisible,
              config: s.config as Prisma.InputJsonValue,
            })),
          });
        }
      }

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'CMS_REVISION_RESTORED',
          entityType: 'PUBLIC_CONTENT_PAGE',
          entityId: page.id,
          metadata: { pageKey: key, restoredVersion: rev.version },
        },
      });

      return { pageKey: key, restoredFromVersion: rev.version, status: 'DRAFT_RESTORED' };
    });
  }

  // ==========================================================================
  // MEDIA LIBRARY (Reuses media_objects table)
  // ==========================================================================

  async listMedia(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const items = await tx.mediaObject.findMany({
        where: { organisationId: orgId },
        orderBy: { createdAt: 'desc' },
        take: 100,
      });
      return {
        items: items.map((m) => ({
          id: m.id,
          bucketName: m.bucketName,
          objectPath: m.objectPath,
          mimeType: m.mimeType,
          byteSize: Number(m.byteSize),
          visibility: m.visibility,
          dojoId: m.dojoId,
          createdAt: m.createdAt.toISOString(),
        })),
      };
    });
  }

  async registerMedia(session: AuthUserSession, dto: RegisterMediaAssetDto) {
    const allowedMimes = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp', 'application/pdf'];
    if (!allowedMimes.includes(dto.mimeType.toLowerCase())) {
      throw new BadRequestException('Unsupported media MIME type. Allowed: JPEG, PNG, WebP, PDF.');
    }
    if (dto.byteSize > 5 * 1024 * 1024) {
      throw new BadRequestException('Media file exceeds 5 MB maximum.');
    }
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const media = await tx.mediaObject.create({
        data: {
          organisationId: orgId,
          dojoId: dto.dojoId ?? null,
          ownerUserId: session.userId,
          bucketName: dto.bucketName,
          objectPath: dto.objectPath,
          mimeType: dto.mimeType,
          byteSize: BigInt(dto.byteSize),
          visibility: dto.visibility ?? 'PUBLIC',
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: dto.dojoId ?? null,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MEDIA_ASSET_REGISTERED',
          entityType: 'MEDIA_OBJECT',
          entityId: media.id,
          metadata: { bucketName: media.bucketName, mimeType: media.mimeType, visibility: media.visibility },
        },
      });
      const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
      const publicUrl =
        media.visibility === 'PUBLIC' && supabaseUrl
          ? `${supabaseUrl}/storage/v1/object/public/${media.bucketName}/${media.objectPath}`
          : null;
      return {
        id: media.id,
        bucketName: media.bucketName,
        objectPath: media.objectPath,
        mimeType: media.mimeType,
        byteSize: Number(media.byteSize),
        visibility: media.visibility,
        publicUrl,
        createdAt: media.createdAt.toISOString(),
      };
    });
  }

  async getMediaPreviewUrl(session: AuthUserSession, mediaId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const media = await tx.mediaObject.findFirst({
        where: { id: mediaId, organisationId: orgId },
      });
      if (!media) throw new NotFoundException('Media asset not found');
      const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
      const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
      let previewUrl: string | null = null;
      if (media.objectPath.startsWith('http://') || media.objectPath.startsWith('https://')) {
        previewUrl = media.objectPath;
      } else if (media.visibility === 'PUBLIC' && supabaseUrl) {
        previewUrl = `${supabaseUrl}/storage/v1/object/public/${media.bucketName}/${media.objectPath}`;
      } else if (supabaseUrl && serviceRoleKey) {
        const res = await fetch(
          `${supabaseUrl}/storage/v1/object/sign/${media.bucketName}/${media.objectPath}`,
          {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              apikey: serviceRoleKey,
              Authorization: `Bearer ${serviceRoleKey}`,
            },
            body: JSON.stringify({ expiresIn: 300 }),
          },
        ).catch(() => null);
        if (res?.ok) {
          const json = (await res.json().catch(() => ({}))) as { signedURL?: string };
          if (json.signedURL) {
            previewUrl = json.signedURL.startsWith('http')
              ? json.signedURL
              : `${supabaseUrl}/storage/v1${json.signedURL}`;
          }
        }
      }
      return { mediaId: media.id, previewUrl, visibility: media.visibility };
    });
  }

  async replaceMedia(session: AuthUserSession, mediaId: string, dto: ReplaceMediaAssetDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.mediaObject.findFirst({ where: { id: mediaId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Media asset not found');
      const updated = await tx.mediaObject.update({
        where: { id: mediaId },
        data: {
          objectPath: dto.objectPath,
          mimeType: dto.mimeType,
          byteSize: BigInt(dto.byteSize),
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MEDIA_ASSET_REPLACED',
          entityType: 'MEDIA_OBJECT',
          entityId: mediaId,
          metadata: { previousPath: existing.objectPath, newPath: dto.objectPath },
        },
      });
      return {
        id: updated.id,
        bucketName: updated.bucketName,
        objectPath: updated.objectPath,
        mimeType: updated.mimeType,
        byteSize: Number(updated.byteSize),
        visibility: updated.visibility,
        createdAt: updated.createdAt.toISOString(),
      };
    });
  }

  async deleteMedia(session: AuthUserSession, mediaId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.mediaObject.findFirst({ where: { id: mediaId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Media asset not found');

      const [achCount, certCount] = await Promise.all([
        tx.achievement.count({ where: { badgeMediaId: mediaId } }),
        tx.certificate.count({ where: { mediaObjectId: mediaId } }),
      ]);
      if (achCount > 0 || certCount > 0) {
        throw new ConflictException('Media asset is actively referenced by achievements or certificates');
      }

      const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
      const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
      if (supabaseUrl && serviceRoleKey && !existing.objectPath.startsWith('http')) {
        await fetch(`${supabaseUrl}/storage/v1/object/${existing.bucketName}/${existing.objectPath}`, {
          method: 'DELETE',
          headers: { apikey: serviceRoleKey, Authorization: `Bearer ${serviceRoleKey}` },
        }).catch(() => undefined);
      }

      await tx.mediaObject.delete({ where: { id: mediaId } });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'MEDIA_ASSET_DELETED',
          entityType: 'MEDIA_OBJECT',
          entityId: mediaId,
          metadata: { objectPath: existing.objectPath },
        },
      });
      return { deleted: true, mediaId };
    });
  }

  // ==========================================================================
  // MARTIAL ARTS CATEGORIES & STYLES
  // ==========================================================================

  private toCode(name: string, explicitCode?: string): string {
    if (explicitCode && explicitCode.trim()) return explicitCode.trim().toUpperCase().slice(0, 40);
    return name
      .trim()
      .toUpperCase()
      .replace(/[^A-Z0-9]+/g, '_')
      .replace(/^_+|_+$/g, '')
      .slice(0, 40) || `CODE_${Date.now()}`;
  }

  async listCategories(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const items = await tx.publicCategory.findMany({
        where: { organisationId: orgId },
        include: { _count: { select: { styles: true, dojos: true } } },
        orderBy: [{ displayOrder: 'asc' }, { name: 'asc' }],
      });
      return {
        items: items.map((c) => ({
          id: c.id,
          name: c.name,
          code: c.code,
          description: c.description,
          imageUrl: c.imageUrl,
          status: c.status,
          displayOrder: c.displayOrder,
          stylesCount: c._count.styles,
          dojosCount: c._count.dojos,
          updatedAt: c.updatedAt.toISOString(),
        })),
      };
    });
  }

  async createCategory(session: AuthUserSession, dto: CreatePublicCategoryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const code = this.toCode(dto.name, dto.code);
      const dup = await tx.publicCategory.findUnique({
        where: { organisationId_code: { organisationId: orgId, code } },
      });
      if (dup) throw new ConflictException(`Category with code "${code}" already exists`);

      const created = await tx.publicCategory.create({
        data: {
          organisationId: orgId,
          name: dto.name.trim(),
          code,
          description: dto.description?.trim() || null,
          imageUrl: dto.imageUrl?.trim() || null,
          status: dto.status ?? 'PUBLISHED',
          displayOrder: dto.displayOrder ?? 0,
          createdByUserId: session.userId,
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_CATEGORY_CREATED',
          entityType: 'PUBLIC_CATEGORY',
          entityId: created.id,
          metadata: { name: created.name, code: created.code },
        },
      });
      return created;
    });
  }

  async updateCategory(session: AuthUserSession, categoryId: string, dto: UpdatePublicCategoryDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.publicCategory.findFirst({ where: { id: categoryId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Category not found');

      const updated = await tx.publicCategory.update({
        where: { id: categoryId },
        data: {
          ...(dto.name !== undefined ? { name: dto.name.trim() } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.imageUrl !== undefined ? { imageUrl: dto.imageUrl } : {}),
          ...(dto.status !== undefined ? { status: dto.status } : {}),
          ...(dto.displayOrder !== undefined ? { displayOrder: dto.displayOrder } : {}),
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_CATEGORY_UPDATED',
          entityType: 'PUBLIC_CATEGORY',
          entityId: categoryId,
          metadata: { status: updated.status },
        },
      });
      await this.fcmDispatcherService?.dispatchPublicContentUpdate({
        contentType: 'CATALOG',
        action: updated.status === 'PUBLISHED' ? 'UPDATED' : 'UNPUBLISHED',
        entityId: updated.id,
      });
      return updated;
    });
  }

  async deleteCategory(session: AuthUserSession, categoryId: string, force = false) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.publicCategory.findFirst({
        where: { id: categoryId, organisationId: orgId },
        include: { _count: { select: { styles: true, dojos: true } } },
      });
      if (!existing) throw new NotFoundException('Category not found');
      if (!force && (existing._count.dojos > 0 || existing._count.styles > 0)) {
        throw new ConflictException(
          `Category is referenced by ${existing._count.dojos} dojo(s) and ${existing._count.styles} style(s). Reassign or confirm deletion.`,
        );
      }
      await tx.publicCategory.delete({ where: { id: categoryId } });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_CATEGORY_DELETED',
          entityType: 'PUBLIC_CATEGORY',
          entityId: categoryId,
          metadata: { name: existing.name, forced: force },
        },
      });
      return { deleted: true, categoryId };
    });
  }

  async listStyles(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const styles = await tx.karateStyle.findMany({
        where: { organisationId: orgId },
        include: {
          category: { select: { id: true, name: true } },
          _count: { select: { beltRanks: true } },
        },
        orderBy: [{ displayOrder: 'asc' }, { name: 'asc' }],
      });
      return {
        items: styles.map((s) => ({
          id: s.id,
          categoryId: s.categoryId,
          categoryName: s.category?.name ?? null,
          name: s.name,
          code: s.code,
          description: s.description,
          imageUrl: s.imageUrl,
          features: Array.isArray(s.features) ? s.features : [],
          status: s.status,
          displayOrder: s.displayOrder,
          isActive: s.isActive,
          beltRanksCount: s._count.beltRanks,
          updatedAt: s.updatedAt.toISOString(),
        })),
      };
    });
  }

  async createStyle(session: AuthUserSession, dto: CreatePublicStyleDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const code = this.toCode(dto.name, dto.code);
      const dup = await tx.karateStyle.findUnique({
        where: { organisationId_code: { organisationId: orgId, code } },
      });
      if (dup) throw new ConflictException(`Style with code "${code}" already exists`);

      const created = await tx.karateStyle.create({
        data: {
          organisationId: orgId,
          categoryId: dto.categoryId ?? null,
          name: dto.name.trim(),
          code,
          description: dto.description?.trim() || null,
          imageUrl: dto.imageUrl?.trim() || null,
          features: dto.features ?? [],
          status: dto.status ?? 'PUBLISHED',
          displayOrder: dto.displayOrder ?? 0,
          isActive: (dto.status ?? 'PUBLISHED') === 'PUBLISHED',
          createdByUserId: session.userId,
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_STYLE_CREATED',
          entityType: 'KARATE_STYLE',
          entityId: created.id,
          metadata: { name: created.name, code: created.code },
        },
      });
      return created;
    });
  }

  async updateStyle(session: AuthUserSession, styleId: string, dto: UpdatePublicStyleDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.karateStyle.findFirst({ where: { id: styleId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Style not found');

      const nextStatus = dto.status ?? existing.status;
      const updated = await tx.karateStyle.update({
        where: { id: styleId },
        data: {
          ...(dto.name !== undefined ? { name: dto.name.trim() } : {}),
          ...(dto.categoryId !== undefined ? { categoryId: dto.categoryId } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.imageUrl !== undefined ? { imageUrl: dto.imageUrl } : {}),
          ...(dto.features !== undefined ? { features: dto.features } : {}),
          ...(dto.status !== undefined ? { status: dto.status, isActive: nextStatus === 'PUBLISHED' } : {}),
          ...(dto.displayOrder !== undefined ? { displayOrder: dto.displayOrder } : {}),
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_STYLE_UPDATED',
          entityType: 'KARATE_STYLE',
          entityId: styleId,
          metadata: { status: updated.status },
        },
      });
      await this.fcmDispatcherService?.dispatchPublicContentUpdate({
        contentType: 'CATALOG',
        action: updated.status === 'PUBLISHED' ? 'UPDATED' : 'UNPUBLISHED',
        entityId: updated.id,
      });
      return updated;
    });
  }

  async deleteStyle(session: AuthUserSession, styleId: string, force = false) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.karateStyle.findFirst({
        where: { id: styleId, organisationId: orgId },
        include: { _count: { select: { beltRanks: true, gradingPolicies: true } } },
      });
      if (!existing) throw new NotFoundException('Style not found');
      if (!force && (existing._count.beltRanks > 0 || existing._count.gradingPolicies > 0)) {
        throw new ConflictException(
          `Style has ${existing._count.beltRanks} belt rank(s) / ${existing._count.gradingPolicies} grading policy(s). Confirm to archive or force-delete.`,
        );
      }
      if (existing._count.beltRanks > 0 || existing._count.gradingPolicies > 0) {
        await tx.karateStyle.update({
          where: { id: styleId },
          data: { status: 'UNPUBLISHED', isActive: false },
        });
        return { deleted: false, archived: true, styleId };
      }
      await tx.karateStyle.delete({ where: { id: styleId } });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_STYLE_DELETED',
          entityType: 'KARATE_STYLE',
          entityId: styleId,
          metadata: { name: existing.name },
        },
      });
      return { deleted: true, styleId };
    });
  }

  // ==========================================================================
  // PUBLIC DOJO INFORMATION MANAGEMENT
  // ==========================================================================

  async listPublicDojoInfos(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const dojos = await tx.dojo.findMany({
        where: { organisationId: orgId, approvalStatus: 'APPROVED' },
        include: { category: { select: { id: true, name: true } } },
        orderBy: { name: 'asc' },
      });
      return {
        items: dojos.map((d) => ({
          id: d.id,
          name: d.name,
          code: d.code,
          logoUrl: d.logoUrl,
          coverImageUrl: d.coverImageUrl,
          description: d.description,
          categoryId: d.categoryId,
          categoryName: d.category?.name ?? null,
          styleNames: Array.isArray(d.styleNames) ? d.styleNames : [],
          area: d.area,
          city: d.city,
          state: d.state,
          contactNumber: d.contactNumber,
          email: d.email,
          socialLinks: d.socialLinks && typeof d.socialLinks === 'object' ? d.socialLinks : {},
          isPublic: d.isPublic,
          isActive: d.isActive,
          updatedAt: d.updatedAt.toISOString(),
        })),
      };
    });
  }

  async updatePublicDojoInfo(
    session: AuthUserSession,
    dojoId: string,
    dto: UpdatePublicDojoInfoDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.dojo.findFirst({ where: { id: dojoId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Dojo not found');

      const updated = await tx.dojo.update({
        where: { id: dojoId },
        data: {
          ...(dto.name !== undefined ? { name: dto.name.trim() } : {}),
          ...(dto.logoUrl !== undefined ? { logoUrl: dto.logoUrl } : {}),
          ...(dto.coverImageUrl !== undefined ? { coverImageUrl: dto.coverImageUrl } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.categoryId !== undefined ? { categoryId: dto.categoryId } : {}),
          ...(dto.styleNames !== undefined ? { styleNames: dto.styleNames } : {}),
          ...(dto.area !== undefined ? { area: dto.area } : {}),
          ...(dto.city !== undefined ? { city: dto.city } : {}),
          ...(dto.state !== undefined ? { state: dto.state } : {}),
          ...(dto.contactNumber !== undefined ? { contactNumber: dto.contactNumber } : {}),
          ...(dto.email !== undefined ? { email: dto.email } : {}),
          ...(dto.socialLinks !== undefined ? { socialLinks: dto.socialLinks } : {}),
          ...(dto.isPublic !== undefined ? { isPublic: dto.isPublic } : {}),
        },
      });
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'PUBLIC_DOJO_INFO_UPDATED',
          entityType: 'DOJO',
          entityId: dojoId,
          metadata: { isPublic: updated.isPublic, updatedFields: Object.keys(dto) },
        },
      });
      await this.fcmDispatcherService?.dispatchPublicContentUpdate({
        contentType: 'CATALOG',
        action: updated.isPublic ? 'UPDATED' : 'UNPUBLISHED',
        entityId: updated.id,
      });
      return updated;
    });
  }

  // ==========================================================================
  // NOTIFICATION OUTBOX FAN-OUT HELPER (Reuses notifications + notification_outbox)
  // ==========================================================================

  private async enqueueAudienceNotifications(
    tx: Prisma.TransactionClient,
    orgId: string,
    payload: {
      title: string;
      body: string;
      notificationType: string;
      referenceType?: string;
      referenceId?: string;
      dojoIds?: string[];
      roles?: Array<'MASTER' | 'SENIOR' | 'STUDENT'>;
    },
  ): Promise<{ recipientCount: number; outboxQueued: number; pushDeliveryStatus: string }> {
    const roleFilter = payload.roles && payload.roles.length > 0 ? payload.roles : undefined;
    const dojoFilter = payload.dojoIds && payload.dojoIds.length > 0 ? payload.dojoIds : undefined;

    const assignments = await tx.userRoleAssignment.findMany({
      where: {
        organisationId: orgId,
        isActive: true,
        revokedAt: null,
        ...(roleFilter ? { role: { code: { in: roleFilter } } } : {}),
        ...(dojoFilter ? { dojoId: { in: dojoFilter } } : {}),
      },
      select: { userId: true, dojoId: true },
    });

    const uniqueUsers = new Map<string, string | null>();
    for (const a of assignments) {
      if (!uniqueUsers.has(a.userId)) {
        uniqueUsers.set(a.userId, a.dojoId);
      }
    }

    let queued = 0;
    for (const [recipientUserId, dojoId] of uniqueUsers.entries()) {
      const notif = await tx.notification.create({
        data: {
          organisationId: orgId,
          dojoId,
          recipientUserId,
          title: payload.title,
          body: payload.body,
          notificationType: payload.notificationType,
          referenceType: payload.referenceType ?? null,
          referenceId: payload.referenceId ?? null,
        },
      });
      await tx.notificationOutbox.create({
        data: {
          organisationId: orgId,
          notificationId: notif.id,
          status: 'PENDING',
          payload: {
            title: payload.title,
            body: payload.body,
            notificationType: payload.notificationType,
            referenceType: payload.referenceType ?? null,
            referenceId: payload.referenceId ?? null,
          },
        },
      });
      queued += 1;
    }

    const fcmConfigured = Boolean(
      process.env.FIREBASE_SERVICE_ACCOUNT_JSON_BASE64 || process.env.FIREBASE_SERVICE_ACCOUNT_JSON,
    );
    return {
      recipientCount: uniqueUsers.size,
      outboxQueued: queued,
      pushDeliveryStatus: fcmConfigured
        ? 'OUTBOX_QUEUED_FOR_FCM'
        : 'OUTBOX_QUEUED_FCM_NOT_CONFIGURED',
    };
  }

  async sendNotification(session: AuthUserSession, dto: SendGmNotificationDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const result = await this.enqueueAudienceNotifications(tx, orgId, {
        title: dto.title,
        body: dto.body,
        notificationType: dto.notificationType ?? 'ANNOUNCEMENT',
        referenceType: dto.referenceType,
        referenceId: dto.referenceId,
        roles: dto.targetRoles,
        dojoIds: dto.targetDojoIds,
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'NOTIFICATION_DISPATCHED',
          entityType: 'NOTIFICATION_OUTBOX',
          metadata: {
            title: dto.title,
            recipientCount: result.recipientCount,
            pushDeliveryStatus: result.pushDeliveryStatus,
          },
        },
      });

      return result;
    });
  }

  // ==========================================================================
  // ORGANISATION EVENTS
  // ==========================================================================

  async listEvents(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const events = await tx.event.findMany({
        where: { organisationId: orgId },
        include: { dojo: { select: { id: true, name: true, code: true } } },
        orderBy: { startsAt: 'desc' },
        take: 100,
      });
      return {
        items: events.map((e) => ({
          id: e.id,
          dojoId: e.dojoId,
          dojoName: e.dojo?.name ?? 'Organisation-wide',
          title: e.title,
          description: e.description,
          eventType: e.eventType,
          location: e.location,
          startsAt: e.startsAt.toISOString(),
          endsAt: e.endsAt.toISOString(),
          isPublic: e.isPublic,
          maxParticipants: e.maxParticipants,
          bannerUrl: e.bannerUrl,
          registrationInfo: e.registrationInfo,
          contactInfo: e.contactInfo,
          status: e.status,
        })),
      };
    });
  }

  async createEvent(session: AuthUserSession, dto: CreateGmEventDto) {
    if (new Date(dto.endsAt) < new Date(dto.startsAt)) {
      throw new BadRequestException('Event end time must be on or after start time');
    }
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      if (dto.dojoId) {
        const dojo = await tx.dojo.findFirst({ where: { id: dto.dojoId, organisationId: orgId } });
        if (!dojo) throw new BadRequestException('Target dojo does not belong to this organisation');
      }

      const event = await tx.event.create({
        data: {
          organisationId: orgId,
          dojoId: dto.dojoId ?? null,
          title: dto.title,
          description: dto.description ?? null,
          eventType: dto.eventType,
          location: dto.location ?? null,
          startsAt: new Date(dto.startsAt),
          endsAt: new Date(dto.endsAt),
          isPublic: dto.isPublic ?? true,
          maxParticipants: dto.maxParticipants ?? null,
          bannerUrl: dto.bannerUrl?.trim() || null,
          registrationInfo: dto.registrationInfo?.trim() || null,
          contactInfo: dto.contactInfo?.trim() || null,
          status: dto.status ?? (dto.isPublic === false ? 'UNPUBLISHED' : 'PUBLISHED'),
          createdByUserId: session.userId,
        },
      });

      const notificationSummary = dto.sendNotification
        ? await this.enqueueAudienceNotifications(tx, orgId, {
            title: `New Event: ${event.title}`,
            body: event.description ?? `Scheduled on ${event.startsAt.toISOString().slice(0, 10)}`,
            notificationType: 'EVENT',
            referenceType: 'EVENT',
            referenceId: event.id,
            roles: dto.targetRoles,
            dojoIds: dto.targetDojoIds ?? (dto.dojoId ? [dto.dojoId] : undefined),
          })
        : null;

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: dto.dojoId ?? null,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'EVENT_CREATED',
          entityType: 'EVENT',
          entityId: event.id,
          metadata: { title: event.title, isPublic: event.isPublic, notified: Boolean(dto.sendNotification) },
        },
      });

      if (event.isPublic && event.status === 'PUBLISHED') {
        await this.fcmDispatcherService?.dispatchPublicContentUpdate({
          contentType: 'EVENT',
          action: 'PUBLISHED',
          entityId: event.id,
          title: `New Event: ${event.title}`,
          body: event.description ?? `Scheduled on ${event.startsAt.toISOString().slice(0, 10)}`,
        });
      }

      return {
        id: event.id,
        title: event.title,
        isPublic: event.isPublic,
        startsAt: event.startsAt.toISOString(),
        endsAt: event.endsAt.toISOString(),
        notificationSummary,
      };
    });
  }

  async updateEvent(session: AuthUserSession, eventId: string, dto: UpdateGmEventDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.event.findFirst({ where: { id: eventId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Event not found');

      const updated = await tx.event.update({
        where: { id: eventId },
        data: {
          ...(dto.title !== undefined ? { title: dto.title } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.location !== undefined ? { location: dto.location } : {}),
          ...(dto.startsAt !== undefined ? { startsAt: new Date(dto.startsAt) } : {}),
          ...(dto.endsAt !== undefined ? { endsAt: new Date(dto.endsAt) } : {}),
          ...(dto.isPublic !== undefined ? { isPublic: dto.isPublic } : {}),
          ...(dto.bannerUrl !== undefined ? { bannerUrl: dto.bannerUrl } : {}),
          ...(dto.registrationInfo !== undefined ? { registrationInfo: dto.registrationInfo } : {}),
          ...(dto.contactInfo !== undefined ? { contactInfo: dto.contactInfo } : {}),
          ...(dto.status !== undefined ? { status: dto.status, isPublic: dto.status === 'PUBLISHED' } : {}),
        },
      });

      if (dto.sendNotification) {
        await this.enqueueAudienceNotifications(tx, orgId, {
          title: `Event Updated: ${updated.title}`,
          body: updated.location ? `Location: ${updated.location}` : 'Event details were updated.',
          notificationType: 'EVENT_UPDATE',
          referenceType: 'EVENT',
          referenceId: updated.id,
          dojoIds: existing.dojoId ? [existing.dojoId] : undefined,
        });
      }

      if (updated.isPublic || existing.isPublic) {
        await this.fcmDispatcherService?.dispatchPublicContentUpdate({
          contentType: 'EVENT',
          action: updated.status === 'PUBLISHED' && updated.isPublic ? 'UPDATED' : 'UNPUBLISHED',
          entityId: updated.id,
          title: updated.status === 'PUBLISHED' && updated.isPublic ? `Event Updated: ${updated.title}` : undefined,
          body: updated.location ? `Location: ${updated.location}` : undefined,
        });
      }

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: existing.dojoId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'EVENT_UPDATED',
          entityType: 'EVENT',
          entityId: eventId,
          metadata: { updatedFields: Object.keys(dto) },
        },
      });

      return updated;
    });
  }

  async deleteEvent(session: AuthUserSession, eventId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.event.findFirst({ where: { id: eventId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Event not found');
      await tx.event.delete({ where: { id: eventId } });
      if (existing.isPublic) {
        await this.fcmDispatcherService?.dispatchPublicContentUpdate({
          contentType: 'EVENT',
          action: 'DELETED',
          entityId: eventId,
        });
      }
      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: existing.dojoId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'EVENT_DELETED',
          entityType: 'EVENT',
          entityId: eventId,
          metadata: { title: existing.title },
        },
      });
      return { deleted: true, eventId };
    });
  }

  // ==========================================================================
  // ORGANISATION TOURNAMENTS (Preserves existing 5-judge scoring rules & triggers)
  // ==========================================================================

  async listTournaments(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const list = await tx.tournament.findMany({
        where: { organisationId: orgId },
        include: {
          hostDojo: { select: { id: true, name: true } },
          categories: {
            include: {
              _count: { select: { participants: true, judgeAssignments: true } },
            },
          },
        },
        orderBy: { tournamentDate: 'desc' },
        take: 100,
      });
      return {
        items: list.map((t) => ({
          id: t.id,
          title: t.title,
          description: t.description,
          venue: t.venue,
          hostDojoId: t.hostDojoId,
          hostDojoName: t.hostDojo?.name ?? 'Organisation',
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
            participantCount: c._count.participants,
            judgeCount: c._count.judgeAssignments,
          })),
        })),
      };
    });
  }

  async createTournament(session: AuthUserSession, dto: CreateGmTournamentDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      if (dto.hostDojoId) {
        const dojo = await tx.dojo.findFirst({ where: { id: dto.hostDojoId, organisationId: orgId } });
        if (!dojo) throw new BadRequestException('Host dojo does not belong to this organisation');
      }

      const t = await tx.tournament.create({
        data: {
          organisationId: orgId,
          hostDojoId: dto.hostDojoId ?? null,
          title: dto.title,
          description: dto.description ?? null,
          venue: dto.venue ?? null,
          tournamentDate: new Date(dto.tournamentDate),
          isPublic: dto.isPublic ?? true,
          status: dto.status ?? 'SCHEDULED',
          createdByUserId: session.userId,
        },
      });

      const notificationSummary = dto.sendNotification
        ? await this.enqueueAudienceNotifications(tx, orgId, {
            title: `Tournament Published: ${t.title}`,
            body: `Date: ${t.tournamentDate.toISOString().slice(0, 10)}${t.venue ? ` • ${t.venue}` : ''}`,
            notificationType: 'TOURNAMENT',
            referenceType: 'TOURNAMENT',
            referenceId: t.id,
            roles: dto.targetRoles,
          })
        : null;

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          dojoId: dto.hostDojoId ?? null,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'TOURNAMENT_CREATED',
          entityType: 'TOURNAMENT',
          entityId: t.id,
          metadata: { title: t.title, status: t.status, isPublic: t.isPublic },
        },
      });

      return {
        id: t.id,
        title: t.title,
        status: t.status,
        tournamentDate: t.tournamentDate.toISOString().slice(0, 10),
        notificationSummary,
      };
    });
  }

  async updateTournament(session: AuthUserSession, tournamentId: string, dto: UpdateGmTournamentDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const existing = await tx.tournament.findFirst({ where: { id: tournamentId, organisationId: orgId } });
      if (!existing) throw new NotFoundException('Tournament not found');

      const updated = await tx.tournament.update({
        where: { id: tournamentId },
        data: {
          ...(dto.title !== undefined ? { title: dto.title } : {}),
          ...(dto.description !== undefined ? { description: dto.description } : {}),
          ...(dto.venue !== undefined ? { venue: dto.venue } : {}),
          ...(dto.tournamentDate !== undefined ? { tournamentDate: new Date(dto.tournamentDate) } : {}),
          ...(dto.isPublic !== undefined ? { isPublic: dto.isPublic } : {}),
          ...(dto.status !== undefined ? { status: dto.status } : {}),
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'TOURNAMENT_UPDATED',
          entityType: 'TOURNAMENT',
          entityId: tournamentId,
          metadata: { updatedFields: Object.keys(dto), status: updated.status },
        },
      });

      return updated;
    });
  }

  async addTournamentCategory(
    session: AuthUserSession,
    tournamentId: string,
    dto: AddGmTournamentCategoryDto,
  ) {
    if (dto.categoryType === 'KOBUDO' && !dto.kobudoEquipment) {
      throw new BadRequestException('Kobudo category requires equipment (NUNCHAKU, SAI, BO, or TEKKO)');
    }
    if (dto.categoryType !== 'KOBUDO' && dto.kobudoEquipment) {
      throw new BadRequestException('Equipment may only be specified for KOBUDO categories');
    }

    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const tournament = await tx.tournament.findFirst({
        where: { id: tournamentId, organisationId: orgId },
      });
      if (!tournament) throw new NotFoundException('Tournament not found');

      const category = await tx.tournamentCategory.create({
        data: {
          organisationId: orgId,
          tournamentId,
          categoryType: dto.categoryType,
          kobudoEquipment: dto.categoryType === 'KOBUDO' ? dto.kobudoEquipment! : null,
          divisionName: dto.divisionName,
          ageGroup: dto.ageGroup ?? null,
          beltGroup: dto.beltGroup ?? null,
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'TOURNAMENT_CATEGORY_ADDED',
          entityType: 'TOURNAMENT_CATEGORY',
          entityId: category.id,
          metadata: { tournamentId, categoryType: dto.categoryType, kobudoEquipment: dto.kobudoEquipment ?? null },
        },
      });

      return category;
    });
  }

  async assignJudge(session: AuthUserSession, tournamentId: string, dto: AssignGmJudgeDto) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const category = await tx.tournamentCategory.findFirst({
        where: { id: dto.categoryId, tournamentId, organisationId: orgId },
      });
      if (!category) throw new NotFoundException('Tournament category not found');

      const existingSlot = await tx.judgeAssignment.findFirst({
        where: { categoryId: dto.categoryId, judgeSlot: dto.judgeSlot },
      });
      if (existingSlot) {
        throw new ConflictException(`Judge slot ${dto.judgeSlot} is already assigned in this division`);
      }

      const assignment = await tx.judgeAssignment.create({
        data: {
          organisationId: orgId,
          tournamentId,
          categoryId: dto.categoryId,
          judgeUserId: dto.judgeUserId,
          judgeSlot: dto.judgeSlot,
          assignedByUserId: session.userId,
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'TOURNAMENT_JUDGE_ASSIGNED',
          entityType: 'JUDGE_ASSIGNMENT',
          entityId: assignment.id,
          metadata: { tournamentId, categoryId: dto.categoryId, judgeSlot: dto.judgeSlot },
        },
      });

      return assignment;
    });
  }

  async listTournamentCandidates(session: AuthUserSession, tournamentId: string) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const tournament = await tx.tournament.findFirst({
        where: { id: tournamentId, organisationId: orgId },
        select: { id: true, title: true },
      });
      if (!tournament) throw new NotFoundException('Tournament not found');

      const participants = await tx.tournamentParticipant.findMany({
        where: { organisationId: orgId, tournamentId },
        orderBy: [{ createdAt: 'desc' }],
        include: {
          dojo: { select: { name: true } },
          category: { select: { divisionName: true, categoryType: true } },
          membership: {
            select: {
              id: true,
              membershipNumber: true,
              user: { select: { fullName: true } },
              currentBeltRank: { select: { name: true } },
            },
          },
        },
      });

      return {
        tournamentId: tournament.id,
        tournamentTitle: tournament.title,
        items: participants.map((p) => ({
          id: p.id,
          tournamentId: p.tournamentId,
          categoryId: p.categoryId,
          divisionName: p.category.divisionName,
          categoryType: p.category.categoryType,
          dojoId: p.dojoId,
          dojoName: p.dojo.name,
          membershipId: p.membership.id,
          membershipNumber: 'RESTRICTED',
          studentName: `${p.dojo.name} Entrant`,
          beltName: p.membership.currentBeltRank?.name ?? 'White Belt',
          status: p.status,
          seedNumber: p.seedNumber,
          createdAt: p.createdAt.toISOString(),
        })),
      };
    });
  }

  async decideTournamentCandidate(
    session: AuthUserSession,
    tournamentId: string,
    participantId: string,
    dto: TournamentCandidateDecisionDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const participant = await tx.tournamentParticipant.findFirst({
        where: { id: participantId, tournamentId, organisationId: orgId },
        include: {
          dojo: { select: { id: true, name: true } },
          category: { select: { divisionName: true } },
          membership: {
            select: {
              userId: true,
              membershipNumber: true,
              user: { select: { fullName: true } },
            },
          },
        },
      });
      if (!participant) throw new NotFoundException('Tournament candidate not found');

      const updated = await tx.tournamentParticipant.update({
        where: { id: participant.id },
        data: { status: dto.decision },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          dojoId: participant.dojoId,
          action: 'TOURNAMENT_CANDIDATE_DECISION',
          entityType: 'TOURNAMENT_PARTICIPANT',
          entityId: participant.id,
          metadata: {
            tournamentId,
            decision: dto.decision,
            remarks: dto.remarks ?? null,
          },
        },
      });

      const masters = await tx.userRoleAssignment.findMany({
        where: {
          organisationId: orgId,
          dojoId: participant.dojoId,
          role: { code: PortalRole.MASTER },
          isActive: true,
          revokedAt: null,
        },
        select: { userId: true },
      });
      const recipientIds = Array.from(
        new Set([participant.membership.userId, ...masters.map((m) => m.userId)]),
      );
      const bodyText =
        `${participant.membership.user.fullName} (${participant.category.divisionName}): ${dto.decision}` +
        (dto.remarks ? ` — ${dto.remarks}` : '');

      for (const recipientUserId of recipientIds) {
        const notification = await tx.notification.create({
          data: {
            organisationId: orgId,
            dojoId: participant.dojoId,
            recipientUserId,
            title: 'Tournament Candidate Review',
            body: bodyText,
            notificationType: 'TOURNAMENT_CANDIDATE_DECISION',
            referenceType: 'TOURNAMENT',
            referenceId: tournamentId,
          },
        });
        await tx.notificationOutbox.create({
          data: {
            organisationId: orgId,
            notificationId: notification.id,
            status: 'PENDING',
            payload: {
              notificationId: notification.id,
              notificationType: 'TOURNAMENT_CANDIDATE_DECISION',
              referenceType: 'TOURNAMENT',
              referenceId: tournamentId,
              participantId: participant.id,
              decision: dto.decision,
              title: notification.title,
              body: notification.body,
            },
          },
        });
      }

      return {
        id: updated.id,
        status: updated.status,
        decision: dto.decision,
      };
    });
  }

  async listGradingsOverview(session: AuthUserSession) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const [events, records] = await Promise.all([
        tx.event.findMany({
          where: { organisationId: orgId, eventType: 'GRADING' },
          orderBy: { startsAt: 'desc' },
          take: 30,
          include: {
            dojo: { select: { name: true } },
            _count: { select: { registrations: true } },
          },
        }),
        tx.gradingRecord.findMany({
          where: { organisationId: orgId },
          orderBy: [{ gradingDate: 'desc' }, { createdAt: 'desc' }],
          take: 40,
          include: {
            dojo: { select: { name: true } },
            membership: {
              select: {
                id: true,
                membershipNumber: true,
                currentBeltRankId: true,
                user: { select: { fullName: true } },
              },
            },
            fromBeltRank: { select: { name: true } },
            toBeltRank: { select: { id: true, name: true } },
            assessedBy: { select: { fullName: true } },
          },
        }),
      ]);

      return {
        gradingEvents: events.map((ev) => ({
          id: ev.id,
          title: ev.title,
          description: ev.description,
          location: ev.location,
          dojoName: ev.dojo?.name ?? 'All Dojos',
          startsAt: ev.startsAt.toISOString(),
          endsAt: ev.endsAt.toISOString(),
          isPublic: ev.isPublic,
          registrationsCount: ev._count.registrations,
        })),
        gradingRecords: records.map((rec) => ({
          id: rec.id,
          dojoId: rec.dojoId,
          dojoName: rec.dojo.name,
          membershipId: rec.membership.id,
          membershipNumber: 'RESTRICTED',
          studentName: `${rec.dojo.name} Candidate`,
          fromBeltName: rec.fromBeltRank?.name ?? 'Unranked',
          toBeltId: rec.toBeltRank.id,
          toBeltName: rec.toBeltRank.name,
          isPromoted: rec.membership.currentBeltRankId === rec.toBeltRankId,
          passed: rec.passed,
          assessedByName: rec.assessedBy.fullName,
          gradingDate: rec.gradingDate.toISOString().slice(0, 10),
          remarks: rec.remarks,
        })),
      };
    });
  }

  async createGradingEvent(session: AuthUserSession, dto: CreateGmGradingEventDto) {
    const startsAt = new Date(dto.startsAt);
    const endsAt = new Date(dto.endsAt);
    if (endsAt < startsAt) {
      throw new BadRequestException('Grading event end time must be after start time');
    }

    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const event = await tx.event.create({
        data: {
          organisationId: orgId,
          title: dto.title.trim(),
          description: dto.description?.trim() || null,
          eventType: 'GRADING',
          location: dto.location?.trim() || null,
          startsAt,
          endsAt,
          isPublic: dto.isPublic ?? false,
          createdByUserId: session.userId,
        },
      });

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          action: 'GRADING_EVENT_CREATED',
          entityType: 'EVENT',
          entityId: event.id,
          metadata: { title: event.title, startsAt: event.startsAt.toISOString() },
        },
      });

      const notificationSummary =
        dto.sendNotification === false
          ? null
          : await this.enqueueAudienceNotifications(tx, orgId, {
              title: `Grading Notice: ${event.title}`,
              body: event.description || 'New organisation grading examination scheduled.',
              notificationType: 'GRADING_EVENT',
              referenceType: 'EVENT',
              referenceId: event.id,
              dojoIds: dto.targetDojoIds,
            });

      return {
        id: event.id,
        title: event.title,
        startsAt: event.startsAt.toISOString(),
        notificationSummary,
      };
    });
  }

  async approveGradingProgression(
    session: AuthUserSession,
    gradingRecordId: string,
    dto: ApproveGradingProgressionDto,
  ) {
    return this.withGrandMasterContext(session, async (tx, orgId) => {
      const record = await tx.gradingRecord.findFirst({
        where: { id: gradingRecordId, organisationId: orgId },
        include: {
          dojo: { select: { id: true, name: true } },
          toBeltRank: { select: { id: true, name: true } },
          membership: {
            select: {
              id: true,
              userId: true,
              membershipNumber: true,
              currentBeltRankId: true,
              user: { select: { fullName: true } },
            },
          },
        },
      });
      if (!record) throw new NotFoundException('Grading record not found');

      const updated = await tx.gradingRecord.update({
        where: { id: record.id },
        data: {
          passed: dto.approve,
          remarks: dto.remarks?.trim() || record.remarks,
        },
      });

      if (dto.approve) {
        await tx.membership.update({
          where: { id: record.membership.id },
          data: { currentBeltRankId: record.toBeltRankId },
        });
      }

      await tx.auditLog.create({
        data: {
          organisationId: orgId,
          actorUserId: session.userId,
          actorRole: PortalRole.GRAND_MASTER,
          dojoId: record.dojoId,
          action: dto.approve ? 'GRADING_PROGRESSION_APPROVED' : 'GRADING_PROGRESSION_REJECTED',
          entityType: 'GRADING_RECORD',
          entityId: record.id,
          metadata: {
            membershipId: record.membership.id,
            toBeltRankId: record.toBeltRankId,
            approved: dto.approve,
            remarks: dto.remarks ?? null,
          },
        },
      });

      const notification = await tx.notification.create({
        data: {
          organisationId: orgId,
          dojoId: record.dojoId,
          recipientUserId: record.membership.userId,
          title: dto.approve ? 'Belt Progression Approved' : 'Grading Review Update',
          body: dto.approve
            ? `Congratulations! Your promotion to ${record.toBeltRank.name} has been approved by the Grand Master.`
            : `Your grading for ${record.toBeltRank.name} was not approved.${dto.remarks ? ` Remarks: ${dto.remarks}` : ''}`,
          notificationType: 'GRADING_PROGRESSION',
          referenceType: 'GRADING_RECORD',
          referenceId: record.id,
        },
      });
      await tx.notificationOutbox.create({
        data: {
          organisationId: orgId,
          notificationId: notification.id,
          status: 'PENDING',
          payload: {
            notificationId: notification.id,
            notificationType: 'GRADING_PROGRESSION',
            referenceType: 'GRADING_RECORD',
            referenceId: record.id,
            title: notification.title,
            body: notification.body,
          },
        },
      });

      return {
        id: updated.id,
        passed: updated.passed,
        toBeltName: record.toBeltRank.name,
        studentName: record.membership.user.fullName,
      };
    });
  }
}
