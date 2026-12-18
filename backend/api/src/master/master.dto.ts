import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform, Type } from 'class-transformer';
import {
  IsArray,
  IsBoolean,
  IsDateString,
  IsEmail,
  IsIn,
  IsInt,
  IsNotEmpty,
  IsNumber,
  IsOptional,
  IsString,
  IsUUID,
  Matches,
  Max,
  MaxLength,
  Min,
  MinLength,
} from 'class-validator';

export class MasterPaginationQueryDto {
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

export class MasterApplicationQueryDto extends MasterPaginationQueryDto {
  @ApiPropertyOptional({ enum: ['PENDING', 'NEEDS_CORRECTION', 'APPROVED', 'REJECTED'] })
  @IsIn(['PENDING', 'NEEDS_CORRECTION', 'APPROVED', 'REJECTED'])
  @IsOptional()
  status?: 'PENDING' | 'NEEDS_CORRECTION' | 'APPROVED' | 'REJECTED';

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  from?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  to?: string;
}

export class ReviewApplicationDto {
  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  reviewNotes?: string;
}

export class RejectApplicationDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'Rejection reason is required' })
  @MaxLength(1000)
  reason!: string;
}

export class RequestCorrectionDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'Correction details are required' })
  @MaxLength(1000)
  notes!: string;
}

export class MasterStudentQueryDto extends MasterPaginationQueryDto {
  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(120)
  @IsOptional()
  q?: string;

  @ApiPropertyOptional({ enum: ['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'] })
  @IsIn(['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'])
  @IsOptional()
  status?: 'ACTIVE' | 'SUSPENDED' | 'TRANSFERRED' | 'INACTIVE';

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  beltRankId?: string;
}

export class UpdateMasterStudentDto {
  @ApiPropertyOptional({ enum: ['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'] })
  @IsIn(['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'])
  @IsOptional()
  membershipStatus?: 'ACTIVE' | 'SUSPENDED' | 'TRANSFERRED' | 'INACTIVE';

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(30)
  @IsOptional()
  phone?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toLowerCase() : value))
  @IsEmail()
  @MaxLength(255)
  @IsOptional()
  email?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  reason?: string;
}

export class AssignSeniorDto {
  @ApiPropertyOptional({ format: 'uuid' })
  @IsUUID()
  @IsOptional()
  userId?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toLowerCase() : value))
  @IsEmail()
  @IsOptional()
  email?: string;
}

export class UpdateSeniorPermissionsDto {
  @ApiProperty({ type: [String] })
  @IsArray()
  @IsString({ each: true })
  permissionCodes!: string[];
}

export class CreateAttendanceSessionDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  sessionTitle!: string;

  @ApiProperty({ example: '2026-12-17' })
  @IsDateString()
  sessionDate!: string;

  @ApiPropertyOptional({ example: '06:30' })
  @IsString()
  @MaxLength(16)
  @IsOptional()
  startTime?: string;

  @ApiPropertyOptional({ example: '07:30' })
  @IsString()
  @MaxLength(16)
  @IsOptional()
  endTime?: string;
}

export class MarkAttendanceEntryDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  membershipId!: string;

  @ApiProperty({ enum: ['PRESENT', 'ABSENT', 'LATE', 'EXCUSED'] })
  @IsIn(['PRESENT', 'ABSENT', 'LATE', 'EXCUSED'])
  status!: 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED';

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  notes?: string;
}

export class BulkMarkAttendanceDto {
  @ApiProperty({ type: [MarkAttendanceEntryDto] })
  @IsArray()
  entries!: MarkAttendanceEntryDto[];
}

export class QrCheckInDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  token!: string;
}

export class RecordGradingDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  membershipId!: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  toBeltRankId!: string;

  @ApiProperty({ example: '2026-12-17' })
  @IsDateString()
  gradingDate!: string;

  @ApiProperty()
  @IsBoolean()
  passed!: boolean;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  remarks?: string;
}

export class AwardAchievementDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  membershipId!: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(180)
  title!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(80)
  @IsOptional()
  category?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  description?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  notes?: string;
}

export class IssueCertificateDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  membershipId!: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(150)
  @IsOptional()
  issuedFor?: string;

  @ApiProperty({ example: '2026-12-17' })
  @IsDateString()
  issuedDate!: string;
}

export class CreateFeeTypeDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  name!: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toUpperCase() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(50)
  code!: string;

  @ApiProperty({ example: '1500.00' })
  @Matches(/^\d+(\.\d{1,2})?$/, { message: 'Amount must be a valid INR value (e.g. 1500.00)' })
  defaultAmountInr!: string;

  @ApiProperty({ enum: ['MONTHLY', 'QUARTERLY', 'ANNUAL', 'ONE_TIME'] })
  @IsIn(['MONTHLY', 'QUARTERLY', 'ANNUAL', 'ONE_TIME'])
  billingCycle!: 'MONTHLY' | 'QUARTERLY' | 'ANNUAL' | 'ONE_TIME';
}

