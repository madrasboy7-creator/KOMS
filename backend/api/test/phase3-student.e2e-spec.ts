import { INestApplication } from '@nestjs/common';
import { Test, TestingModule } from '@nestjs/testing';
import * as request from 'supertest';
import { AppModule } from '../src/app.module';
import { AuthService } from '../src/auth/auth.service';
import { PortalRole } from '../src/auth/portal-role.enum';
import { DatabaseService } from '../src/database/database.service';
import { PrismaService } from '../src/database/prisma.service';
import { configureApp } from '../src/main';
import { StudentService } from '../src/student/student.service';

describe('Phase 3 Student Portal API (e2e)', () => {
  let app: INestApplication;

  const mockAuthService = {
    verifyAccessToken: jest.fn(),
    resolveAuthoritativeSession: jest.fn(),
    loginWithPassword: jest.fn(),
    refreshSession: jest.fn(),
    logout: jest.fn(),
    requestPasswordReset: jest.fn(),
  };

  const mockStudentService = {
    getDashboard: jest.fn(),
    getProfile: jest.fn(),
    updateProfile: jest.fn(),
    getDojo: jest.fn(),
    getQrId: jest.fn(),
    verifyQrId: jest.fn(),
    getAttendance: jest.fn(),
    getAttendanceSummary: jest.fn(),
    getGradings: jest.fn(),
    getAchievements: jest.fn(),
    getCertificates: jest.fn(),
    getCertificateDetail: jest.fn(),
    getCertificateFile: jest.fn(),
    getFees: jest.fn(),
    getFeeHistory: jest.fn(),
    getFeeReceipts: jest.fn(),
    getTournaments: jest.fn(),
    getEvents: jest.fn(),
    getAnnouncements: jest.fn(),
    getAnnouncementDetail: jest.fn(),
    getNotifications: jest.fn(),
    markNotificationRead: jest.fn(),
    markAllNotificationsRead: jest.fn(),
    registerDeviceToken: jest.fn(),
    deactivateDeviceToken: jest.fn(),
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
      .overrideProvider(StudentService)
      .useValue(mockStudentService)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApp(app);
    await app.init();
  });

  afterEach(async () => {
    await app.close();
  });

  it('rejects unauthenticated access to Student Portal endpoints with 401', async () => {
    await request(app.getHttpServer()).get('/api/v1/student/dashboard').expect(401);
  });

  it('rejects non-STUDENT portal role (e.g. MASTER) with 403', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'master-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'master-1',
      fullName: 'Master Sensei',
      email: 'master@koms.org',
      phone: null,
      portalRole: PortalRole.MASTER,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: 'dojo-1',
      dojoName: 'Honbu',
      permissions: ['STUDENT_APPROVE'],
      assignments: [],
    });

    await request(app.getHttpServer())
      .get('/api/v1/student/dashboard')
      .set('Authorization', 'Bearer master-token')
      .expect(403);
  });

  it('rejects restricted fields on PATCH /api/v1/student/profile via ValidationPipe (400)', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'student-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'student-1',
      fullName: 'Student Aarav',
      email: 'aarav@koms.org',
      phone: '+919876543210',
      portalRole: PortalRole.STUDENT,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: 'dojo-1',
      dojoName: 'Honbu',
      permissions: [],
      assignments: [],
    });

    await request(app.getHttpServer())
      .patch('/api/v1/student/profile')
      .set('Authorization', 'Bearer student-token')
      .send({ membershipStatus: 'ACTIVE', dojoId: 'other-dojo' })
      .expect(400);
  });

  it('returns student dashboard and fees for verified active STUDENT', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'student-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'student-1',
      fullName: 'Student Aarav',
      email: 'aarav@koms.org',
      phone: '+919876543210',
      portalRole: PortalRole.STUDENT,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: 'dojo-1',
      dojoName: 'Honbu',
      permissions: [],
      assignments: [],
    });
    mockStudentService.getFees.mockResolvedValue({
      summary: {
        currencyCode: 'INR',
        totalAssessedInr: '1500.00',
        totalPaidInr: '1500.00',
        totalOutstandingInr: '0.00',
        pendingCount: 0,
        latestPaymentDate: null,
      },
      items: [],
      page: 1,
      limit: 20,
      total: 0,
      hasMore: false,
    });

    const response = await request(app.getHttpServer())
      .get('/api/v1/student/fees')
      .set('Authorization', 'Bearer student-token')
      .expect(200);

    expect(response.body.summary.currencyCode).toBe('INR');
    expect(response.body.summary.totalAssessedInr).toBe('1500.00');
  });

  it('serves student dojo, fee receipts, tournaments, and device-token registration', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'student-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'student-1',
      fullName: 'Student Aarav',
      email: 'aarav@koms.org',
      phone: '+919876543210',
      portalRole: PortalRole.STUDENT,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: 'dojo-1',
      dojoName: 'Honbu',
      permissions: [],
      assignments: [],
    });
    mockStudentService.getDojo.mockResolvedValue({
      dojoId: 'dojo-1',
      organisationId: 'org-1',
      organisationName: 'KOMS',
      name: 'Honbu',
      code: 'CHN-01',
      address: '12 Anna Salai',
      city: 'Chennai',
      state: 'TN',
      country: 'India',
      timezone: 'Asia/Kolkata',
      currencyCode: 'INR',
      attendanceGraceMinutes: 15,
      allowPublicRegistration: true,
    });
    mockStudentService.getFeeReceipts.mockResolvedValue({
      items: [],
      page: 1,
      limit: 20,
      total: 0,
      hasMore: false,
    });
    mockStudentService.getTournaments.mockResolvedValue([]);
    mockStudentService.registerDeviceToken.mockResolvedValue({
      id: 'dt-1',
      platform: 'ANDROID',
      isActive: true,
      lastSeenAt: '2026-12-20T05:00:00.000Z',
    });

    await request(app.getHttpServer())
      .get('/api/v1/student/dojo')
      .set('Authorization', 'Bearer student-token')
      .expect(200);

    await request(app.getHttpServer())
      .get('/api/v1/student/fees/receipts')
      .set('Authorization', 'Bearer student-token')
      .expect(200);

    await request(app.getHttpServer())
      .get('/api/v1/student/tournaments')
      .set('Authorization', 'Bearer student-token')
      .expect(200);

    await request(app.getHttpServer())
      .post('/api/v1/student/notifications/device-tokens')
      .set('Authorization', 'Bearer student-token')
      .send({ platform: 'ANDROID', fcmToken: '' })
      .expect(400);

    await request(app.getHttpServer())
      .post('/api/v1/student/notifications/device-tokens')
      .set('Authorization', 'Bearer student-token')
      .send({ platform: 'ANDROID', fcmToken: 'valid-fcm-token-12345' })
      .expect(201);
  });
});
