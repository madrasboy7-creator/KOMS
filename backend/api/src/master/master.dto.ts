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

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  batchId?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  dojoId?: string;
}

export class CreateTrainingBatchDto {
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
  @MaxLength(40)
  code!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(255)
  @IsOptional()
  scheduleSummary?: string;

  @ApiPropertyOptional({ example: '06:30' })
  @IsString()
  @MaxLength(16)
  @IsOptional()
  startTime?: string;

  @ApiPropertyOptional({ example: '08:00' })
  @IsString()
  @MaxLength(16)
  @IsOptional()
  endTime?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(150)
  @IsOptional()
  instructorName?: string;

  @ApiPropertyOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(500)
  @IsOptional()
  maxCapacity?: number;
}

export class UpdateTrainingBatchDto {
  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MinLength(2)
  @MaxLength(120)
  @IsOptional()
  name?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(255)
  @IsOptional()
  scheduleSummary?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(16)
  @IsOptional()
  startTime?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(16)
  @IsOptional()
  endTime?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(150)
  @IsOptional()
  instructorName?: string;

  @ApiPropertyOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(500)
  @IsOptional()
  maxCapacity?: number;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  isActive?: boolean;
}

export class CreateMasterStudentDto {
  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  fullName!: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toLowerCase() : value))
  @IsEmail()
  @MaxLength(255)
  email!: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(30)
  primaryWhatsapp!: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(30)
  @IsOptional()
  alternatePhone?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  dateOfBirth?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  dateOfJoining?: string;

  @ApiPropertyOptional({ enum: ['MALE', 'FEMALE', 'OTHER'] })
  @IsIn(['MALE', 'FEMALE', 'OTHER'])
  @IsOptional()
  gender?: 'MALE' | 'FEMALE' | 'OTHER';

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(16)
  @IsOptional()
  bloodGroup?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  photoUrl?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  photoMediaId?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(200)
  @IsOptional()
  fatherName?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(200)
  @IsOptional()
  motherName?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  residentialAddress?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(80)
  @IsOptional()
  branchCode?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  assignedMasterUserId?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  assignedSeniorUserId?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  karateStyleId?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  currentBeltRankId?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(64)
  @IsOptional()
  danKyuGrade?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  previousGradingDate?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  nextGradingEligibleDate?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  trainingBatchId?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  registrationDate?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(120)
  @IsOptional()
  emergencyContact?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  medicalNotes?: string;
}

export class UpdateMasterStudentDto {
  @ApiPropertyOptional({ enum: ['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'] })
  @IsIn(['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'])
  @IsOptional()
  membershipStatus?: 'ACTIVE' | 'SUSPENDED' | 'TRANSFERRED' | 'INACTIVE';

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(200)
  @IsOptional()
  fullName?: string;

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

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  dateOfBirth?: string | null;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  dateOfJoining?: string | null;

  @ApiPropertyOptional({ enum: ['MALE', 'FEMALE', 'OTHER'] })
  @IsIn(['MALE', 'FEMALE', 'OTHER'])
  @IsOptional()
  gender?: 'MALE' | 'FEMALE' | 'OTHER' | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(16)
  @IsOptional()
  bloodGroup?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  photoUrl?: string | null;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  photoMediaId?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(200)
  @IsOptional()
  fatherName?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(200)
  @IsOptional()
  motherName?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(30)
  @IsOptional()
  primaryWhatsapp?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(30)
  @IsOptional()
  alternatePhone?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  residentialAddress?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(80)
  @IsOptional()
  branchCode?: string | null;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  assignedMasterUserId?: string | null;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  assignedSeniorUserId?: string | null;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  karateStyleId?: string | null;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  currentBeltRankId?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(64)
  @IsOptional()
  danKyuGrade?: string | null;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  previousGradingDate?: string | null;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  nextGradingEligibleDate?: string | null;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  trainingBatchId?: string | null;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  registrationDate?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(120)
  @IsOptional()
  emergencyContact?: string | null;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  medicalNotes?: string | null;
}

export class UpdateStudentStatusDto {
  @ApiProperty({ enum: ['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'] })
  @IsIn(['ACTIVE', 'SUSPENDED', 'TRANSFERRED', 'INACTIVE'])
  status!: 'ACTIVE' | 'SUSPENDED' | 'TRANSFERRED' | 'INACTIVE';

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  reason?: string;
}

export class AddStudentDocumentDto {
  @ApiProperty({ enum: ['PHOTO', 'ID_PROOF', 'MEDICAL', 'CONSENT', 'CERTIFICATE', 'OTHER'] })
  @IsIn(['PHOTO', 'ID_PROOF', 'MEDICAL', 'CONSENT', 'CERTIFICATE', 'OTHER'])
  documentType!: 'PHOTO' | 'ID_PROOF' | 'MEDICAL' | 'CONSENT' | 'CERTIFICATE' | 'OTHER';

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(160)
  title!: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  mediaObjectId?: string;

