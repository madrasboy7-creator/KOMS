import { INestApplication } from '@nestjs/common';
import { Test, TestingModule } from '@nestjs/testing';
import * as request from 'supertest';
import { AppModule } from '../src/app.module';
import { AuthService } from '../src/auth/auth.service';
import { PortalRole } from '../src/auth/portal-role.enum';
import { DatabaseService } from '../src/database/database.service';
import { PrismaService } from '../src/database/prisma.service';
import { configureApp } from '../src/main';
import { MasterService } from '../src/master/master.service';

describe('Phase 4 Master Portal API (e2e)', () => {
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
    getDashboard: jest.fn(),
    listApplications: jest.fn(),
    getApplicationDetail: jest.fn(),
    approveApplication: jest.fn(),
    rejectApplication: jest.fn(),
    listStudents: jest.fn(),
    getStudentDetail: jest.fn(),
    updateStudentMembership: jest.fn(),
    listSeniors: jest.fn(),
    assignSenior: jest.fn(),
    revokeSenior: jest.fn(),
    getPermissionCatalog: jest.fn(),
    updateSeniorPermissions: jest.fn(),
    listAttendanceSessions: jest.fn(),
    createAttendanceSession: jest.fn(),
    getAttendanceSessionDetail: jest.fn(),
    markAttendance: jest.fn(),
    qrCheckIn: jest.fn(),
    getGradingOverview: jest.fn(),
    recordGrading: jest.fn(),
    listAchievements: jest.fn(),
    awardAchievement: jest.fn(),
    listCertificates: jest.fn(),
    issueCertificate: jest.fn(),
    listFeeTypes: jest.fn(),
    createFeeType: jest.fn(),
    listFeeAssessments: jest.fn(),
    createFeeAssessment: jest.fn(),
    recordManualFeePayment: jest.fn(),
    getFeeHistory: jest.fn(),
    listEvents: jest.fn(),
    createEvent: jest.fn(),
    updateEvent: jest.fn(),
    listTournaments: jest.fn(),
    createTournament: jest.fn(),
    getTournamentDetail: jest.fn(),
    addTournamentCategory: jest.fn(),
    registerTournamentParticipant: jest.fn(),
    assignJudgeSlot: jest.fn(),
    submitJudgeScore: jest.fn(),
    getDojoReports: jest.fn(),
    listAnnouncements: jest.fn(),
    createAnnouncement: jest.fn(),
    getDojoSettings: jest.fn(),
    updateDojoSettings: jest.fn(),
    listAuditLogs: jest.fn(),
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
      .overrideProvider(MasterService)
      .useValue(mockMasterService)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApp(app);
    await app.init();
  });

  afterEach(async () => {
    await app.close();
  });

  it('rejects unauthenticated access to Master endpoints with 401', async () => {
    await request(app.getHttpServer()).get(`/api/v1/dojo/${dojoAId}/dashboard`).expect(401);
  });

  it('rejects STUDENT role from Master endpoints with 403', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'stu-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'stu-1',
      fullName: 'Student',
      email: 'stu@koms.org',
      phone: null,
      portalRole: PortalRole.STUDENT,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: dojoAId,
      dojoName: 'Honbu',
      permissions: [],
      assignments: [],
    });

    await request(app.getHttpServer())
      .get(`/api/v1/dojo/${dojoAId}/dashboard`)
      .set('Authorization', 'Bearer stu-jwt')
      .expect(403);
  });

  it('validates rejection reason on POST /applications/:id/reject (400 when blank)', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'master-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'master-1',
      fullName: 'Sensei Arjun',
      email: 'master@koms.org',
      phone: null,
      portalRole: PortalRole.MASTER,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: dojoAId,
      dojoName: 'Honbu',
      permissions: [],
      assignments: [],
    });

    await request(app.getHttpServer())
      .post(`/api/v1/dojo/${dojoAId}/applications/44444444-4444-4444-8444-444444444444/reject`)
      .set('Authorization', 'Bearer master-jwt')
      .send({ reason: '' })
      .expect(400);
  });

  it('returns dashboard data for verified MASTER', async () => {
    mockAuthService.verifyAccessToken.mockResolvedValue({ userId: 'master-1' });
    mockAuthService.resolveAuthoritativeSession.mockResolvedValue({
      userId: 'master-1',
      fullName: 'Sensei Arjun',
      email: 'master@koms.org',
      phone: null,
      portalRole: PortalRole.MASTER,
      organisationId: 'org-1',
      organisationName: 'KOMS',
      dojoId: dojoAId,
      dojoName: 'Honbu',
      permissions: [],
      assignments: [],
    });
    mockMasterService.getDashboard.mockResolvedValue({
      dojo: {
        id: dojoAId,
        organisationId: 'org-1',
        organisationName: 'KOMS',
        name: 'Honbu',
        code: 'CHN-01',
        city: 'Chennai',
        state: 'TN',
        country: 'India',
      },
      statistics: {
        totalStudents: 10,
        activeStudents: 9,
        pendingApplications: 2,
        rejectedApplications: 1,
        totalSeniors: 2,
        todayAttendanceSessions: 1,
        attendancePercentage: 90,
        totalGradingRecords: 4,
        upcomingEvents: 1,
        pendingFeeAssessments: 2,
        outstandingFeeBalanceInr: '2000.00',
        upcomingTournaments: 1,
      },
      recentActivities: [],
    });

    const res = await request(app.getHttpServer())
      .get(`/api/v1/dojo/${dojoAId}/dashboard`)
      .set('Authorization', 'Bearer master-jwt')
      .expect(200);

    expect(res.body.statistics.activeStudents).toBe(9);
    expect(res.body.statistics.outstandingFeeBalanceInr).toBe('2000.00');
  });
});
