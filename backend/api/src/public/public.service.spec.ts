import { BadRequestException, ConflictException, NotFoundException } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';
import { PublicService } from './public.service';

describe('PublicService', () => {
  let mockTx: Record<string, any>;
  let mockPrismaService: Partial<PrismaService>;
  let service: PublicService;

  beforeEach(() => {
    mockTx = {
      organisation: { findMany: jest.fn(), findFirst: jest.fn() },
      dojo: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      event: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      tournament: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      announcement: { count: jest.fn(), findMany: jest.fn() },
      karateStyle: { findMany: jest.fn() },
      publicCategory: { findMany: jest.fn() },
      publicContentPage: { findMany: jest.fn() },
      studentApplication: { create: jest.fn(), findFirst: jest.fn() },
      mediaObject: { count: jest.fn(), findMany: jest.fn() },
      masterAuthorisation: { findFirst: jest.fn(), findUnique: jest.fn(), count: jest.fn().mockResolvedValue(0), create: jest.fn() },
      masterApprovalHistory: { create: jest.fn() },
      profile: { findUnique: jest.fn(), create: jest.fn() },
      userRoleAssignment: { findMany: jest.fn().mockResolvedValue([]) },
      notification: { create: jest.fn().mockResolvedValue({ id: 'n1' }) },
      notificationOutbox: { create: jest.fn() },
    };

    mockPrismaService = {
      isConfigured: jest.fn().mockReturnValue(true),
      withIdentityContext: jest.fn((_ctx, fn) => fn(mockTx as any)) as unknown as PrismaService['withIdentityContext'],
    };

    service = new PublicService(mockPrismaService as PrismaService);
  });

  it('executes public dojo listing under PUBLIC RLS identity context', async () => {
    mockTx.dojo.count.mockResolvedValue(1);
    mockTx.dojo.findMany.mockResolvedValue([
      {
        id: 'dojo-1',
        organisationId: 'org-1',
        name: 'Honbu Dojo',
        code: 'CHN-01',
        address: '12 Anna Salai',
        city: 'Chennai',
        state: 'Tamil Nadu',
        country: 'India',
        organisation: {
          id: 'org-1',
          name: 'KOMS India',
          karateStyles: [{ id: 's-1', name: 'Shotokan', code: 'SHOTO', description: 'Traditional' }],
        },
      },
    ]);

    const result = await service.listDojos({ page: 1, limit: 20 });
    expect(mockPrismaService.withIdentityContext).toHaveBeenCalledWith(
      { portalRole: PortalRole.PUBLIC },
      expect.any(Function),
    );
    expect(result.total).toBe(1);
    expect(result.items[0].name).toBe('Honbu Dojo');
  });

  it('throws NotFoundException when public dojo does not exist', async () => {
    mockTx.dojo.findFirst.mockResolvedValue(null);

    await expect(service.getDojoDetail('11111111-1111-4111-8111-111111111111')).rejects.toThrow(
      NotFoundException,
    );
  });

  it('requires guardianName when applicant dateOfBirth indicates a minor', async () => {
    const recentMinorYear = new Date().getUTCFullYear() - 12;
    await expect(
      service.submitStudentApplication({
        dojoId: '11111111-1111-4111-8111-111111111111',
        applicantName: 'Young Karateka',
        applicantEmail: 'young@example.com',
        applicantPhone: '+919876543210',
        dateOfBirth: `${recentMinorYear}-05-10`,
      }),
    ).rejects.toThrow(BadRequestException);
  });

  it('creates PENDING application and returns acknowledgement without activating membership', async () => {
    mockTx.dojo.findFirst.mockResolvedValue({
      id: '11111111-1111-4111-8111-111111111111',
      name: 'Honbu Dojo',
      organisationId: '22222222-2222-4222-8222-222222222222',
    });
    mockTx.studentApplication.create.mockResolvedValue({
      id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      organisationId: '22222222-2222-4222-8222-222222222222',
      dojoId: '11111111-1111-4111-8111-111111111111',
      applicantName: 'Aarav Kumar',
      applicantEmail: 'aarav@example.com',
      status: 'PENDING',
      submittedAt: new Date('2026-12-16T10:00:00.000Z'),
    });

    const ack = await service.submitStudentApplication({
      dojoId: '11111111-1111-4111-8111-111111111111',
      applicantName: 'Aarav Kumar',
      applicantEmail: 'aarav@example.com',
      applicantPhone: '+919876543210',
      dateOfBirth: '2000-01-15',
    });

    expect(ack.status).toBe('PENDING');
    expect(ack.referenceCode).toBe('KOMS-APP-AAAAAAAA');
    expect(ack.dojoName).toBe('Honbu Dojo');
  });

  it('maps duplicate pending application constraint violation to 409 Conflict', async () => {
    mockTx.dojo.findFirst.mockResolvedValue({
      id: '11111111-1111-4111-8111-111111111111',
      name: 'Honbu Dojo',
      organisationId: '22222222-2222-4222-8222-222222222222',
    });
    mockTx.studentApplication.create.mockRejectedValue(
      new Prisma.PrismaClientKnownRequestError('Duplicate key', {
        code: 'P2002',
        clientVersion: '6.19.3',
      }),
    );

    await expect(
      service.submitStudentApplication({
        dojoId: '11111111-1111-4111-8111-111111111111',
        applicantName: 'Aarav Kumar',
        applicantEmail: 'aarav@example.com',
        applicantPhone: '+919876543210',
      }),
    ).rejects.toThrow(ConflictException);
  });

  it('sorts public dojos by Haversine distance when sort=nearest and coordinates are provided', async () => {
    mockTx.dojo.findMany.mockResolvedValue([
      {
        id: 'dojo-far',
        organisationId: 'org-1',
        name: 'Velachery Dojo',
        code: 'CHN-VEL',
        address: 'Velachery Main Rd',
        area: 'Velachery',
        city: 'Chennai',
        district: 'Chennai',
        state: 'Tamil Nadu',
        pinCode: '600042',
        country: 'India',
        latitude: 12.9756,
        longitude: 80.2207,
        entryFeeInr: 1000,
        monthlyFeeInr: 1500,
        roleAssignments: [{ user: { fullName: 'Sensei Kumar' } }],
        organisation: { id: 'org-1', name: 'KOMS India', karateStyles: [] },
      },
      {
        id: 'dojo-near',
        organisationId: 'org-1',
        name: 'Anna Nagar Dojo',
        code: 'CHN-ANN',
        address: '2nd Ave',
        area: 'Anna Nagar',
        city: 'Chennai',
        district: 'Chennai',
        state: 'Tamil Nadu',
        pinCode: '600040',
        country: 'India',
        latitude: 13.085,
        longitude: 80.2101,
        entryFeeInr: 800,
        monthlyFeeInr: 1200,
        roleAssignments: [{ user: { fullName: 'Sensei Arun' } }],
        organisation: { id: 'org-1', name: 'KOMS India', karateStyles: [] },
      },
    ]);

    const result = await service.listDojos({
      page: 1,
      limit: 20,
      lat: 13.0827,
      lng: 80.2707,
      sort: 'nearest',
    });

    expect(result.total).toBe(2);
    expect(result.items[0].id).toBe('dojo-near');
    expect(result.items[0].distanceKm).toBeLessThan(result.items[1].distanceKm!);
    expect(result.items[0].masterName).toBe('Sensei Arun');
  });

  it('returns public dojo detail with master profile and published fees', async () => {
    mockTx.dojo.findFirst.mockResolvedValue({
      id: 'dojo-1',
      organisationId: 'org-1',
      name: 'Mass Dragon Dojo',
      code: 'MDD-01',
      address: '12 Main St',
      area: 'Adyar',
      city: 'Chennai',
      district: 'Chennai',
      state: 'Tamil Nadu',
      pinCode: '600020',
      country: 'India',
      latitude: 13.0012,
      longitude: 80.2565,
      contactNumber: '+919876543210',
      email: 'adyar@koms.in',
      trainingInfo: 'Mon-Sat 6:00 AM - 8:00 AM',
      entryFeeInr: 1500,
      monthlyFeeInr: 1200,
      roleAssignments: [{ user: { id: 'user-m1', fullName: 'Sensei Raja', avatarUrl: null } }],
      organisation: { id: 'org-1', name: 'KOMS India', karateStyles: [] },
      events: [],
    });
    mockTx.masterAuthorisation.findFirst.mockResolvedValue({
      qualification: '5th Dan Shorin-Ryu',
      experienceYears: 18,
      trainedUnder: 'Hanshi Sensei',
      achievements: 'National Kata Gold',
    });

    const detail = await service.getDojoDetail('dojo-1');
    expect(detail.entryFeeInr).toBe(1500);
    expect(detail.monthlyFeeInr).toBe(1200);
    expect(detail.master?.fullName).toBe('Sensei Raja');
    expect(detail.master?.rank).toBe('5th Dan Shorin-Ryu');
    expect(detail.master?.experienceYears).toBe(18);
  });

  it('queries only PUBLIC visibility media objects for public gallery', async () => {
    mockTx.mediaObject.count.mockResolvedValue(1);
    mockTx.mediaObject.findMany.mockResolvedValue([
      {
        id: 'media-1',
        organisationId: 'org-1',
        dojoId: 'dojo-1',
        dojo: { name: 'Mass Dragon Dojo' },
        bucketName: 'koms-public',
        objectPath: 'gallery/annual_camp_2026.jpg',
        mimeType: 'image/jpeg',
        createdAt: new Date('2026-12-20T10:00:00.000Z'),
      },
    ]);

    const gallery = await service.listGallery({ page: 1, limit: 20 });
    expect(mockTx.mediaObject.count).toHaveBeenCalledWith({
      where: { visibility: 'PUBLIC', organisation: { isActive: true } },
    });
    expect(gallery.total).toBe(1);
    expect(gallery.items[0].title).toBe('annual camp 2026');
    expect(gallery.items[0].dojoName).toBe('Mass Dragon Dojo');
  });

  it('lists active karate styles and published public announcements', async () => {
    mockTx.karateStyle.findMany.mockResolvedValue([
      { id: 'style-1', name: 'Shorin-Ryu Matsubayashi', code: 'SHORIN', description: 'Traditional' },
    ]);
    mockTx.announcement.count.mockResolvedValue(1);
    mockTx.announcement.findMany.mockResolvedValue([
      {
        id: 'ann-1',
        organisationId: 'org-1',
        dojoId: null,
        dojo: null,
        title: 'Annual Camp 2026',
        body: 'Open for all approved branches',
        publishedAt: new Date('2026-12-20T09:00:00.000Z'),
        expiresAt: null,
      },
    ]);

    const styles = await service.listStyles();
    const announcements = await service.listAnnouncements({ page: 1, limit: 20 });
    expect(styles[0].code).toBe('SHORIN');
    expect(announcements.total).toBe(1);
    expect(announcements.items[0].title).toBe('Annual Camp 2026');
  });

  it('submits a transfer request for an authenticated existing student without creating a new identity', async () => {
    mockTx.dojo.findFirst.mockResolvedValue({
      id: 'dojo-target',
      name: 'Ranga Nagar Dojo',
      organisationId: 'org-1',
    });
    mockTx.studentApplication.findFirst.mockResolvedValue(null);
    mockTx.studentApplication.create.mockResolvedValue({
      id: 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
      organisationId: 'org-1',
      dojoId: 'dojo-target',
      applicantName: 'Aarav Kumar',
      applicantEmail: 'aarav@example.com',
      submittedAt: new Date('2026-12-21T10:00:00.000Z'),
    });

    const ack = await service.submitTransferRequest(
      {
        userId: 'user-s1',
        fullName: 'Aarav Kumar',
        email: 'aarav@example.com',
        phone: '+919876543210',
        portalRole: PortalRole.STUDENT,
        organisationId: 'org-1',
        organisationName: 'KOMS India',
        dojoId: 'dojo-old',
        dojoName: 'Honbu Dojo',
        permissions: [],
        assignments: [],
      },
      { targetDojoId: 'dojo-target', reason: 'Relocated closer to Ranga Nagar' },
    );

    expect(ack.referenceCode).toBe('KOMS-TRF-BBBBBBBB');
    expect(ack.status).toBe('PENDING');
    expect(ack.dojoName).toBe('Ranga Nagar Dojo');
  });

  it('serves publishedConfig snapshot in getPublishedCms so uncommitted drafts never leak live', async () => {
    mockTx.publicContentPage.findMany.mockResolvedValue([
      {
        pageKey: 'home',
        title: 'DRAFT TITLE DO NOT LEAK',
        subtitle: 'DRAFT SUBTITLE',
        version: 2,
        publishedAt: new Date('2026-12-22T00:00:00Z'),
        publishedConfig: {
          title: 'LIVE PUBLISHED TITLE',
          subtitle: 'LIVE SUBTITLE',
          config: { motto: 'Discipline' },
          sections: [
            { sectionKey: 'hero', sectionType: 'HERO', title: 'Live Hero', sortOrder: 0, isVisible: true, config: { body: 'Live' } },
          ],
        },
        sections: [
          { sectionKey: 'hero', sectionType: 'HERO', title: 'Draft Hero', sortOrder: 0, config: { body: 'Draft' } },
        ],
      },
    ]);

    const res = await service.getPublishedCms();
    expect(res.pages[0].title).toBe('LIVE PUBLISHED TITLE');
    expect(res.pages[0].sections[0].title).toBe('Live Hero');
  });

  it('stores public Master signup application strictly as PENDING with inactive profile and no role granted', async () => {
    mockTx.organisation.findFirst.mockResolvedValue({ id: 'org-1' });
    mockTx.profile.findUnique.mockResolvedValue(null);
    mockTx.masterAuthorisation.create.mockResolvedValue({
      id: 'auth-new',
      createdAt: new Date('2026-12-23T00:00:00Z'),
    });

    const ack = await service.submitMasterApplication({
      fullName: 'Sensei Arun',
      email: 'arun@dojo.in',
      phone: '+919876543210',
      dojoName: 'Anna Nagar Dojo',
      dojoAddress: 'Chennai',
    });

    expect(ack.status).toBe('PENDING');
    expect(ack.applicationCode).toBe('APP-MASTER-000001');
    expect(mockTx.profile.create).toHaveBeenCalledWith(expect.objectContaining({
      data: expect.objectContaining({ isActive: false }),
    }));
  });
});
