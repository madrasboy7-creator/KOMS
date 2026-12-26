import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform, Type } from 'class-transformer';
import {
  IsBoolean,
  IsDateString,
  IsEmail,
  IsIn,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  Matches,
  Max,
  MaxLength,
  Min,
} from 'class-validator';

export class StudentPaginationQueryDto {
  @ApiPropertyOptional({ default: 1, minimum: 1 })
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @IsOptional()
  page = 1;

  @ApiPropertyOptional({ default: 20, minimum: 1, maximum: 50 })
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(50)
  @IsOptional()
  limit = 20;
}

export class UpdateStudentProfileDto {
  @ApiPropertyOptional({ example: '+91 9876543210' })
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/, {
    message: 'Please enter a valid mobile or phone number',
  })
  @MaxLength(30)
  @IsOptional()
  phone?: string;

  @ApiPropertyOptional({ example: 'student@koms.org' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toLowerCase() : value))
  @IsEmail({}, { message: 'Please enter a valid email address' })
  @MaxLength(255)
  @IsOptional()
  email?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(30)
  @IsOptional()
  primaryWhatsapp?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(30)
  @IsOptional()
  alternatePhone?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  residentialAddress?: string;
}

export class VerifyStudentQrDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty({ message: 'QR verification token is required' })
  token!: string;
}

export class StudentAttendanceQueryDto extends StudentPaginationQueryDto {
  @ApiPropertyOptional({ enum: ['PRESENT', 'ABSENT', 'LATE', 'EXCUSED'] })
  @IsIn(['PRESENT', 'ABSENT', 'LATE', 'EXCUSED'])
  @IsOptional()
  status?: 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED';

  @ApiPropertyOptional({ example: '2026-12' })
  @Matches(/^\d{4}-\d{2}$/, { message: 'month must be in YYYY-MM format' })
  @IsOptional()
  month?: string;

  @ApiPropertyOptional({ example: '2026-01-01' })
  @IsDateString({}, { message: 'from date must be YYYY-MM-DD' })
  @IsOptional()
  from?: string;

  @ApiPropertyOptional({ example: '2026-12-31' })
  @IsDateString({}, { message: 'to date must be YYYY-MM-DD' })
  @IsOptional()
  to?: string;
}

export class StudentAchievementsQueryDto extends StudentPaginationQueryDto {
  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(80)
  @IsOptional()
  category?: string;
}

export class StudentNotificationsQueryDto extends StudentPaginationQueryDto {
  @ApiPropertyOptional({ default: false })
  @Transform(({ value }) => value === true || value === 'true')
  @IsBoolean()
  @IsOptional()
  unreadOnly = false;
}

export class RegisterDeviceTokenDto {
  @ApiProperty({ enum: ['ANDROID', 'IOS', 'WEB'], example: 'ANDROID' })
  @IsIn(['ANDROID', 'IOS', 'WEB'])
  platform!: 'ANDROID' | 'IOS' | 'WEB';

  @ApiProperty({ minLength: 10, maxLength: 4096 })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'FCM device token is required' })
  @MaxLength(4096)
  fcmToken!: string;
}

export class DeactivateDeviceTokenDto {
  @ApiProperty({ minLength: 10, maxLength: 4096 })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'FCM device token is required' })
  @MaxLength(4096)
  fcmToken!: string;
}

export interface StudentBeltRankDto {
  id: string;
  name: string;
  rankOrder: number;
  colorHex: string | null;
  isDan: boolean;
  karateStyleId: string;
  karateStyleName: string;
  karateStyleCode: string;
}

