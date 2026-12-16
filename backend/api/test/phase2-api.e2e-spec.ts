import { INestApplication } from '@nestjs/common';
import { Test, TestingModule } from '@nestjs/testing';
import * as request from 'supertest';
import { AppModule } from '../src/app.module';
import { AuthService } from '../src/auth/auth.service';
import { PortalRole } from '../src/auth/portal-role.enum';
import { DatabaseService } from '../src/database/database.service';
import { PrismaService } from '../src/database/prisma.service';
import { configureApp } from '../src/main';
import { PublicService } from '../src/public/public.service';

describe('Phase 2 Auth & Public Portal API (e2e)', () => {
  let app: INestApplication;

  const mockAuthService = {
    verifyAccessToken: jest.fn(),
    resolveAuthoritativeSession: jest.fn(),
    loginWithPassword: jest.fn(),
    refreshSession: jest.fn(),
    logout: jest.fn(),
    requestPasswordReset: jest.fn(),
  };

  const mockPublicService = {
    getHome: jest.fn(),
    listDojos: jest.fn(),
    getDojoDetail: jest.fn(),
    listEvents: jest.fn(),
    getEventDetail: jest.fn(),
    listTournaments: jest.fn(),
    getTournamentDetail: jest.fn(),
    submitStudentApplication: jest.fn(),
  };

  const mockPrismaService = {
    isConfigured: jest.fn().mockReturnValue(false),
    onModuleInit: jest.fn().mockResolvedValue(undefined),
    onModuleDestroy: jest.fn().mockResolvedValue(undefined),
  };

  const mockDatabaseService = {
    checkConnectivity: jest.fn(),
  };

  beforeEach(async () => {
    jest.clearAllMocks();

    const moduleFixture: TestingModule = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(PrismaService)
      .useValue(mockPrismaService)
      .overrideProvider(DatabaseService)
      .useValue(mockDatabaseService)
      .overrideProvider(AuthService)
      .useValue(mockAuthService)
      .overrideProvider(PublicService)
      .useValue(mockPublicService)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApp(app);
    await app.init();
  });

  afterEach(async () => {
    await app.close();
  });

  it('GET /api/v1/auth/me returns 401 when Authorization header is missing', async () => {
    await request(app.getHttpServer()).get('/api/v1/auth/me').expect(401);
  });

  it('GET /api/v1/auth/me returns backend-authoritative session when Bearer token is valid', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'user-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'user-1',
      fullName: 'Sensei Arjun',
      email: 'master@koms.org',
      phone: null,
      portalRole: PortalRole.MASTER,
      organisationId: 'org-1',
      organisationName: 'KOMS India',
      dojoId: 'dojo-1',
      dojoName: 'Honbu',
      permissions: ['STUDENT_APPROVE'],
      assignments: [],
    });

    const response = await request(app.getHttpServer())
      .get('/api/v1/auth/me')
      .set('Authorization', 'Bearer valid-jwt')
      .expect(200);

    expect(response.body.portalRole).toBe('MASTER');
    expect(response.body.dojoId).toBe('dojo-1');
  });

  it('GET /api/v1/public/dojos succeeds without authentication', async () => {
    mockPublicService.listDojos.mockResolvedValue({
      items: [],
      page: 1,
      limit: 20,
      total: 0,
      hasMore: false,
    });

    const response = await request(app.getHttpServer())
      .get('/api/v1/public/dojos')
      .expect(200);

    expect(response.body.items).toEqual([]);
  });

  it('POST /api/v1/public/applications validates input and returns 201 PENDING acknowledgement', async () => {
    await request(app.getHttpServer())
      .post('/api/v1/public/applications')
      .send({ dojoId: 'not-a-uuid', applicantName: '', applicantEmail: 'bad' })
      .expect(400);

    mockPublicService.submitStudentApplication.mockResolvedValue({
      applicationId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      referenceCode: 'KOMS-APP-AAAAAAAA',
      organisationId: '22222222-2222-4222-8222-222222222222',
      dojoId: '11111111-1111-4111-8111-111111111111',
      dojoName: 'Honbu Dojo',
      applicantName: 'Aarav Kumar',
      applicantEmail: 'aarav@example.com',
      status: 'PENDING',
      submittedAt: '2026-12-16T10:00:00.000Z',
      message: 'Pending Dojo Master approval',
    });

    const response = await request(app.getHttpServer())
      .post('/api/v1/public/applications')
      .send({
        dojoId: '11111111-1111-4111-8111-111111111111',
        applicantName: 'Aarav Kumar',
        applicantEmail: 'aarav@example.com',
        applicantPhone: '+919876543210',
      })
      .expect(201);

    expect(response.body.status).toBe('PENDING');
    expect(response.body.referenceCode).toBe('KOMS-APP-AAAAAAAA');
  });
});
