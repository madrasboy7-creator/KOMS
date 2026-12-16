import { ConfigService } from '@nestjs/config';
import { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import { Pool } from 'pg';
import * as request from 'supertest';
import { randomUUID } from 'node:crypto';
import { AppModule } from '../src/app.module';
import { PortalRole } from '../src/auth/portal-role.enum';
import { DatabaseIdentityContext, PrismaService } from '../src/database/prisma.service';
import { configureApp } from '../src/main';

const DIRECT_URL = process.env.TEST_DIRECT_URL;
const POOLED_URL = process.env.TEST_POOLED_URL;

const describeIfLiveDb = DIRECT_URL && POOLED_URL ? describe : describe.skip;

describeIfLiveDb('Phase 2 PostgreSQL, Prisma, Constraints, RLS & Pool Isolation (e2e)', () => {
  let adminPool: Pool;
  let prisma: PrismaService;
  let app: INestApplication;

  const orgAId = randomUUID();
  const orgBId = randomUUID();
  const dojoAId = randomUUID();
  const dojoBId = randomUUID();
  const dojoOrgBId = randomUUID();

  const grandMasterAId = randomUUID();
  const masterAId = randomUUID();
  const masterBId = randomUUID();
  const seniorAId = randomUUID();
  const studentA1Id = randomUUID();
  const studentA2Id = randomUUID();
  const studentB1Id = randomUUID();
  const judgeUserIds = [randomUUID(), randomUUID(), randomUUID(), randomUUID(), randomUUID()];

  let membershipA1Id: string;
  let membershipA2Id: string;
  let membershipB1Id: string;
  let sessionAId: string;
  let feeTypeAId: string;

  async function withRole<T>(
    ctx: DatabaseIdentityContext,
    fn: (tx: Parameters<PrismaService['withIdentityContext']>[1] extends (t: infer U) => unknown ? U : never) => Promise<T>,
  ): Promise<T> {
    return prisma.withIdentityContext(ctx, fn);
  }

  beforeAll(async () => {
    adminPool = new Pool({ connectionString: DIRECT_URL });

    const configService = {
      get: (key: string) => (key === 'DATABASE_URL' ? POOLED_URL : undefined),
    } as unknown as ConfigService;

    prisma = new PrismaService(configService);
    await prisma.onModuleInit();

    const moduleRef = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(ConfigService)
      .useValue({
        get: (key: string, defaultValue?: unknown) => {
          if (key === 'DATABASE_URL') return POOLED_URL;
          if (key === 'DIRECT_URL') return DIRECT_URL;
          if (key === 'NODE_ENV') return 'test';
          return defaultValue;
        },
      })
      .compile();

    app = moduleRef.createNestApplication();
    configureApp(app);
    await app.init();

    // Clean ephemeral test data (test DB only) and insert isolated test fixtures via migration role
    await adminPool.query(`
      TRUNCATE TABLE
        public.judge_scores,
        public.tournament_results,
        public.judge_assignments,
        public.tournament_participants,
        public.tournament_categories,
        public.tournaments,
        public.fee_record_history,
        public.fee_assessments,
        public.fee_types,
        public.attendance_record_history,
        public.attendance_records,
        public.attendance_sessions,
        public.membership_history,
        public.memberships,
        public.student_applications,
        public.senior_permission_grants,
        public.user_role_assignments,
        public.dojo_settings,
        public.events,
        public.announcements,
        public.dojos,
        public.organisations,
        public.profiles
      CASCADE;
    `);

    await adminPool.query(
      `INSERT INTO public.organisations (id, name, slug) VALUES
        ($1, 'Test Org A', 'test-org-a'),
        ($2, 'Test Org B', 'test-org-b')`,
      [orgAId, orgBId],
    );

    await adminPool.query(
      `INSERT INTO public.dojos (id, organisation_id, name, code, is_active) VALUES
        ($1, $4, 'Dojo A', 'DOJO-A', true),
        ($2, $4, 'Dojo B', 'DOJO-B', true),
        ($3, $5, 'Dojo Org B', 'DOJO-ORGB', true)`,
      [dojoAId, dojoBId, dojoOrgBId, orgAId, orgBId],
    );

    const profileIds = [
      grandMasterAId,
      masterAId,
      masterBId,
      seniorAId,
      studentA1Id,
      studentA2Id,
      studentB1Id,
      ...judgeUserIds,
    ];
    for (let i = 0; i < profileIds.length; i++) {
      await adminPool.query(
        `INSERT INTO public.profiles (id, full_name, email) VALUES ($1, $2, $3)`,
        [profileIds[i], `Test User ${i}`, `user${i}@example.test`],
      );
    }

    const roleRows = await adminPool.query(`SELECT id, code FROM public.roles`);
    const roleMap = new Map<string, string>(roleRows.rows.map((r) => [r.code, r.id]));

    // Assign Grand Master (org-scoped), Master A (Dojo A), Master B (Dojo B), Senior A (Dojo A)
    await adminPool.query(
      `INSERT INTO public.user_role_assignments (user_id, role_id, organisation_id, dojo_id) VALUES
        ($1, $5, $8, NULL),
        ($2, $6, $8, $9),
        ($3, $6, $8, $10),
        ($4, $7, $8, $9)`,
      [
        grandMasterAId,
        masterAId,
        masterBId,
        seniorAId,
        roleMap.get('GRAND_MASTER'),
        roleMap.get('MASTER'),
        roleMap.get('SENIOR'),
        orgAId,
        dojoAId,
        dojoBId,
      ],
    );

    // Approved applications + active memberships for Student A1, A2, B1
    const appA1 = randomUUID();
    const appA2 = randomUUID();
    const appB1 = randomUUID();
    await adminPool.query(
      `INSERT INTO public.student_applications (id, organisation_id, dojo_id, applicant_user_id, applicant_name, applicant_email, applicant_phone, status, reviewed_by_master_id, reviewed_at) VALUES
        ($1, $4, $5, $7, 'Student A1', 'sa1@example.test', '9000000001', 'APPROVED', $10, now()),
        ($2, $4, $5, $8, 'Student A2', 'sa2@example.test', '9000000002', 'APPROVED', $10, now()),
        ($3, $4, $6, $9, 'Student B1', 'sb1@example.test', '9000000003', 'APPROVED', $11, now())`,
      [appA1, appA2, appB1, orgAId, dojoAId, dojoBId, studentA1Id, studentA2Id, studentB1Id, masterAId, masterBId],
    );

    membershipA1Id = randomUUID();
    membershipA2Id = randomUUID();
    membershipB1Id = randomUUID();
    await adminPool.query(
      `INSERT INTO public.memberships (id, organisation_id, dojo_id, user_id, application_id, membership_number, status) VALUES
        ($1, $4, $5, $7, $10, 'KOMS-A1', 'ACTIVE'),
        ($2, $4, $5, $8, $11, 'KOMS-A2', 'ACTIVE'),
        ($3, $4, $6, $9, $12, 'KOMS-B1', 'ACTIVE')`,
      [
        membershipA1Id,
        membershipA2Id,
        membershipB1Id,
        orgAId,
        dojoAId,
        dojoBId,
        studentA1Id,
        studentA2Id,
        studentB1Id,
        appA1,
        appA2,
        appB1,
      ],
    );

    await adminPool.query(
      `INSERT INTO public.user_role_assignments (user_id, role_id, organisation_id, dojo_id) VALUES
        ($1, $4, $5, $6),
        ($2, $4, $5, $6),
        ($3, $4, $5, $7)`,
      [studentA1Id, studentA2Id, studentB1Id, roleMap.get('STUDENT'), orgAId, dojoAId, dojoBId],
    );

    // Attendance session & Fee type in Dojo A
    sessionAId = randomUUID();
    await adminPool.query(
      `INSERT INTO public.attendance_sessions (id, organisation_id, dojo_id, session_date, session_title, created_by_user_id)
       VALUES ($1, $2, $3, '2026-12-16', 'Evening Kata', $4)`,
      [sessionAId, orgAId, dojoAId, masterAId],
    );

    feeTypeAId = randomUUID();
    await adminPool.query(
      `INSERT INTO public.fee_types (id, organisation_id, dojo_id, name, code, default_amount_inr, billing_cycle)
       VALUES ($1, $2, $3, 'Monthly Dojo Fee', 'MONTHLY', 1500.00, 'MONTHLY')`,
      [feeTypeAId, orgAId, dojoAId],
    );
  });

  afterAll(async () => {
    await app?.close();
    await prisma?.onModuleDestroy();
    await adminPool?.end();
  });

  it('verifies all 42 tables have RLS enabled and koms_runtime has NOBYPASSRLS and owns no tables', async () => {
    const roleCheck = await adminPool.query(
      `SELECT rolsuper, rolbypassrls FROM pg_roles WHERE rolname = 'koms_runtime'`,
    );
    expect(roleCheck.rows).toHaveLength(1);
    expect(roleCheck.rows[0].rolsuper).toBe(false);
    expect(roleCheck.rows[0].rolbypassrls).toBe(false);

    const ownedTables = await adminPool.query(
      `SELECT tablename FROM pg_tables WHERE schemaname = 'public' AND tableowner = 'koms_runtime'`,
    );
    expect(ownedTables.rows).toHaveLength(0);

    const rlsStatus = await adminPool.query(
      `SELECT c.relname, c.relrowsecurity
       FROM pg_class c
       JOIN pg_namespace n ON n.oid = c.relnamespace
       WHERE n.nspname = 'public' AND c.relkind = 'r' AND c.relname <> '_prisma_migrations'`,
    );
    expect(rlsStatus.rows.length).toBeGreaterThanOrEqual(42);
    for (const row of rlsStatus.rows) {
      expect(row.relrowsecurity).toBe(true);
    }
  });

  it('reports 200 OK on GET /api/v1/health/ready over pooled connection', async () => {
    const response = await request(app.getHttpServer()).get('/api/v1/health/ready').expect(200);
    expect(response.body.status).toBe('ready');
    expect(response.body.checks.database.connected).toBe(true);
  });

  it('enforces multi-dojo composite foreign keys and cross-organisation prevention', async () => {
    // Org A membership cannot reference Org B dojo
    await expect(
      adminPool.query(
        `INSERT INTO public.memberships (organisation_id, dojo_id, user_id, membership_number, status)
         VALUES ($1, $2, $3, 'BAD-ORG-FK', 'ACTIVE')`,
        [orgAId, dojoOrgBId, studentA1Id],
      ),
    ).rejects.toThrow();

    // Dojo A session cannot record attendance for Dojo B membership
    await expect(
      adminPool.query(
        `INSERT INTO public.attendance_records (organisation_id, dojo_id, session_id, membership_id, status, marked_by_user_id)
         VALUES ($1, $2, $3, $4, 'PRESENT', $5)`,
        [orgAId, dojoAId, sessionAId, membershipB1Id, masterAId],
      ),
    ).rejects.toThrow();
  });

  it('prevents duplicate pending applications and blocks Student role/membership before approval', async () => {
    const pendingAppId = randomUUID();
    const pendingUserId = randomUUID();
    await adminPool.query(
      `INSERT INTO public.profiles (id, full_name, email) VALUES ($1, 'Pending Applicant', 'pending@example.test')`,
      [pendingUserId],
    );

    // Unauthenticated PUBLIC visitor cannot spoof another user's applicant_user_id
    await expect(
      withRole(
        { userId: null, portalRole: PortalRole.PUBLIC },
        async (tx) => {
          await tx.$executeRaw`
            INSERT INTO public.student_applications (id, organisation_id, dojo_id, applicant_user_id, applicant_name, applicant_email, applicant_phone, status)
            VALUES (${pendingAppId}::uuid, ${orgAId}::uuid, ${dojoAId}::uuid, ${pendingUserId}::uuid, 'Spoofed Applicant', 'spoof@example.test', '9111111110', 'PENDING'::public."ApplicationStatus")
          `;
        },
      ),
    ).rejects.toThrow(/row-level security/i);

    // Unauthenticated PUBLIC application submission succeeds with applicant_user_id = NULL
    await withRole(
      { userId: null, portalRole: PortalRole.PUBLIC },
      async (tx) => {
        await tx.$executeRaw`
          INSERT INTO public.student_applications (id, organisation_id, dojo_id, applicant_user_id, applicant_name, applicant_email, applicant_phone, status)
          VALUES (${pendingAppId}::uuid, ${orgAId}::uuid, ${dojoAId}::uuid, NULL, 'Pending Applicant', 'Pending@example.test', '9111111111', 'PENDING'::public."ApplicationStatus")
        `;
      },
    );

    // Duplicate PENDING email for same dojo is blocked
    await expect(
      adminPool.query(
        `INSERT INTO public.student_applications (organisation_id, dojo_id, applicant_name, applicant_email, applicant_phone, status)
         VALUES ($1, $2, 'Dup Applicant', 'pending@example.test', '9111111112', 'PENDING')`,
        [orgAId, dojoAId],
      ),
    ).rejects.toThrow(/unique/i);

    // Creating membership from PENDING application is blocked by trigger
    await expect(
      adminPool.query(
        `INSERT INTO public.memberships (organisation_id, dojo_id, user_id, application_id, membership_number, status)
         VALUES ($1, $2, $3, $4, 'KOMS-UNAPPROVED', 'ACTIVE')`,
        [orgAId, dojoAId, pendingUserId, pendingAppId],
      ),
    ).rejects.toThrow(/unapproved application/i);

    // Assigning STUDENT role without an ACTIVE membership is blocked by trigger
    const studentRoleRow = await adminPool.query(`SELECT id FROM public.roles WHERE code = 'STUDENT'`);
    await expect(
      adminPool.query(
        `INSERT INTO public.user_role_assignments (user_id, role_id, organisation_id, dojo_id)
         VALUES ($1, $2, $3, $4)`,
        [pendingUserId, studentRoleRow.rows[0].id, orgAId, dojoAId],
      ),
    ).rejects.toThrow(/requires an ACTIVE membership/i);

    // Master A approves application -> creates ACTIVE membership -> membership_history logged automatically
    await adminPool.query(
      `UPDATE public.student_applications SET status = 'APPROVED', reviewed_by_master_id = $2, reviewed_at = now() WHERE id = $1`,
      [pendingAppId, masterAId],
    );
    const approvedMembershipId = randomUUID();
    await adminPool.query(
      `INSERT INTO public.memberships (id, organisation_id, dojo_id, user_id, application_id, membership_number, status)
       VALUES ($1, $2, $3, $4, $5, 'KOMS-APPROVED-1', 'ACTIVE')`,
      [approvedMembershipId, orgAId, dojoAId, pendingUserId, pendingAppId],
    );
    const hist = await adminPool.query(
      `SELECT new_status FROM public.membership_history WHERE membership_id = $1`,
      [approvedMembershipId],
    );
    expect(hist.rows[0].new_status).toBe('ACTIVE');
  });

  it('enforces duplicate attendance prevention and maintains attendance history', async () => {
    const recId = randomUUID();
    await adminPool.query(
      `INSERT INTO public.attendance_records (id, organisation_id, dojo_id, session_id, membership_id, status, marked_by_user_id)
       VALUES ($1, $2, $3, $4, $5, 'PRESENT', $6)`,
      [recId, orgAId, dojoAId, sessionAId, membershipA1Id, masterAId],
    );

    // Duplicate membership in same session fails
    await expect(
      adminPool.query(
        `INSERT INTO public.attendance_records (organisation_id, dojo_id, session_id, membership_id, status, marked_by_user_id)
         VALUES ($1, $2, $3, $4, 'ABSENT', $5)`,
        [orgAId, dojoAId, sessionAId, membershipA1Id, masterAId],
      ),
    ).rejects.toThrow(/unique/i);

    // Update status -> history table captures transition
    await adminPool.query(
      `UPDATE public.attendance_records SET status = 'LATE', updated_by_user_id = $2 WHERE id = $1`,
      [recId, masterAId],
    );
    const history = await adminPool.query(
      `SELECT previous_status, new_status FROM public.attendance_record_history WHERE attendance_record_id = $1 ORDER BY changed_at ASC`,
      [recId],
    );
    expect(history.rows).toHaveLength(2);
    expect(history.rows[1].previous_status).toBe('PRESENT');
    expect(history.rows[1].new_status).toBe('LATE');
  });

  it('enforces INR fee constraints, status consistency, and fee record history', async () => {
    // Non-INR rejected
    await expect(
      adminPool.query(
        `INSERT INTO public.fee_assessments (organisation_id, dojo_id, membership_id, fee_type_id, billing_period, billing_period_start, billing_period_end, currency_code, amount_due_inr, amount_received_inr, outstanding_balance_inr, status, due_date, recorded_by_user_id)
         VALUES ($1, $2, $3, $4, '2026-12', '2026-12-01', '2026-12-31', 'USD', 1500.00, 0.00, 1500.00, 'PENDING', '2026-12-10', $5)`,
        [orgAId, dojoAId, membershipA1Id, feeTypeAId, masterAId],
      ),
    ).rejects.toThrow();

    // Inconsistent PAID with non-zero balance rejected
    await expect(
      adminPool.query(
        `INSERT INTO public.fee_assessments (organisation_id, dojo_id, membership_id, fee_type_id, billing_period, billing_period_start, billing_period_end, currency_code, amount_due_inr, amount_received_inr, outstanding_balance_inr, status, due_date, recorded_by_user_id)
         VALUES ($1, $2, $3, $4, '2026-12', '2026-12-01', '2026-12-31', 'INR', 1500.00, 500.00, 1000.00, 'PAID', '2026-12-10', $5)`,
        [orgAId, dojoAId, membershipA1Id, feeTypeAId, masterAId],
      ),
    ).rejects.toThrow();

    const feeId = randomUUID();
    await adminPool.query(
      `INSERT INTO public.fee_assessments (id, organisation_id, dojo_id, membership_id, fee_type_id, billing_period, billing_period_start, billing_period_end, currency_code, amount_due_inr, amount_received_inr, outstanding_balance_inr, status, due_date, recorded_by_user_id)
       VALUES ($1, $2, $3, $4, $5, '2026-12', '2026-12-01', '2026-12-31', 'INR', 1500.00, 0.00, 1500.00, 'PENDING', '2026-12-10', $6)`,
      [feeId, orgAId, dojoAId, membershipA1Id, feeTypeAId, masterAId],
    );

    await adminPool.query(
      `UPDATE public.fee_assessments SET amount_received_inr = 500.00, outstanding_balance_inr = 1000.00, status = 'PARTIAL' WHERE id = $1`,
      [feeId],
    );

    await adminPool.query(
      `UPDATE public.fee_assessments SET amount_received_inr = 1500.00, outstanding_balance_inr = 0.00, status = 'PAID' WHERE id = $1`,
      [feeId],
    );

    const feeHist = await adminPool.query(
      `SELECT new_status, delta_received_inr FROM public.fee_record_history WHERE fee_assessment_id = $1 ORDER BY recorded_at ASC`,
      [feeId],
    );
    expect(feeHist.rows).toHaveLength(3);
    expect(feeHist.rows.map((r) => r.new_status)).toEqual(['PENDING', 'PARTIAL', 'PAID']);
    expect(feeHist.rows[1].delta_received_inr).toBe('500.00');
    expect(feeHist.rows[2].delta_received_inr).toBe('1000.00');
  });

  it('computes 5-judge tournament scoring by dropping 1 lowest and 1 highest and summing remaining 3', async () => {
    const tourId = randomUUID();
    const catId = randomUUID();
    const partId = randomUUID();

    await adminPool.query(
      `INSERT INTO public.tournaments (id, organisation_id, host_dojo_id, title, tournament_date, is_public, created_by_user_id)
       VALUES ($1, $2, $3, 'Annual Nationals', '2026-12-28', true, $4)`,
      [tourId, orgAId, dojoAId, grandMasterAId],
    );

    // KOBUDO requires kobudo_equipment
    await expect(
      adminPool.query(
        `INSERT INTO public.tournament_categories (organisation_id, tournament_id, category_type, kobudo_equipment, division_name)
         VALUES ($1, $2, 'KOBUDO', NULL, 'Invalid Kobudo')`,
        [orgAId, tourId],
      ),
    ).rejects.toThrow();

    await adminPool.query(
      `INSERT INTO public.tournament_categories (id, organisation_id, tournament_id, category_type, kobudo_equipment, division_name)
       VALUES ($1, $2, $3, 'KOBUDO', 'BO', 'Senior Bo Staff')`,
      [catId, orgAId, tourId],
    );

    await adminPool.query(
      `INSERT INTO public.tournament_participants (id, organisation_id, dojo_id, tournament_id, category_id, membership_id)
       VALUES ($1, $2, $3, $4, $5, $6)`,
      [partId, orgAId, dojoAId, tourId, catId, membershipA1Id],
    );

    const judgeAssignIds: string[] = [];
    for (let slot = 1; slot <= 5; slot++) {
      const jaId = randomUUID();
      judgeAssignIds.push(jaId);
      await adminPool.query(
        `INSERT INTO public.judge_assignments (id, organisation_id, tournament_id, category_id, judge_user_id, judge_slot, assigned_by_user_id)
         VALUES ($1, $2, $3, $4, $5, $6, $7)`,
        [jaId, orgAId, tourId, catId, judgeUserIds[slot - 1], slot, masterAId],
      );
    }

    // Score out of range 1.0..10.0 rejected
    await expect(
      adminPool.query(
        `INSERT INTO public.judge_scores (organisation_id, category_id, participant_id, judge_assignment_id, raw_score)
         VALUES ($1, $2, $3, $4, 10.50)`,
        [orgAId, catId, partId, judgeAssignIds[0]],
      ),
    ).rejects.toThrow();

    // Insert 5 judge scores: 7.50, 9.20, 8.40, 8.10, 8.90 -> drop 7.50 and 9.20 -> sum 8.10 + 8.40 + 8.90 = 25.40
    const rawScores = ['7.50', '9.20', '8.40', '8.10', '8.90'];
    for (let i = 0; i < 5; i++) {
      await adminPool.query(
        `INSERT INTO public.judge_scores (organisation_id, category_id, participant_id, judge_assignment_id, raw_score)
         VALUES ($1, $2, $3, $4, $5)`,
        [orgAId, catId, partId, judgeAssignIds[i], rawScores[i]],
      );
    }

    const result = await adminPool.query(
      `SELECT judge_count, dropped_lowest_score, dropped_highest_score, final_score, jsonb_array_length(raw_scores_snapshot) AS snapshot_len
       FROM public.tournament_results WHERE participant_id = $1`,
      [partId],
    );
    expect(result.rows).toHaveLength(1);
    expect(result.rows[0].judge_count).toBe(5);
    expect(result.rows[0].dropped_lowest_score).toBe('7.50');
    expect(result.rows[0].dropped_highest_score).toBe('9.20');
    expect(result.rows[0].final_score).toBe('25.40');
    expect(result.rows[0].snapshot_len).toBe(5);
  });

  it('enforces RLS isolation across Grand Master, Master, Senior, Student, Public, and PgBouncer pooled sessions', async () => {
    // 1. Grand Master sees organisations/dojos in Org A, but ZERO unrestricted individual memberships/fees/attendance
    const gmCheck = await withRole(
      { userId: grandMasterAId, portalRole: PortalRole.GRAND_MASTER, organisationId: orgAId },
      async (tx) => {
        const dojos = await tx.$queryRaw<{ count: number }[]>`SELECT count(*)::int AS count FROM public.dojos WHERE organisation_id = ${orgAId}::uuid`;
        const memberships = await tx.$queryRaw<{ count: number }[]>`SELECT count(*)::int AS count FROM public.memberships`;
        const fees = await tx.$queryRaw<{ count: number }[]>`SELECT count(*)::int AS count FROM public.fee_assessments`;
        const attendance = await tx.$queryRaw<{ count: number }[]>`SELECT count(*)::int AS count FROM public.attendance_records`;
        return { dojos: dojos[0].count, memberships: memberships[0].count, fees: fees[0].count, attendance: attendance[0].count };
      },
    );
    expect(gmCheck.dojos).toBe(2);
    expect(gmCheck.memberships).toBe(0);
    expect(gmCheck.fees).toBe(0);
    expect(gmCheck.attendance).toBe(0);

    // 2. Master A sees only Dojo A memberships and cannot insert into Dojo B
    const masterACount = await withRole(
      { userId: masterAId, portalRole: PortalRole.MASTER, organisationId: orgAId, dojoId: dojoAId },
      async (tx) => {
        const rows = await tx.$queryRaw<{ dojo_id: string }[]>`SELECT dojo_id FROM public.memberships`;
        return rows;
      },
    );
    expect(masterACount.every((r) => r.dojo_id === dojoAId)).toBe(true);
    expect(masterACount.some((r) => r.dojo_id === dojoBId)).toBe(false);

    await expect(
      withRole(
        { userId: masterAId, portalRole: PortalRole.MASTER, organisationId: orgAId, dojoId: dojoAId },
        async (tx) => {
          await tx.$executeRaw`
            INSERT INTO public.attendance_sessions (organisation_id, dojo_id, session_date, session_title, created_by_user_id)
            VALUES (${orgAId}::uuid, ${dojoBId}::uuid, '2026-12-17', 'Cross Dojo Attempt', ${masterAId}::uuid)
          `;
        },
      ),
    ).rejects.toThrow(/row-level security/i);

    // 3. Senior A WITHOUT explicit grants has zero attendance/fee write access (no inheritance!)
    await expect(
      withRole(
        { userId: seniorAId, portalRole: PortalRole.SENIOR, organisationId: orgAId, dojoId: dojoAId },
        async (tx) => {
          await tx.$executeRaw`
            INSERT INTO public.attendance_records (organisation_id, dojo_id, session_id, membership_id, status, marked_by_user_id)
            VALUES (${orgAId}::uuid, ${dojoAId}::uuid, ${sessionAId}::uuid, ${membershipA2Id}::uuid, 'PRESENT'::public."AttendanceStatus", ${seniorAId}::uuid)
          `;
        },
      ),
    ).rejects.toThrow(/row-level security/i);

    // Grant ONLY ATTENDANCE_MARK to Senior A -> can mark attendance in Dojo A, still blocked from fee_assessments!
    const permRow = await adminPool.query(`SELECT id FROM public.permissions WHERE code = 'ATTENDANCE_MARK'`);
    await adminPool.query(
      `INSERT INTO public.senior_permission_grants (organisation_id, dojo_id, senior_user_id, permission_id, granted_by_master_id)
       VALUES ($1, $2, $3, $4, $5)`,
      [orgAId, dojoAId, seniorAId, permRow.rows[0].id, masterAId],
    );

    await withRole(
      { userId: seniorAId, portalRole: PortalRole.SENIOR, organisationId: orgAId, dojoId: dojoAId },
      async (tx) => {
        await tx.$executeRaw`
          INSERT INTO public.attendance_records (organisation_id, dojo_id, session_id, membership_id, status, marked_by_user_id)
          VALUES (${orgAId}::uuid, ${dojoAId}::uuid, ${sessionAId}::uuid, ${membershipA2Id}::uuid, 'PRESENT'::public."AttendanceStatus", ${seniorAId}::uuid)
        `;
      },
    );

    await expect(
      withRole(
        { userId: seniorAId, portalRole: PortalRole.SENIOR, organisationId: orgAId, dojoId: dojoAId },
        async (tx) => {
          await tx.$executeRaw`
            INSERT INTO public.fee_assessments (organisation_id, dojo_id, membership_id, fee_type_id, billing_period, billing_period_start, billing_period_end, currency_code, amount_due_inr, amount_received_inr, outstanding_balance_inr, status, due_date, recorded_by_user_id)
            VALUES (${orgAId}::uuid, ${dojoAId}::uuid, ${membershipA2Id}::uuid, ${feeTypeAId}::uuid, '2026-12', '2026-12-01', '2026-12-31', 'INR', 1500.00, 0.00, 1500.00, 'PENDING'::public."FeeStatus", '2026-12-10', ${seniorAId}::uuid)
          `;
        },
      ),
    ).rejects.toThrow(/row-level security/i);

    // 4. Student A1 sees only own membership/fees/attendance, never A2 or B1
    const studentVisible = await withRole(
      { userId: studentA1Id, portalRole: PortalRole.STUDENT, organisationId: orgAId, dojoId: dojoAId },
      async (tx) => {
        const rows = await tx.$queryRaw<{ id: string }[]>`SELECT id FROM public.memberships`;
        return rows.map((r) => r.id);
      },
    );
    expect(studentVisible).toEqual([membershipA1Id]);

    // 5. Connection-pool isolation test: sequential & parallel calls through PgBouncer (pool_size=2)
    // followed by a PUBLIC call must never inherit the previous request's identity!
    const pooledResults = await Promise.all([
      withRole(
        { userId: masterAId, portalRole: PortalRole.MASTER, organisationId: orgAId, dojoId: dojoAId },
        (tx) => tx.$queryRaw<{ id: string }[]>`SELECT id FROM public.memberships`,
      ),
      withRole(
        { userId: masterBId, portalRole: PortalRole.MASTER, organisationId: orgAId, dojoId: dojoBId },
        (tx) => tx.$queryRaw<{ id: string }[]>`SELECT id FROM public.memberships`,
      ),
      withRole(
        { userId: null, portalRole: PortalRole.PUBLIC },
        (tx) => tx.$queryRaw<{ id: string }[]>`SELECT id FROM public.memberships`,
      ),
    ]);

    expect(pooledResults[0].some((r) => r.id === membershipB1Id)).toBe(false);
    expect(pooledResults[1].map((r) => r.id)).toEqual([membershipB1Id]);
    expect(pooledResults[2]).toEqual([]);
  });
});
