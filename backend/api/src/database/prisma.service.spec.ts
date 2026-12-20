import { ConfigService } from '@nestjs/config';
import { DatabaseService } from './database.service';
import { PrismaService } from './prisma.service';

describe('DatabaseService & PrismaService', () => {
  it('reports not_configured when DATABASE_URL is absent', async () => {
    const configService = { get: jest.fn().mockReturnValue(undefined) } as unknown as ConfigService;
    const prismaService = new PrismaService(configService);
    const databaseService = new DatabaseService(prismaService);

    expect(prismaService.isConfigured()).toBe(false);
    const status = await databaseService.checkConnectivity();
    expect(status.connected).toBe(false);
    expect(status.status).toBe('not_configured');
  });

  it('reports up when Prisma queryRaw succeeds', async () => {
    const fakePrisma = {
      isConfigured: jest.fn().mockReturnValue(true),
      $queryRaw: jest.fn().mockResolvedValue([{ '?column?': 1 }]),
    } as unknown as PrismaService;
    const databaseService = new DatabaseService(fakePrisma);

    const status = await databaseService.checkConnectivity();
    expect(status.connected).toBe(true);
    expect(status.status).toBe('up');
  });

  it('reports down with a sanitised detail when Prisma queryRaw throws', async () => {
    const fakePrisma = {
      isConfigured: jest.fn().mockReturnValue(true),
      $queryRaw: jest.fn().mockRejectedValue(new Error('Connection refused')),
    } as unknown as PrismaService;
    const databaseService = new DatabaseService(fakePrisma);

    const status = await databaseService.checkConnectivity();
    expect(status.connected).toBe(false);
    expect(status.status).toBe('down');
    expect(status.detail).toBe('PostgreSQL connectivity check failed');
    expect(status.detail).not.toContain('Connection refused');
  });
});
