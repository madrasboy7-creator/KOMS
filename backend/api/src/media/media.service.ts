import {
  BadRequestException,
  ForbiddenException,
  Injectable,
  NotFoundException,
  ServiceUnavailableException,
} from '@nestjs/common';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import {
  ALLOWED_IMAGE_MIME_TYPES,
  CreateSignedUploadDto,
  MAX_MEDIA_UPLOAD_BYTES,
} from './media.dto';

@Injectable()
export class MediaService {
  constructor(private readonly prismaService: PrismaService) {}

  async createSignedUpload(session: AuthUserSession, dto: CreateSignedUploadDto) {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }

    if (!(ALLOWED_IMAGE_MIME_TYPES as readonly string[]).includes(dto.mimeType.toLowerCase())) {
      throw new BadRequestException('Unsupported file type. Allowed: JPEG, PNG, WebP, or PDF.');
    }
    if (dto.byteSize <= 0 || dto.byteSize > MAX_MEDIA_UPLOAD_BYTES) {
      throw new BadRequestException('File size must be between 1 byte and 5 MB.');
    }

    const visibility =
      dto.bucketName === 'koms-public'
        ? 'PUBLIC'
        : dto.bucketName === 'organisation-assets' || dto.bucketName === 'tournament-assets'
          ? (dto.visibility ?? 'PUBLIC')
          : (dto.visibility ?? 'PRIVATE');
    if (session.portalRole === PortalRole.STUDENT && visibility === 'PUBLIC') {
      throw new ForbiddenException('Students cannot upload directly to public buckets');
    }

    const scopedDojoId =
      session.portalRole === PortalRole.GRAND_MASTER
        ? (dto.dojoId ?? null)
        : (session.dojoId ?? null);

    if (
      session.portalRole !== PortalRole.GRAND_MASTER &&
      dto.dojoId &&
      dto.dojoId !== session.dojoId
    ) {
      throw new ForbiddenException('Cannot upload media for another dojo');
    }

    const cleanPath = dto.objectPath.replace(/^\/+/, '');
    const media = await this.prismaService.withIdentityContext(
      {
        userId: session.userId,
        portalRole: session.portalRole,
        organisationId: session.organisationId,
        dojoId: scopedDojoId,
      },
      async (tx) => {
        return tx.mediaObject.create({
          data: {
            organisationId: session.organisationId,
            dojoId: scopedDojoId,
            ownerUserId: session.userId,
            bucketName: dto.bucketName,
            objectPath: cleanPath,
            mimeType: dto.mimeType,
            byteSize: BigInt(dto.byteSize),
            visibility,
          },
        });
      },
    );

    const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
    const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
    let signedUploadUrl: string | null = null;
    if (supabaseUrl && serviceRoleKey) {
      const res = await fetch(
        `${supabaseUrl}/storage/v1/object/upload/sign/${dto.bucketName}/${cleanPath}`,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            apikey: serviceRoleKey,
            Authorization: `Bearer ${serviceRoleKey}`,
          },
          body: JSON.stringify({}),
        },
      ).catch(() => null);
      if (res?.ok) {
        const json = (await res.json().catch(() => ({}))) as { url?: string };
        if (json.url) {
          signedUploadUrl = json.url.startsWith('http')
            ? json.url
            : `${supabaseUrl}/storage/v1${json.url}`;
        }
      }
    }

    const publicUrl =
      visibility === 'PUBLIC' && supabaseUrl
        ? `${supabaseUrl}/storage/v1/object/public/${dto.bucketName}/${cleanPath}`
        : null;

    return {
      mediaId: media.id,
      bucketName: media.bucketName,
      objectPath: media.objectPath,
      visibility: media.visibility,
      signedUploadUrl,
      publicUrl,
      storageConfigured: Boolean(supabaseUrl && serviceRoleKey),
    };
  }

  async getSignedDownloadUrl(session: AuthUserSession, mediaId: string) {
    if (!this.prismaService.isConfigured()) {
      throw new ServiceUnavailableException('Database is not configured');
    }

    const media = await this.prismaService.withIdentityContext(
      {
        userId: session.userId,
        portalRole: session.portalRole,
        organisationId: session.organisationId,
        dojoId: session.dojoId,
      },
      async (tx) => {
        return tx.mediaObject.findFirst({
          where: { id: mediaId, organisationId: session.organisationId },
        });
      },
    );

    if (!media) {
      throw new NotFoundException('Media asset not found');
    }

    if (
      media.visibility !== 'PUBLIC' &&
      session.portalRole !== PortalRole.GRAND_MASTER &&
      media.ownerUserId !== session.userId &&
      media.dojoId !== session.dojoId
    ) {
      throw new ForbiddenException('You do not have access to this private media asset');
    }

    const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
    const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
    let signedUrl: string | null = null;
    if (supabaseUrl && serviceRoleKey) {
      const res = await fetch(
        `${supabaseUrl}/storage/v1/object/sign/${media.bucketName}/${media.objectPath}`,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            apikey: serviceRoleKey,
            Authorization: `Bearer ${serviceRoleKey}`,
          },
          body: JSON.stringify({ expiresIn: 120 }),
        },
      ).catch(() => null);
      if (res?.ok) {
        const json = (await res.json().catch(() => ({}))) as { signedURL?: string };
        if (json.signedURL) {
          signedUrl = json.signedURL.startsWith('http')
            ? json.signedURL
            : `${supabaseUrl}/storage/v1${json.signedURL}`;
        }
      }
    }

    return {
      mediaId: media.id,
      bucketName: media.bucketName,
      objectPath: media.objectPath,
      visibility: media.visibility,
      signedUrl,
    };
  }
}