export interface StudentProfileDto {
  userId: string;
  membershipId: string;
  membershipNumber: string;
  membershipStatus: string;
  fullName: string;
  email: string;
  phone: string | null;
  dateOfBirth: string | null;
  ageYears?: number | null;
  dateOfJoining?: string | null;
  registrationDate?: string | null;
  gender?: string | null;
  bloodGroup?: string | null;
  photoUrl?: string | null;
  fatherName?: string | null;
  motherName?: string | null;
  primaryWhatsapp?: string | null;
  alternatePhone?: string | null;
  residentialAddress?: string | null;
  branchCode?: string | null;
  assignedMasterName?: string | null;
  assignedSeniorName?: string | null;
  danKyuGrade?: string | null;
  previousGradingDate?: string | null;
  nextGradingEligibleDate?: string | null;
  trainingBatchName?: string | null;
  trainingBatchSchedule?: string | null;
  guardianName: string | null;
  previousExperience: string | null;
  organisationId: string;
  organisationName: string;
  dojoId: string;
  dojoName: string;
  dojoCode: string;
  dojoLocation: string;
  joinedAt: string;
  karateStyleName: string | null;
  currentBeltRank: StudentBeltRankDto | null;
}

export interface StudentQrTokenDto {
  token: string;
  membershipId: string;
  membershipNumber: string;
  membershipStatus: string;
  fullName: string;
  organisationName: string;
  dojoName: string;
  karateStyleName: string | null;
  currentBeltName: string | null;
  currentBeltColorHex: string | null;
  issuedAtEpochMs: number;
  expiresAtEpochMs: number;
  ttlSeconds: number;
}

export interface StudentQrVerificationDto {
  valid: boolean;
  reason: string;
  membershipNumber: string | null;
  membershipStatus: string | null;
  dojoName: string | null;
  expiresAtEpochMs: number | null;
}

export interface StudentMonthlyAttendanceDto {
  month: string;
  presentCount: number;
  lateCount: number;
  absentCount: number;
  excusedCount: number;
  totalCount: number;
  attendancePercentage: number;
}

export interface StudentAttendanceSummaryDto {
  totalSessions: number;
  presentCount: number;
  absentCount: number;
  lateCount: number;
  excusedCount: number;
  attendancePercentage: number;
  latestAttendanceDate: string | null;
  monthlyBreakdown: StudentMonthlyAttendanceDto[];
}

export interface StudentAttendanceRecordDto {
  id: string;
  sessionId: string;
  sessionDate: string;
  sessionTitle: string;
  startTime: string | null;
  endTime: string | null;
  dojoName: string;
  status: string;
  notes: string | null;
  recordedAt: string;
}

export interface StudentAttendanceResponseDto {
  summary: StudentAttendanceSummaryDto;
  items: StudentAttendanceRecordDto[];
  page: number;
  limit: number;
  total: number;
  hasMore: boolean;
}

export interface StudentGradingRecordDto {
  id: string;
  gradingDate: string;
  passed: boolean;
  remarks: string | null;
  dojoName: string;
  fromBeltName: string | null;
  fromBeltColorHex: string | null;
  toBeltName: string;
  toBeltColorHex: string | null;
  toBeltIsDan: boolean;
  karateStyleName: string;
}

export interface StudentGradingResponseDto {
  karateStyleName: string | null;
  currentBeltRank: StudentBeltRankDto | null;
  latestGradingDate: string | null;
  beltCatalog: StudentBeltRankDto[];
  history: StudentGradingRecordDto[];
}

export interface StudentAchievementItemDto {
  id: string;
  achievementId: string;
  title: string;
  description: string | null;
  category: string | null;
  dojoName: string;
  awardedAt: string;
  notes: string | null;
}

export interface StudentCertificateItemDto {
  id: string;
  certificateNumber: string;
  title: string;
  issuedFor: string | null;
  issuedDate: string;
  dojoName: string;
  organisationName: string;
  hasDownloadableFile: boolean;
}

export interface StudentCertificateFileDto {
  certificateId: string;
  certificateNumber: string;
  fileName: string;
  mimeType: string;
  downloadUrl: string;
  expiresInSeconds: number;
}

export interface StudentFeeSummaryDto {
  currencyCode: 'INR';
  totalAssessedInr: string;
  totalPaidInr: string;
  totalOutstandingInr: string;
  pendingCount: number;
  latestPaymentDate: string | null;
}

export interface StudentFeeAssessmentDto {
  id: string;
  feeTypeName: string;
  feeTypeCode: string;
  billingCycle: string;
  billingPeriod: string;
  billingPeriodStart: string;
  billingPeriodEnd: string;
  currencyCode: string;
  amountDueInr: string;
  amountReceivedInr: string;
  outstandingBalanceInr: string;
  status: string;
  dueDate: string;
  isOverdue: boolean;
  notes: string | null;
  updatedAt: string;
}

