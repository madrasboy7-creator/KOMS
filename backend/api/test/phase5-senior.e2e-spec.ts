import { ForbiddenException, INestApplication } from '@nestjs/common';
import { Test, TestingModule } from '@nestjs/testing';
import * as request from 'supertest';
import { AppModule } from '../src/app.module';
import { AuthService } from '../src/auth/auth.service';
import { PortalRole } from '../src/auth/portal-role.enum';
import { DatabaseService } from '../src/database/database.service';
import { PrismaService } from '../src/database/prisma.service';
import { configureApp } from '../src/main';
import { MasterService } from '../src/master/master.service';
import { SeniorService } from '../src/senior/senior.service';

describe('Phase 5 Senior Portal & Master Enhancements API (e2e)', () => {
  let app: INestApplication;
  const dojoAId = '33333333-3333-4333-8333-333333333333';

  const mockAuthService = {
    verifyAccessToken: jest.fn(),
    resolveAuthoritativeSession: jest.fn(),
    loginWithPassword: jest.fn(),
    refreshSession: jest.fn(),
    logout: jest.fn(),
    requestPasswordReset: jest.fn(),
  };

  const mockMasterService = {
    requestCorrection: jest.fn(),
    listEventRegistrations: jest.fn(),
  };

  const mockSeniorService = {
    getDashboard: jest.fn(),
    listStudents: jest.fn(),
    rejectApplication: jest.fn(),
    createEvent: jest.fn(),
  };

  const mockPrismaService = {
    isConfigured: jest.fn().mockReturnValue(false),
    onModuleInit: jest.fn().mockResolvedValue(undefined),
    onModuleDestroy: jest.fn().mockResolvedValue(undefined),
  };

  const mockDatabaseService = {
    checkConnectivity: jest.fn(),
  };

  const seniorSession = {
    userId: 'sen-1',
    fullName: 'Senpai Vikram',
    email: 'senior@koms.org',
    phone: null,
    portalRole: PortalRole.SENIOR,
    organisationId: 'org-1',
    organisationName: 'KOMS India',
    dojoId: dojoAId,
    dojoName: 'Chennai Honbu',
    permissions: [],
    assignments: [],
  };

  const masterSession = {
    userId: 'master-1',
    fullName: 'Sensei Arjun',
    email: 'master@koms.org',
    phone: null,
    portalRole: PortalRole.MASTER,
    organisationId: 'org-1',
    organisationName: 'KOMS India',
    dojoId: dojoAId,
    dojoName: 'Chennai Honbu',
    permissions: [],
    assignments: [],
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
      .overrideProvider(MasterService)
      .useValue(mockMasterService)
      .overrideProvider(SeniorService)
      .useValue(mockSeniorService)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApp(app);
    await app.init();
  });

  afterEach(async () => {
    await app.close();
  });

  it('rejects unauthenticated access to Senior endpoints with 401', async () => {
    await request(app.getHttpServer()).get('/api/v1/senior/dashboard').expect(401);
  });

  it('rejects STUDENT role from Senior endpoints with 403', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'stu-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      ...seniorSession,
      userId: 'stu-1',
      portalRole: PortalRole.STUDENT,
    });

    await request(app.getHttpServer())
      .get('/api/v1/senior/dashboard')
      .set('Authorization', 'Bearer stu-jwt')
      .expect(403);
  });

  it('returns Senior dashboard with active granted permissions list', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'sen-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue(seniorSession);
    mockSeniorService.getDashboard.mockResolvedValue({
      senior: { userId: 'sen-1', fullName: 'Senpai Vikram', email: 'senior@koms.org' },
      dojo: {
        id: dojoAId,
        organisationId: 'org-1',
        organisationName: 'KOMS India',
        name: 'Chennai Honbu',
        code: 'CHN-01',
        city: 'Chennai',
        state: 'TN',
        country: 'India',
      },
      grantedPermissions: ['ATTENDANCE_VIEW', 'ATTENDANCE_MARK'],
      statistics: {
        pendingApplications: 0,
        activeStudents: 22,
        todayAttendanceSessions: 1,
        pendingFeeAssessments: 0,
      },
    });

    const response = await request(app.getHttpServer())
      .get('/api/v1/senior/dashboard')
      .set('Authorization', 'Bearer sen-jwt')
      .expect(200);

    expect(response.body.grantedPermissions).toEqual(['ATTENDANCE_VIEW', 'ATTENDANCE_MARK']);
  });

  it('enforces 403 immediately when Senior lacks or loses permission grant', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'sen-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue(seniorSession);
    mockSeniorService.listStudents.mockRejectedValue(
      new ForbiddenException('Missing required Senior permission: STUDENT_VIEW'),
    );

    await request(app.getHttpServer())
      .get('/api/v1/senior/students')
      .set('Authorization', 'Bearer sen-jwt')
      .expect(403);
  });

  it('blocks Senior from granting permissions or assigning another Senior via Master routes (403)', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'sen-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue(seniorSession);

    await request(app.getHttpServer())
      .put(`/api/v1/dojo/${dojoAId}/seniors/22222222-1111-4111-8111-111111111111/permissions`)
      .set('Authorization', 'Bearer sen-jwt')
      .send({ permissionCodes: ['STUDENT_VIEW'] })
      .expect(403);

    await request(app.getHttpServer())
      .post(`/api/v1/dojo/${dojoAId}/seniors/assign`)
      .set('Authorization', 'Bearer sen-jwt')
      .send({ email: 'another@koms.org' })
      .expect(403);
  });

  it('supports Senior rejectApplication and createEvent endpoints', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'sen-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue(seniorSession);
    mockSeniorService.rejectApplication.mockResolvedValue({
      applicationId: '44444444-4444-4444-8444-444444444444',
      status: 'REJECTED',
      message: 'Application rejected.',
    });
    mockSeniorService.createEvent.mockResolvedValue({
      id: 'evt-new',
      title: 'Kumite Workshop',
      eventType: 'WORKSHOP',
      startsAt: '2026-12-26T09:00:00.000Z',
      endsAt: '2026-12-26T12:00:00.000Z',
      isPublic: true,
      registrationCount: 0,
    });

    const rej = await request(app.getHttpServer())
      .post('/api/v1/senior/applications/44444444-4444-4444-8444-444444444444/reject')
      .set('Authorization', 'Bearer sen-jwt')
      .send({ reason: 'Missing parent ID' })
      .expect(200);
    expect(rej.body.status).toBe('REJECTED');

    const ev = await request(app.getHttpServer())
      .post('/api/v1/senior/events')
      .set('Authorization', 'Bearer sen-jwt')
      .send({
        title: 'Kumite Workshop',
        eventType: 'WORKSHOP',
        startsAt: '2026-12-26T09:00:00.000Z',
        endsAt: '2026-12-26T12:00:00.000Z',
        isPublic: true,
      })
      .expect(201);
    expect(ev.body.id).toBe('evt-new');
  });

  it('supports Master request-correction and event participant viewer endpoints', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'master-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue(masterSession);
    mockMasterService.requestCorrection.mockResolvedValue({
      applicationId: '44444444-4444-4444-8444-444444444444',
      status: 'NEEDS_CORRECTION',
      message: 'Correction request recorded and applicant notified.',
    });
    mockMasterService.listEventRegistrations.mockResolvedValue([
      {
        registrationId: 'reg-1',
        membershipId: 'mem-1',
        membershipNumber: 'KOMS-CHN-001',
        studentName: 'Aarav',
        status: 'REGISTERED',
        registeredAt: '2026-12-18T05:00:00.000Z',
      },
    ]);

    const corr = await request(app.getHttpServer())
      .post(`/api/v1/dojo/${dojoAId}/applications/44444444-4444-4444-8444-444444444444/request-correction`)
      .set('Authorization', 'Bearer master-jwt')
      .send({ notes: 'Please attach medical certificate' })
      .expect(200);
    expect(corr.body.status).toBe('NEEDS_CORRECTION');

    const regs = await request(app.getHttpServer())
      .get(`/api/v1/dojo/${dojoAId}/events/55555555-5555-4555-8555-555555555555/registrations`)
      .set('Authorization', 'Bearer master-jwt')
      .expect(200);
    expect(regs.body).toHaveLength(1);
    expect(regs.body[0].studentName).toBe('Aarav');
  });
});
