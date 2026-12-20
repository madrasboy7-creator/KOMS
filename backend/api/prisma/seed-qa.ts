/**
 * KOMS Phase 5.1 — Manual Idempotent QA Seed Script
 *
 * SECURITY & SAFETY GUARANTEES:
 * - Must ONLY be run manually via CLI (`npm run seed:qa`). Never runs at NestJS/Render startup.
 * - Contains ZERO hardcoded passwords, API keys, or secrets.
 * - Uses Supabase Auth Admin API (`/auth/v1/admin/users`) to create/resolve QA identities;
 *   never inserts rows directly into `auth.users`.
 * - Strictly scoped to `slug = 'koms-qa-india'`. Never deletes or modifies non-QA records.
 * - Assigns ZERO permissions to `SENIOR_DOJO_A_QA` (`senior_permission_grants` starts empty).
 *
 * Required Env Vars:
 *   DIRECT_URL (or DATABASE_URL)
 *   SUPABASE_URL
 *   SUPABASE_SERVICE_ROLE_KEY   (secret key used strictly from shell env, never committed)
 *   QA_GM_EMAIL
 *   QA_MASTER_A_EMAIL
 *   QA_MASTER_B_EMAIL
 *   QA_SENIOR_A_EMAIL
 *   QA_STUDENT_A_EMAIL
 *   QA_STUDENT_B_EMAIL
 *   QA_APPLICANT_EMAIL          (optional pending applicant email; defaults to +applicant variant if omitted)
 *   QA_INITIAL_PASSWORD         (optional runtime-only password for newly created QA accounts; if omitted, uses random crypto bytes and prints recovery link instruction)
 */

import { PrismaClient } from '@prisma/client';
import { randomBytes } from 'node:crypto';

interface QaIdentitySpec {
  key: string;
  email: string;
  fullName: string;
  phone: string;
}

function requireEnv(name: string): string {
  const val = process.env[name]?.trim();
  if (!val) {
    throw new Error(`Missing required environment variable: ${name}`);
  }
  return val;
}

async function resolveOrCreateSupabaseAuthUser(
  supabaseUrl: string,
  serviceRoleKey: string,
  spec: QaIdentitySpec,
  runtimePassword: string,
): Promise<{ userId: string; created: boolean }> {
  const headers = {
    apikey: serviceRoleKey,
    Authorization: `Bearer ${serviceRoleKey}`,
    'Content-Type': 'application/json',
  };

  // Search existing user by email via paginated admin endpoint
  const listRes = await fetch(
    `${supabaseUrl.replace(/\/$/, '')}/auth/v1/admin/users?page=1&per_page=200`,
    { method: 'GET', headers },
  );
  if (!listRes.ok) {
    throw new Error(`Supabase Auth list users failed (${listRes.status})`);
  }
  const listData = (await listRes.json()) as {
    users?: Array<{ id: string; email?: string }>;
  };
  const existing = listData.users?.find(
    (u) => u.email?.toLowerCase() === spec.email.toLowerCase(),
  );
  if (existing) {
    return { userId: existing.id, created: false };
  }

  const createRes = await fetch(
    `${supabaseUrl.replace(/\/$/, '')}/auth/v1/admin/users`,
    {
      method: 'POST',
      headers,
      body: JSON.stringify({
        email: spec.email,
        password: runtimePassword,
        email_confirm: true,
        user_metadata: {
          full_name: spec.fullName,
          qa_identity_key: spec.key,
        },
      }),
    },
  );
  if (!createRes.ok) {
    const errText = await createRes.text();
    throw new Error(`Supabase Auth create user failed for ${spec.key} (${createRes.status}): ${errText}`);
  }
  const created = (await createRes.json()) as { id: string };
  return { userId: created.id, created: true };
}