export interface StudentFeesResponseDto {
  summary: StudentFeeSummaryDto;
  items: StudentFeeAssessmentDto[];
  page: number;
  limit: number;
  total: number;
  hasMore: boolean;
}

export interface StudentAnnouncementItemDto {
  id: string;
  organisationId: string;
  dojoId: string | null;
  dojoName: string | null;
  scope: 'ORGANISATION' | 'DOJO';
  isPublic: boolean;
  title: string;
  body: string;
  publishedAt: string;
  expiresAt: string | null;
}

export interface StudentNotificationItemDto {
  id: string;
  organisationId: string;
  dojoId: string | null;
  dojoName: string | null;
  title: string;
  body: string;
  notificationType: string;
  referenceType: string | null;
  referenceId: string | null;
  isRead: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface StudentNotificationsResponseDto {
  unreadCount: number;
  items: StudentNotificationItemDto[];
  page: number;
  limit: number;
  total: number;
  hasMore: boolean;
}

export interface StudentRecentActivityDto {
  id: string;
  activityType: 'ATTENDANCE' | 'GRADING' | 'CERTIFICATE' | 'FEE' | 'ANNOUNCEMENT';
  title: string;
  subtitle: string;
  occurredAt: string;
}

export interface StudentDashboardDto {
  profile: StudentProfileDto;
  qrPreview: StudentQrTokenDto;
  attendancePercentage: number;
  totalAttendanceSessions: number;
  achievementsCount: number;
  certificatesCount: number;
  pendingFeesCount: number;
  totalOutstandingInr: string;
  unreadNotificationsCount: number;
  recentActivities: StudentRecentActivityDto[];
}

export interface StudentDojoDto {
  dojoId: string;
  organisationId: string;
  organisationName: string;
  name: string;
  code: string;
  address: string | null;
  city: string | null;
  state: string | null;
  country: string;
  timezone: string;
  currencyCode: string;
  attendanceGraceMinutes: number;
  allowPublicRegistration: boolean;
}

export interface StudentFeeHistoryItemDto {
  id: string;
  assessmentId: string;
  feeTypeName: string;
  feeTypeCode: string;
  billingPeriod: string;
  previousStatus: string | null;
  newStatus: string;
  previousAmountReceivedInr: string | null;
  newAmountReceivedInr: string;
  deltaReceivedInr: string;
  recordedByName: string;
  reason: string | null;
  recordedAt: string;
}

export interface StudentFeeReceiptDto {
  receiptId?: string;
  receiptNumber: string;
  historyId: string;
  assessmentId: string;
  feeTypeName: string;
  billingPeriod: string;
  currencyCode: 'INR';
  amountPaidInr: string;
  cumulativePaidInr: string;
  balanceAfterInr?: string;
  paymentMethod?: string;
  paymentDate?: string;
  status: string;
  issuedByName: string;
  notes: string | null;
  issuedAt: string;
}

export interface StudentTournamentResultDto {
  judgeCount: number;
  droppedLowestScore: string;
  droppedHighestScore: string;
  finalScore: string;
  placementRank: number | null;
}

export interface StudentTournamentParticipationDto {
  participantId: string;
  tournamentId: string;
  tournamentTitle: string;
  venue: string | null;
  tournamentDate: string;
  tournamentStatus: string;
  categoryId: string;
  categoryType: string;
  kobudoEquipment: string | null;
  divisionName: string;
  seedNumber: number | null;
  participationStatus: string;
  scoresSubmittedCount: number;
  result: StudentTournamentResultDto | null;
}

export interface StudentEventRegistrationDto {
  registrationId: string;
  eventId: string;
  title: string;
  eventType: string;
  location: string | null;
  startsAt: string;
  endsAt: string;
  status: string;
  registeredAt: string;
}

export interface StudentDeviceTokenDto {
  id: string;
  platform: string;
  isActive: boolean;
  lastSeenAt: string;
}
