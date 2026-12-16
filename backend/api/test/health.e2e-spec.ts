import { INestApplication } from '@nestjs/common';
import { Test, TestingModule } from '@nestjs/testing';
import * as request from 'supertest';
import { AppModule } from '../src/app.module';
import { DatabaseService } from '../src/database/database.service';
import { PrismaService } from '../src/database/prisma.service';
import { configureApp } from '../src/main';

describe('Health endpoints (e2e)', () => {
  let app: INestApplication;
  const mockDatabaseService = {
    checkConnectivity: jest.fn(),
  };
  const mockPrismaService = {
    isConfigured: jest.fn().mockReturnValue(false),
    onModuleInit: jest.fn().mockResolvedValue(undefined),
    onModuleDestroy: jest.fn().mockResolvedValue(undefined),
  };

  beforeEach(async () => {
    mockDatabaseService.checkConnectivity.mockReset();

    const moduleFixture: TestingModule = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(PrismaService)
      .useValue(mockPrismaService)
      .overrideProvider(DatabaseService)
      .useValue(mockDatabaseService)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApp(app);
    await app.init();
  });

  afterEach(async () => {
    await app.close();
  });

  it('GET /api/v1/health/live returns 200', async () => {
    const response = await request(app.getHttpServer()).get('/api/v1/health/live').expect(200);

    expect(response.body.status).toBe('ok');
    expect(response.body.service).toBe('koms-api');
    expect(response.body.version).toBe('v1');
  });

  it('GET /api/v1/health/ready returns 200 when database connectivity succeeds', async () => {
    mockDatabaseService.checkConnectivity.mockResolvedValue({
      connected: true,
      status: 'up',
      detail: 'PostgreSQL endpoint reachable',
    });

    const response = await request(app.getHttpServer()).get('/api/v1/health/ready').expect(200);

    expect(response.body.status).toBe('ready');
    expect(response.body.checks.database.status).toBe('up');
  });

  it('GET /api/v1/health/ready returns 503 when database is unavailable', async () => {
    mockDatabaseService.checkConnectivity.mockResolvedValue({
      connected: false,
      status: 'not_configured',
      detail: 'DATABASE_URL is not configured',
    });

    const response = await request(app.getHttpServer()).get('/api/v1/health/ready').expect(503);

    expect(response.body.success).toBe(false);
    expect(response.body.statusCode).toBe(503);
    expect(response.body.details.checks.database.status).toBe('not_configured');
  });
});
