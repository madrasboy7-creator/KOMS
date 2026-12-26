import * as crypto from 'node:crypto';

export interface ComputedAttendanceStats {
  totalSessions: number;
  presentCount: number;
  lateCount: number;
  absentCount: number;
  excusedCount: number;
  eligibleSessions: number;
  attendancePercentage: number;
}

/**
 * Calculates attendance percentage excluding approved leave (EXCUSED)
 * from the eligible-session denominator.
 */
export function computeAttendanceStats(
  records: ReadonlyArray<{ status: string }>,
): ComputedAttendanceStats {
  let presentCount = 0;
  let lateCount = 0;
  let absentCount = 0;
  let excusedCount = 0;

  for (const r of records) {
    switch (r.status) {
      case 'PRESENT':
        presentCount += 1;
        break;
      case 'LATE':
        lateCount += 1;
        break;
      case 'ABSENT':
        absentCount += 1;
        break;
      case 'EXCUSED':
        excusedCount += 1;
        break;
    }
  }

  const totalSessions = records.length;
  const eligibleSessions = Math.max(0, totalSessions - excusedCount);
  const attended = presentCount + lateCount;
  const attendancePercentage =
    eligibleSessions > 0 ? Number(((attended / eligibleSessions) * 100).toFixed(1)) : 0;

  return {
    totalSessions,
    presentCount,
    lateCount,
    absentCount,
    excusedCount,
    eligibleSessions,
    attendancePercentage,
  };
}

export function calculateAgeYears(
  dob: Date | null | undefined,
  referenceDate: Date = new Date(),
): number | null {
  if (!dob || Number.isNaN(dob.getTime())) return null;
  let age = referenceDate.getUTCFullYear() - dob.getUTCFullYear();
  const monthDiff = referenceDate.getUTCMonth() - dob.getUTCMonth();
  if (monthDiff < 0 || (monthDiff === 0 && referenceDate.getUTCDate() < dob.getUTCDate())) {
    age -= 1;
  }
  return age >= 0 ? age : null;
}

export function generateStudentNumber(dojoCode: string): string {
  const cleanCode = dojoCode
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9-]/g, '')
    .slice(0, 12) || 'DOJO';
  const suffix = crypto.randomBytes(3).toString('hex').toUpperCase();
  return `KOMS-${cleanCode}-${suffix}`;
}

export function generateFeeReceiptNumber(dojoCode: string, paymentId: string): string {
  const cleanCode = dojoCode
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9-]/g, '')
    .slice(0, 10) || 'DOJO';
  const datePart = new Date().toISOString().slice(0, 10).replace(/-/g, '');
  const shortId = paymentId.replace(/-/g, '').slice(0, 6).toUpperCase();
  return `RCPT-${cleanCode}-${datePart}-${shortId}`;
}

export function csvEscape(value: unknown): string {
  if (value === null || value === undefined) return '""';
  const str = String(value).replace(/"/g, '""');
  return `"${str}"`;
}

export function toCsv(headers: readonly string[], rows: ReadonlyArray<ReadonlyArray<unknown>>): string {
  const headerLine = headers.map(csvEscape).join(',');
  const bodyLines = rows.map((row) => row.map(csvEscape).join(','));
  return [headerLine, ...bodyLines].join('\n');
}

export function paiseFromDecimalLike(value: unknown): number {
  const parsed = Number(value ?? 0);
  return Number.isFinite(parsed) ? Math.round(parsed * 100) : 0;
}

export function formatPaiseAsInr(paise: number): string {
  return (paise / 100).toFixed(2);
}

export async function provisionStudentAccountIfConfigured(input: {
  email: string;
  phone?: string | null;
  fullName: string;
}): Promise<{ userId: string; tempPassword: string; passwordHash: string; mode: 'SUPABASE_ADMIN' | 'LOCAL_PROVISIONED' }> {
  const tempPassword = `Koms@${crypto.randomBytes(6).toString('base64url').slice(0, 9)}`;
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(tempPassword, salt, 64).toString('hex');
  const passwordHash = `scrypt:${salt}:${derived}`;

  const supabaseUrl = process.env.SUPABASE_URL?.replace(/\/+$/, '');
  const serviceRoleKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (supabaseUrl && serviceRoleKey) {
    const res = await fetch(`${supabaseUrl}/auth/v1/admin/users`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        apikey: serviceRoleKey,
        Authorization: `Bearer ${serviceRoleKey}`,
      },
      body: JSON.stringify({
        email: input.email,
        ...(input.phone ? { phone: input.phone } : {}),
        password: tempPassword,
        email_confirm: true,
        phone_confirm: Boolean(input.phone),
        user_metadata: { full_name: input.fullName },
      }),
    }).catch(() => null);
    if (res?.ok) {
      const json = (await res.json().catch(() => ({}))) as { id?: string };
      if (json.id) {
        return { userId: json.id, tempPassword, passwordHash, mode: 'SUPABASE_ADMIN' };
      }
    }
  }
  return { userId: crypto.randomUUID(), tempPassword, passwordHash, mode: 'LOCAL_PROVISIONED' };
}
