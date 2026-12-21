import { ForbiddenException } from '@nestjs/common';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { MediaService } from './media.service';

describe('MediaService', () => {
  let mockTx: Record<string, any>;
  let service: MediaService;

  const studentSession: AuthUserSession = {
    userId: 'user-s1',
    fullName: 'Student One',
    email: 's1@koms.in',
    phone: null,
    portalRole: PortalRole.STUDENT,
    organisationId: 'org-1',
    organisationName: 'KOMS India',
    dojoId: 'dojo-1',
    dojoName: 'Honbu',
    permissions: [],
    assignments: [],
  };

  const masterSession: AuthUserSession = {
    ...studentSession,
    userId: 'user-m1',
    portalRole: PortalRole.MASTER,
  };

  beforeEach(() => {
    mockTx = {
      mediaObject: {
        create: jest.fn().mockImplementation(({ data }) => Promise.resolve({ id: 'media-1', ...data })),
        findFirst: jest.fn(),
      },
    };
    const prisma = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) => fn(mockTx)),
    } as unknown as PrismaService;
    service = new MediaService(prisma);
  });

  it('blocks students from uploading to public buckets', async () => {
    await expect(
      service.createSignedUpload(studentSession, {
        bucketName: 'koms-public',
        objectPath: 'hack.jpg',
        mimeType: 'image/jpeg',
        byteSize: 1000,
      }),
    ).rejects.toThrow(ForbiddenException);
  });

  it('blocks Master from uploading or reading media for another dojo', async () => {
    await expect(
      service.createSignedUpload(masterSession, {
        bucketName: 'koms-public',
        objectPath: 'other.jpg',
        mimeType: 'image/jpeg',
        byteSize: 1000,
        dojoId: 'dojo-other',
      }),
    ).rejects.toThrow(ForbiddenException);

    mockTx.mediaObject.findFirst.mockResolvedValue({
      id: 'media-other',
      organisationId: 'org-1',
      dojoId: 'dojo-other',
      ownerUserId: 'user-other',
      bucketName: 'koms-private',
      objectPath: 'secret.pdf',
      visibility: 'PRIVATE',
    });

    await expect(service.getSignedDownloadUrl(masterSession, 'media-other')).rejects.toThrow(
      ForbiddenException,
    );
  });

  it('creates MediaObject record under owner dojo scope', async () => {
    const res = await service.createSignedUpload(masterSession, {
      bucketName: 'koms-public',
      objectPath: 'dojos/ranga/cover.jpg',
      mimeType: 'image/jpeg',
      byteSize: 2048,
      visibility: 'PUBLIC',
    });

    expect(res.mediaId).toBe('media-1');
    expect(res.visibility).toBe('PUBLIC');
    expect(mockTx.mediaObject.create).toHaveBeenCalledTimes(1);
  });
});
