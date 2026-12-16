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
      organisation: { findMany: jest.fn() },
      dojo: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      event: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      tournament: { count: jest.fn(), findMany: jest.fn(), findFirst: jest.fn() },
      announcement: { findMany: jest.fn() },
      studentApplication: { create: jest.fn() },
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
});