  @ApiProperty()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  fileUrl!: string;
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

export class MasterAttendanceQueryDto extends MasterPaginationQueryDto {
  @ApiPropertyOptional({ example: '2026-12-26' })
  @IsDateString()
  @IsOptional()
  date?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  from?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  to?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  batchId?: string;
}

export class AttendanceReportQueryDto {
  @ApiPropertyOptional({ enum: ['DAILY', 'WEEKLY', 'MONTHLY'], default: 'MONTHLY' })
  @IsIn(['DAILY', 'WEEKLY', 'MONTHLY'])
  @IsOptional()
  period: 'DAILY' | 'WEEKLY' | 'MONTHLY' = 'MONTHLY';

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  from?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  to?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  batchId?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  membershipId?: string;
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

  @ApiPropertyOptional({ format: 'uuid' })
  @IsUUID()
  @IsOptional()
  trainingBatchId?: string;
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

  @ApiPropertyOptional({ description: 'Client idempotency key for offline sync deduplication' })
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(120)
  @IsOptional()
  clientMutationId?: string;

  @ApiPropertyOptional({ description: 'Original offline capture timestamp ISO8601' })
  @IsDateString()
  @IsOptional()
  clientMarkedAt?: string;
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

  @ApiPropertyOptional({
    enum: ['ADMISSION', 'MONTHLY_TRAINING', 'ANNUAL', 'GRADING', 'TOURNAMENT', 'OTHER'],
    default: 'OTHER',
  })
  @IsIn(['ADMISSION', 'MONTHLY_TRAINING', 'ANNUAL', 'GRADING', 'TOURNAMENT', 'OTHER'])
  @IsOptional()
  feeCategory?: 'ADMISSION' | 'MONTHLY_TRAINING' | 'ANNUAL' | 'GRADING' | 'TOURNAMENT' | 'OTHER';

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(500)
  @IsOptional()
  description?: string;
}

export class UpdateFeeTypeDto {
  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  @IsOptional()
  name?: string;

  @ApiPropertyOptional()
  @Matches(/^\d+(\.\d{1,2})?$/, { message: 'Amount must be a valid INR value (e.g. 1500.00)' })
  @IsOptional()
  defaultAmountInr?: string;

  @ApiPropertyOptional({ enum: ['MONTHLY', 'QUARTERLY', 'ANNUAL', 'ONE_TIME'] })
  @IsIn(['MONTHLY', 'QUARTERLY', 'ANNUAL', 'ONE_TIME'])
  @IsOptional()
  billingCycle?: 'MONTHLY' | 'QUARTERLY' | 'ANNUAL' | 'ONE_TIME';

  @ApiPropertyOptional({
    enum: ['ADMISSION', 'MONTHLY_TRAINING', 'ANNUAL', 'GRADING', 'TOURNAMENT', 'OTHER'],
  })
  @IsIn(['ADMISSION', 'MONTHLY_TRAINING', 'ANNUAL', 'GRADING', 'TOURNAMENT', 'OTHER'])
  @IsOptional()
  feeCategory?: 'ADMISSION' | 'MONTHLY_TRAINING' | 'ANNUAL' | 'GRADING' | 'TOURNAMENT' | 'OTHER';

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(500)
  @IsOptional()
  description?: string;

  @ApiPropertyOptional()
  @IsBoolean()
  @IsOptional()
  isActive?: boolean;
}

export class MasterFeeQueryDto extends MasterPaginationQueryDto {
  @ApiPropertyOptional({ enum: ['PAID', 'PENDING', 'PARTIAL', 'WAIVED'] })
  @IsIn(['PAID', 'PENDING', 'PARTIAL', 'WAIVED'])
  @IsOptional()
  status?: 'PAID' | 'PENDING' | 'PARTIAL' | 'WAIVED';

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(40)
  @IsOptional()
  billingPeriod?: string;

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  membershipId?: string;
}

export class MasterFeeReportQueryDto {
  @ApiPropertyOptional({ example: '2026-12' })
  @Matches(/^\d{4}-\d{2}$/, { message: 'month must be in YYYY-MM format' })
  @IsOptional()
  month?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  from?: string;

  @ApiPropertyOptional()
  @IsDateString()
  @IsOptional()
  to?: string;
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

  @ApiPropertyOptional({ enum: ['CASH', 'BANK_TRANSFER', 'OTHER'], default: 'CASH' })
  @IsIn(['CASH', 'BANK_TRANSFER', 'OTHER'])
  @IsOptional()
  paymentMethod?: 'CASH' | 'BANK_TRANSFER' | 'OTHER';

  @ApiPropertyOptional({ example: '2026-12-26' })
  @IsDateString()
  @IsOptional()
  paymentDate?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value?.trim()))
  @IsString()
  @MaxLength(200)
  @IsOptional()
  referenceNote?: string;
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