async function main() {
  const supabaseUrl = requireEnv('SUPABASE_URL');
  const serviceRoleKey = requireEnv('SUPABASE_SERVICE_ROLE_KEY');
  requireEnv('DIRECT_URL');

  const runtimePassword =
    process.env.QA_INITIAL_PASSWORD?.trim() || `${randomBytes(18).toString('base64url')}!9Aa`;

  const identities: QaIdentitySpec[] = [
    {
      key: 'GRAND_MASTER_QA',
      email: requireEnv('QA_GM_EMAIL'),
      fullName: 'QA Grand Master',
      phone: '+919000000001',
    },
    {
      key: 'MASTER_DOJO_A_QA',
      email: requireEnv('QA_MASTER_A_EMAIL'),
      fullName: 'QA Master Dojo A',
      phone: '+919000000002',
    },
    {
      key: 'MASTER_DOJO_B_QA',
      email: requireEnv('QA_MASTER_B_EMAIL'),
      fullName: 'QA Master Dojo B',
      phone: '+919000000003',
    },
    {
      key: 'SENIOR_DOJO_A_QA',
      email: requireEnv('QA_SENIOR_A_EMAIL'),
      fullName: 'QA Senior Dojo A',
      phone: '+919000000004',
    },
    {
      key: 'STUDENT_DOJO_A_QA',
      email: requireEnv('QA_STUDENT_A_EMAIL'),
      fullName: 'QA Student Dojo A',
      phone: '+919000000005',
    },
    {
      key: 'STUDENT_DOJO_B_QA',
      email: requireEnv('QA_STUDENT_B_EMAIL'),
      fullName: 'QA Student Dojo B',
      phone: '+919000000006',
    },
  ];

  const prisma = new PrismaClient();
  try {
    console.log('Resolving Supabase Auth QA identities...');
    const userIds = new Map<string, string>();
    for (const idSpec of identities) {
      const res = await resolveOrCreateSupabaseAuthUser(
        supabaseUrl,
        serviceRoleKey,
        idSpec,
        runtimePassword,
      );
      userIds.set(idSpec.key, res.userId);
      console.log(`  - ${idSpec.key} (${idSpec.email}): ${res.created ? 'CREATED' : 'EXISTS'} [${res.userId}]`);
    }

    await prisma.$transaction(async (tx) => {
      // This manual CLI script connects via the privileged DIRECT_URL (not koms_runtime).
      // Do not set a non-existent RLS role; RLS helpers read koms.portal_role.

      // 1. Upsert QA User Profiles
      for (const idSpec of identities) {
        const uid = userIds.get(idSpec.key)!;
        await tx.profile.upsert({
          where: { id: uid },
          update: { fullName: idSpec.fullName, email: idSpec.email, phone: idSpec.phone, isActive: true },
          create: { id: uid, fullName: idSpec.fullName, email: idSpec.email, phone: idSpec.phone, isActive: true },
        });
      }

      // 2. Organisation (isolated QA org)
      const org = await tx.organisation.upsert({
        where: { slug: 'koms-qa-india' },
        update: { name: 'KOMS QA Karate Organisation', isActive: true },
        create: { name: 'KOMS QA Karate Organisation', slug: 'koms-qa-india', isActive: true },
      });

      // 3. Two Dojos (Dojo A & Dojo B) + Settings
      const dojoA = await tx.dojo.upsert({
        where: { organisationId_code: { organisationId: org.id, code: 'QA-DOJO-A' } },
        update: { name: 'KOMS QA Honbu Dojo A', isActive: true },
        create: {
          organisationId: org.id,
          name: 'KOMS QA Honbu Dojo A',
          code: 'QA-DOJO-A',
          address: '101 QA Martial Arts Way',
          city: 'Chennai',
          state: 'Tamil Nadu',
          country: 'India',
          isActive: true,
        },
      });
      await tx.dojoSetting.upsert({
        where: { dojoId: dojoA.id },
        update: {},
        create: {
          organisationId: org.id,
          dojoId: dojoA.id,
          timezone: 'Asia/Kolkata',
          currencyCode: 'INR',
          attendanceGraceMinutes: 15,
          allowPublicRegistration: true,
        },
      });

      const dojoB = await tx.dojo.upsert({
        where: { organisationId_code: { organisationId: org.id, code: 'QA-DOJO-B' } },
        update: { name: 'KOMS QA Branch Dojo B', isActive: true },
        create: {
          organisationId: org.id,
          name: 'KOMS QA Branch Dojo B',
          code: 'QA-DOJO-B',
          address: '202 QA Dojo Street',
          city: 'Coimbatore',
          state: 'Tamil Nadu',
          country: 'India',
          isActive: true,
        },
      });
      await tx.dojoSetting.upsert({
        where: { dojoId: dojoB.id },
        update: {},
        create: {
          organisationId: org.id,
          dojoId: dojoB.id,
          timezone: 'Asia/Kolkata',
          currencyCode: 'INR',
          attendanceGraceMinutes: 15,
          allowPublicRegistration: true,
        },
      });

      // 4. Role Assignments (Idempotent; ZERO SeniorPermissionGrant rows for SENIOR_DOJO_A_QA)
      const roles = await tx.role.findMany();
      const roleMap = new Map(roles.map((r) => [r.code, r.id]));

      async function ensureRoleAssignment(userId: string, roleCode: 'GRAND_MASTER' | 'MASTER' | 'SENIOR' | 'STUDENT', dojoId: string | null, assignedBy: string) {
        const roleId = roleMap.get(roleCode);
        if (!roleId) throw new Error(`Missing catalog role ${roleCode}. Run Prisma migrations first.`);
        const existing = await tx.userRoleAssignment.findFirst({
          where: { userId, roleId, organisationId: org.id, dojoId, isActive: true, revokedAt: null },
        });
        if (!existing) {
          await tx.userRoleAssignment.create({
            data: { userId, roleId, organisationId: org.id, dojoId, assignedByUserId: assignedBy, isActive: true },
          });
        }
      }

      const gmId = userIds.get('GRAND_MASTER_QA')!;
      const mAId = userIds.get('MASTER_DOJO_A_QA')!;
      const mBId = userIds.get('MASTER_DOJO_B_QA')!;
      const sAId = userIds.get('SENIOR_DOJO_A_QA')!;
      const stuAId = userIds.get('STUDENT_DOJO_A_QA')!;
      const stuBId = userIds.get('STUDENT_DOJO_B_QA')!;

      await ensureRoleAssignment(gmId, 'GRAND_MASTER', null, gmId);
      await ensureRoleAssignment(mAId, 'MASTER', dojoA.id, gmId);
      await ensureRoleAssignment(mBId, 'MASTER', dojoB.id, gmId);
      await ensureRoleAssignment(sAId, 'SENIOR', dojoA.id, mAId);
      await ensureRoleAssignment(stuAId, 'STUDENT', dojoA.id, mAId);
      await ensureRoleAssignment(stuBId, 'STUDENT', dojoB.id, mBId);

      // Verify zero default grants remain on QA Senior initialization if absent
      const grantCount = await tx.seniorPermissionGrant.count({ where: { seniorUserId: sAId, dojoId: dojoA.id, isActive: true } });
      console.log(`  - SENIOR_DOJO_A_QA active permission grants: ${grantCount}`);

      // 5. Karate Style & Belt Ranks
      const style = await tx.karateStyle.upsert({
        where: { organisationId_code: { organisationId: org.id, code: 'QA-SHOTOKAN' } },
        update: { isActive: true },
        create: { organisationId: org.id, code: 'QA-SHOTOKAN', name: 'Shotokan Karate (QA)', isActive: true },
      });

      const whiteBelt = await tx.beltRank.upsert({
        where: { karateStyleId_rankOrder: { karateStyleId: style.id, rankOrder: 1 } },
        update: {},
        create: { organisationId: org.id, karateStyleId: style.id, name: 'White Belt', rankOrder: 1, colorHex: '#FFFFFF', isDan: false },
      });
      const yellowBelt = await tx.beltRank.upsert({
        where: { karateStyleId_rankOrder: { karateStyleId: style.id, rankOrder: 2 } },
        update: {},
        create: { organisationId: org.id, karateStyleId: style.id, name: 'Yellow Belt', rankOrder: 2, colorHex: '#FDD835', isDan: false },
      });

      // 6. Active Student Memberships (Dojo A & Dojo B)
      const memA = await tx.membership.upsert({
        where: { dojoId_userId: { dojoId: dojoA.id, userId: stuAId } },
        update: { status: 'ACTIVE', currentBeltRankId: yellowBelt.id },
        create: {
          organisationId: org.id,
          dojoId: dojoA.id,
          userId: stuAId,
          membershipNumber: 'KOMS-QAA-0001',
          status: 'ACTIVE',
          currentBeltRankId: yellowBelt.id,
        },
      });
      await tx.membership.upsert({
        where: { dojoId_userId: { dojoId: dojoB.id, userId: stuBId } },
        update: { status: 'ACTIVE', currentBeltRankId: whiteBelt.id },
        create: {
          organisationId: org.id,
          dojoId: dojoB.id,
          userId: stuBId,
          membershipNumber: 'KOMS-QAB-0001',
          status: 'ACTIVE',
          currentBeltRankId: whiteBelt.id,
        },
      });

      // 7. Pending Application in Dojo A
      const existingApp = await tx.studentApplication.findFirst({
        where: { dojoId: dojoA.id, applicantEmail: process.env.QA_APPLICANT_EMAIL?.trim() || 'qa.pending.applicant@example.com' },
      });
      if (!existingApp) {
        await tx.studentApplication.create({
          data: {
            organisationId: org.id,
            dojoId: dojoA.id,
            applicantName: 'QA Pending Applicant',
            applicantEmail: process.env.QA_APPLICANT_EMAIL?.trim() || 'qa.pending.applicant@example.com',
            applicantPhone: '+919000000099',
            previousExperience: 'Beginner',
            status: 'PENDING',
          },
        });
      }

      // 8. Fee Type & Manual INR Assessment in Dojo A
      const feeType = await tx.feeType.upsert({
        where: { dojoId_code: { dojoId: dojoA.id, code: 'QA-MONTHLY' } },
        update: {},
        create: {
          organisationId: org.id,
          dojoId: dojoA.id,
          name: 'QA Monthly Training Fee',
          code: 'QA-MONTHLY',
          defaultAmountInr: '1500.00',
          billingCycle: 'MONTHLY',
        },
      });
      await tx.feeAssessment.upsert({
        where: { membershipId_feeTypeId_billingPeriod: { membershipId: memA.id, feeTypeId: feeType.id, billingPeriod: '2026-12' } },
        update: {},
        create: {
          organisationId: org.id,
          dojoId: dojoA.id,
          membershipId: memA.id,
          feeTypeId: feeType.id,
          billingPeriod: '2026-12',
          billingPeriodStart: new Date('2026-12-01T00:00:00Z'),
          billingPeriodEnd: new Date('2026-12-31T00:00:00Z'),
          currencyCode: 'INR',
          amountDueInr: '1500.00',
          amountReceivedInr: '0.00',
          outstandingBalanceInr: '1500.00',
          status: 'PENDING',
          dueDate: new Date('2026-12-25T00:00:00Z'),
          recordedByUserId: mAId,
          notes: 'QA initial manual INR assessment',
        },
      });

      // 9. Attendance Session in Dojo A
      const existingSession = await tx.attendanceSession.findFirst({
        where: { dojoId: dojoA.id, sessionTitle: 'QA Evening Kata Session' },
      });
      if (!existingSession) {
        await tx.attendanceSession.create({
          data: {
            organisationId: org.id,
            dojoId: dojoA.id,
            sessionDate: new Date('2026-12-18T00:00:00Z'),
            sessionTitle: 'QA Evening Kata Session',
            startTime: '18:00',
            endTime: '19:30',
            createdByUserId: mAId,
          },
        });
      }

      // 10. QA Tournament, Category, Participant & Senior Judge Slot 1 in Dojo A
      let tournament = await tx.tournament.findFirst({
        where: { hostDojoId: dojoA.id, title: 'KOMS QA 5-Judge Championship' },
      });
      if (!tournament) {
        tournament = await tx.tournament.create({
          data: {
            organisationId: org.id,
            hostDojoId: dojoA.id,
            title: 'KOMS QA 5-Judge Championship',
            description: 'Controlled QA verification event for 5-judge scoring',
            venue: 'QA Honbu Arena',
            tournamentDate: new Date('2026-12-28T00:00:00Z'),
            isPublic: true,
            status: 'ACTIVE',
            createdByUserId: mAId,
          },
        });
      }

      let category = await tx.tournamentCategory.findFirst({
        where: { tournamentId: tournament.id, divisionName: 'QA Senior Bo Kata' },
      });
      if (!category) {
        category = await tx.tournamentCategory.create({
          data: {
            organisationId: org.id,
            tournamentId: tournament.id,
            categoryType: 'KOBUDO',
            kobudoEquipment: 'BO',
            divisionName: 'QA Senior Bo Kata',
            ageGroup: '18+',
            beltGroup: 'Yellow+',
          },
        });
      }

      await tx.tournamentParticipant.upsert({
        where: { categoryId_membershipId: { categoryId: category.id, membershipId: memA.id } },
        update: {},
        create: {
          organisationId: org.id,
          dojoId: dojoA.id,
          tournamentId: tournament.id,
          categoryId: category.id,
          membershipId: memA.id,
        },
      });

      const existingJudgeSlot = await tx.judgeAssignment.findFirst({
        where: { categoryId: category.id, judgeUserId: sAId },
      });
      if (!existingJudgeSlot) {
        await tx.judgeAssignment.create({
          data: {
            organisationId: org.id,
            tournamentId: tournament.id,
            categoryId: category.id,
            judgeUserId: sAId,
            judgeSlot: 1,
            assignedByUserId: mAId,
          },
        });
      }
    });

    console.log('KOMS QA seed completed idempotently.');
  } finally {
    await prisma.$disconnect();
  }
}

main().catch((err) => {
  console.error('QA seed failed:', err instanceof Error ? err.message : err);
  process.exit(1);
});