export class CreateFeeAssessmentDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  membershipId!: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  feeTypeId!: string;

  @ApiProperty({ example: '2026-12' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(40)
  billingPeriod!: string;

  @ApiProperty({ example: '2026-12-01' })
  @IsDateString()
  billingPeriodStart!: string;

  @ApiProperty({ example: '2026-12-31' })
  @IsDateString()
  billingPeriodEnd!: string;

  @ApiProperty({ example: '2026-12-10' })
  @IsDateString()
  dueDate!: string;

  @ApiProperty({ example: '1500.00' })
  @Matches(/^\d+(\.\d{1,2})?$/, { message: 'Amount due must be a valid INR decimal' })
  amountDueInr!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  notes?: string;
}

export class RecordManualFeePaymentDto {
  @ApiProperty({ example: '500.00' })
  @Matches(/^\d+(\.\d{1,2})?$/, { message: 'Payment amount must be a valid INR decimal' })
  amountReceivedInr!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  notes?: string;

  @ApiPropertyOptional({ description: 'Optional waive toggle when settling remaining balance' })
  @IsBoolean()
  @IsOptional()
  waiveRemaining?: boolean;
}

export class CreateMasterEventDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(2000)
  @IsOptional()
  description?: string;

  @ApiProperty({ example: 'SEMINAR' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toUpperCase() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(64)
  eventType!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(255)
  @IsOptional()
  location?: string;

  @ApiProperty()
  @IsDateString()
  startsAt!: string;

  @ApiProperty()
  @IsDateString()
  endsAt!: string;

  @ApiPropertyOptional({ default: false })
  @IsBoolean()
  @IsOptional()
  isPublic = false;

  @ApiPropertyOptional({ enum: ['STUDENT', 'SENIOR'] })
  @IsIn(['STUDENT', 'SENIOR'])
  @IsOptional()
  targetRole?: 'STUDENT' | 'SENIOR';

  @ApiPropertyOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @IsOptional()
  maxParticipants?: number;
}

export class UpdateMasterEventDto {
  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MinLength(2)
  @MaxLength(200)
  @IsOptional()
  title?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(2000)
  @IsOptional()
  description?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(255)
  @IsOptional()
  location?: string;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  isPublic?: boolean;
}

export class CreateMasterTournamentDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(2000)
  @IsOptional()
  description?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(255)
  @IsOptional()
  venue?: string;

  @ApiProperty({ example: '2027-01-20' })
  @IsDateString()
  tournamentDate!: string;

  @ApiPropertyOptional({ default: false })
  @IsBoolean()
  @IsOptional()
  isPublic = false;
}

export class CreateTournamentCategoryDto {
  @ApiProperty({ enum: ['KATA', 'KUMITE', 'KOBUDO'] })
  @IsIn(['KATA', 'KUMITE', 'KOBUDO'])
  categoryType!: 'KATA' | 'KUMITE' | 'KOBUDO';

  @ApiPropertyOptional({ enum: ['NUNCHAKU', 'SAI', 'BO', 'TEKKO'] })
  @IsIn(['NUNCHAKU', 'SAI', 'BO', 'TEKKO'])
  @IsOptional()
  kobudoEquipment?: 'NUNCHAKU' | 'SAI' | 'BO' | 'TEKKO';

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  divisionName!: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(64)
  @IsOptional()
  ageGroup?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(64)
  @IsOptional()
  beltGroup?: string;
}

export class RegisterTournamentParticipantDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  categoryId!: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  membershipId!: string;
}

export class AssignJudgeSlotDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  categoryId!: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  judgeUserId!: string;

  @ApiProperty({ minimum: 1, maximum: 5 })
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(5)
  judgeSlot!: number;
}

export class SubmitJudgeScoreDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  categoryId!: string;

  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  participantId!: string;

  @ApiProperty({ minimum: 1, maximum: 10 })
  @Type(() => Number)
  @IsNumber({ maxDecimalPlaces: 2 })
  @Min(1)
  @Max(10)
  rawScore!: number;
}

export class CreateMasterAnnouncementDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(4000)
  body!: string;

  @ApiPropertyOptional({ default: false })
  @IsBoolean()
  @IsOptional()
  isPublic = false;

  @ApiPropertyOptional({ enum: ['STUDENT', 'SENIOR'] })
  @IsIn(['STUDENT', 'SENIOR'])
  @IsOptional()
  targetRole?: 'STUDENT' | 'SENIOR';

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  expiresAt?: string;
}

export class UpdateDojoSettingsDto {
  @ApiPropertyOptional()
  @IsString()
  @MaxLength(500)
  @IsOptional()
  address?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(100)
  @IsOptional()
  city?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(100)
  @IsOptional()
  state?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(64)
  @IsOptional()
  timezone?: string;

  @ApiPropertyOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(180)
  @IsOptional()
  attendanceGraceMinutes?: number;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  allowPublicRegistration?: boolean;
}

export class MasterReportQueryDto {
  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  from?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  to?: string;
}
