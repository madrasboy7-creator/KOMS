import {
  calculateAgeYears,
  computeAttendanceStats,
  formatPaiseAsInr,
  generateFeeReceiptNumber,
  generateStudentNumber,
  paiseFromDecimalLike,
  toCsv,
} from './student-management.helpers';

describe('student-management helpers', () => {
  it('calculates attendance percentage excluding approved leave (EXCUSED) from denominator', () => {
    const stats = computeAttendanceStats([
      { status: 'PRESENT' },
      { status: 'LATE' },
      { status: 'ABSENT' },
      { status: 'EXCUSED' },
      { status: 'EXCUSED' },
    ]);

    expect(stats.totalSessions).toBe(5);
    expect(stats.excusedCount).toBe(2);
    expect(stats.eligibleSessions).toBe(3);
    expect(stats.presentCount).toBe(1);
    expect(stats.lateCount).toBe(1);
    expect(stats.absentCount).toBe(1);
    expect(stats.attendancePercentage).toBe(66.7);
  });

  it('returns 0 attendancePercentage when all sessions are EXCUSED leave', () => {
    const stats = computeAttendanceStats([{ status: 'EXCUSED' }]);
    expect(stats.eligibleSessions).toBe(0);
    expect(stats.attendancePercentage).toBe(0);
  });

  it('calculates exact age from date of birth respecting month and day boundary', () => {
    const ref = new Date('2026-12-26T00:00:00.000Z');
    expect(calculateAgeYears(new Date('2006-12-26T00:00:00.000Z'), ref)).toBe(20);
    expect(calculateAgeYears(new Date('2006-12-27T00:00:00.000Z'), ref)).toBe(19);
    expect(calculateAgeYears(null, ref)).toBeNull();
  });

  it('generates clean student IDs and fee receipt numbers', () => {
    const sid = generateStudentNumber('chn 01');
    expect(sid).toMatch(/^KOMS-CHN01-[A-F0-9]{6}$/);

    const rcpt = generateFeeReceiptNumber('chn 01', '12345678-aaaa-4bbb-8ccc-000000000001');
    expect(rcpt).toMatch(/^RCPT-CHN01-\d{8}-123456$/);
  });

  it('formats paise safely and escapes CSV fields', () => {
    expect(paiseFromDecimalLike('1500.50')).toBe(150050);
    expect(formatPaiseAsInr(150050)).toBe('1500.50');
    const csv = toCsv(['Name', 'Notes'], [['Aarav', 'Paid "cash", receipt']]);
    expect(csv).toBe('"Name","Notes"\n"Aarav","Paid ""cash"", receipt"');
  });
});
