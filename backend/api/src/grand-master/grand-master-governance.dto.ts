import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import {
  ArrayMinSize,
  IsArray,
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
  ValidateNested,
} from 'class-validator';

export const DAN_RANKS = [
  '1st Dan',
  '2nd Dan',
  '3rd Dan',
  '4th Dan',
  '5th Dan',
  '6th Dan',
  '7th Dan',
  '8th Dan',
  '9th Dan',
  '10th Dan',
] as const;

export const WEEKDAYS = [
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday',
  'Sunday',
] as const;

export class MasterAuthQueryDto {
  @ApiPropertyOptional({ enum: ['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'REVOKED', 'ALL'] })
  @IsOptional()
  @IsIn(['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'REVOKED', 'ALL'])
  status?: string = 'ALL';

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  q?: string;
}

export class CreateMasterAuthorisationDto {
  @ApiProperty()
  @IsUUID()
  userId!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  qualification?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(80)
  experienceYears?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  trainedUnder?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  achievements?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  notes?: string;

  @ApiPropertyOptional({ enum: ['PENDING', 'APPROVED'], default: 'APPROVED' })
  @IsOptional()
  @IsIn(['PENDING', 'APPROVED'])
  status?: 'PENDING' | 'APPROVED' = 'APPROVED';
}

export class UpdateMasterAuthStatusDto {
  @ApiProperty({ enum: ['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'REVOKED'] })
  @IsIn(['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'REVOKED'])
  status!: 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED' | 'REVOKED';

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  notes?: string;
}

export class DojoAppQueryDto {
  @ApiPropertyOptional({ enum: ['PENDING', 'NEEDS_CORRECTION', 'APPROVED', 'REJECTED', 'ALL'] })
  @IsOptional()
  @IsIn(['PENDING', 'NEEDS_CORRECTION', 'APPROVED', 'REJECTED', 'ALL'])
  status?: string = 'ALL';

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  q?: string;
}

export class ReviewDojoApplicationDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  reviewNotes?: string;
}

export class RejectDojoApplicationDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  reviewNotes!: string;
}

export class RegisterMasterAccountDto {
  @ApiProperty({ example: 'Rubeshwaren' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  fullName!: string;

  @ApiProperty({ example: '8838343872' })
  @IsString()
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/, { message: 'Valid phone number is required' })
  @MaxLength(30)
  phone!: string;

  @ApiPropertyOptional({ example: 'rubeshwaren@koms.in' })
  @IsOptional()
  @IsEmail()
  @MaxLength(255)
  email?: string;

  @ApiProperty({ example: 16 })
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(80)
  experienceYears!: number;

  @ApiProperty({ enum: DAN_RANKS, example: '2nd Dan' })
  @IsIn(DAN_RANKS)
  beltRank!: (typeof DAN_RANKS)[number];

  @ApiProperty({ example: 24 })
  @Type(() => Number)
  @IsInt()
  @Min(16)
  @Max(100)
  age!: number;

  @ApiPropertyOptional({ example: 'Kubendren - 3rd Dan' })
  @IsOptional()
  @IsString()
  @MaxLength(200)
  trainedUnder?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  achievements?: string;

  @ApiPropertyOptional({ example: 'Full Stack Developer' })
  @IsOptional()
  @IsString()
  @MaxLength(200)
  professionalWork?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  profileImageUrl?: string;
}

export class DojoInstructorInputDto {
  @ApiProperty({ example: 'Rubeshwaren' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  fullName!: string;

  @ApiPropertyOptional({ example: '8838343872' })
  @IsOptional()
  @IsString()
  @MaxLength(30)
  phone?: string;

  @ApiPropertyOptional({ example: '2nd Dan' })
  @IsOptional()
  @IsString()
  @MaxLength(80)
  beltRank?: string;

  @ApiPropertyOptional({ example: 16 })
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(80)
  experienceYears?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  profileImageUrl?: string;

  @ApiPropertyOptional({ enum: ['ACTIVE', 'INACTIVE'], default: 'ACTIVE' })
  @IsOptional()
  @IsIn(['ACTIVE', 'INACTIVE'])
  status?: 'ACTIVE' | 'INACTIVE' = 'ACTIVE';
}

export class RegisterDojoDto {
  @ApiProperty({ example: 'Ranga Nagar Dojo' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  dojoName!: string;

  @ApiPropertyOptional({ example: 'CHN-RNG' })
  @IsOptional()
  @IsString()
  @MaxLength(50)
  dojoCode?: string;

  @ApiProperty({ description: 'Primary Master userId' })
  @IsUUID()
  primaryMasterUserId!: string;

  @ApiProperty({ type: [String], example: ['Saturday', 'Sunday'] })
  @IsArray()
  @ArrayMinSize(1)
  @IsIn(WEEKDAYS, { each: true })
  classDays!: string[];

  @ApiProperty({ example: 700 })
  @Type(() => Number)
  @IsNumber()
  @Min(0)
  entryFeeInr!: number;

  @ApiProperty({ example: 200 })
  @Type(() => Number)
  @IsNumber()
  @Min(0)
  monthlyFeeInr!: number;

  @ApiProperty({ example: 'https://maps.google.com/?q=13.0827,80.2707' })
  @IsString()
  @IsNotEmpty()
  googleMapsUrl!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsNumber()
  @Min(-90)
  @Max(90)
  latitude?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsNumber()
  @Min(-180)
  @Max(180)
  longitude?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  address?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  area?: string;

  @ApiPropertyOptional({ example: 'Chennai' })
  @IsOptional()
  @IsString()
  @MaxLength(100)
  city?: string;

  @ApiProperty({ example: '8838343872' })
  @IsString()
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/, { message: 'Valid contact number is required' })
  @MaxLength(30)
  contactNumber!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  coverImageUrl?: string;

  @ApiPropertyOptional({ type: [DojoInstructorInputDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => DojoInstructorInputDto)
  additionalInstructors?: DojoInstructorInputDto[];
}

export class RegisterCandidateAccountDto {
  @ApiProperty({ example: 'Aarav Kumar' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  fullName!: string;

  @ApiProperty({ example: '9876543210' })
  @IsString()
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/)
  @MaxLength(30)
  phone!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsEmail()
  @MaxLength(255)
  email?: string;
}

export class OnboardingMasterDojoDto {
  @ApiProperty({ type: RegisterMasterAccountDto })
  @ValidateNested()
  @Type(() => RegisterMasterAccountDto)
  master!: RegisterMasterAccountDto;

  @ApiProperty({ example: 'Ranga Nagar Dojo' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  dojoName!: string;

  @ApiPropertyOptional({ example: 'CHN-RNG' })
  @IsOptional()
  @IsString()
  @MaxLength(50)
  dojoCode?: string;

  @ApiProperty({ type: [String], example: ['Saturday', 'Sunday'] })
  @IsArray()
  @ArrayMinSize(1)
  @IsIn(WEEKDAYS, { each: true })
  classDays!: string[];

  @ApiProperty({ example: 700 })
  @Type(() => Number)
  @IsNumber()
  @Min(0)
  entryFeeInr!: number;

  @ApiProperty({ example: 200 })
  @Type(() => Number)
  @IsNumber()
  @Min(0)
  monthlyFeeInr!: number;

  @ApiProperty({ example: 'https://maps.google.com/?q=13.0827,80.2707' })
  @IsString()
  @IsNotEmpty()
  googleMapsUrl!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsNumber()
  @Min(-90)
  @Max(90)
  latitude?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsNumber()
  @Min(-180)
  @Max(180)
  longitude?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  address?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  area?: string;

  @ApiPropertyOptional({ example: 'Chennai' })
  @IsOptional()
  @IsString()
  @MaxLength(100)
  city?: string;

  @ApiProperty({ example: '8838343872' })
  @IsString()
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/)
  @MaxLength(30)
  contactNumber!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  coverImageUrl?: string;

  @ApiPropertyOptional({ type: [DojoInstructorInputDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => DojoInstructorInputDto)
  additionalInstructors?: DojoInstructorInputDto[];
}

export class MasterApplicationQueryDto {
  @ApiPropertyOptional({
    enum: ['ALL', 'PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'ACTION_REQUIRED'],
  })
  @IsOptional()
  @IsIn(['ALL', 'PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'ACTION_REQUIRED'])
  status?: string = 'ALL';

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  q?: string;
}

export class ApproveMasterApplicationDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  remarks?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  dojoId?: string;
}

export class RejectMasterApplicationDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  reason!: string;
}

export class RequestCorrectionMasterApplicationDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  comments!: string;
}

export class SuspendOrReactivateMasterDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  remarks?: string;
}

export class EditApprovedMasterDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  fullName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(30)
  phone?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  qualification?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(80)
  experienceYears?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  categoryName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  styleName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  dojoName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  notes?: string;
}
