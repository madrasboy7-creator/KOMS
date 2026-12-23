import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform, Type } from 'class-transformer';
import {
  IsArray,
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

export class PublicPaginationQueryDto {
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

export class DojoQueryDto extends PublicPaginationQueryDto {
  @ApiPropertyOptional({ description: 'Search by dojo name, code, area, PIN code, city, or state' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(120)
  @IsOptional()
  q?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(100)
  @IsOptional()
  city?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(120)
  @IsOptional()
  area?: string;

  @ApiPropertyOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(100)
  @IsOptional()
  state?: string;

  @ApiPropertyOptional({ description: 'Filter by karate style code or ID' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @MaxLength(80)
  @IsOptional()
  style?: string;

  @ApiPropertyOptional({ description: 'User latitude for nearest-dojo distance calculation' })
  @Type(() => Number)
  @IsNumber()
  @Min(-90)
  @Max(90)
  @IsOptional()
  lat?: number;

  @ApiPropertyOptional({ description: 'User longitude for nearest-dojo distance calculation' })
  @Type(() => Number)
  @IsNumber()
  @Min(-180)
  @Max(180)
  @IsOptional()
  lng?: number;

  @ApiPropertyOptional({ enum: ['nearest', 'name_asc', 'newest'], default: 'name_asc' })
  @IsIn(['nearest', 'name_asc', 'newest'])
  @IsOptional()
  sort?: 'nearest' | 'name_asc' | 'newest';
}

export class PublicEventQueryDto extends PublicPaginationQueryDto {
  @ApiPropertyOptional({ enum: ['upcoming', 'past', 'all'], default: 'upcoming' })
  @IsIn(['upcoming', 'past', 'all'])
  @IsOptional()
  timeframe: 'upcoming' | 'past' | 'all' = 'upcoming';

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  dojoId?: string;
}

export class PublicTournamentQueryDto extends PublicPaginationQueryDto {
  @ApiPropertyOptional({ enum: ['upcoming', 'past', 'all'], default: 'upcoming' })
  @IsIn(['upcoming', 'past', 'all'])
  @IsOptional()
  timeframe: 'upcoming' | 'past' | 'all' = 'upcoming';

  @ApiPropertyOptional()
  @IsUUID()
  @IsOptional()
  dojoId?: string;
}

export class CreatePublicStudentApplicationDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID('4', { message: 'Please select a valid dojo' })
  dojoId!: string;

  @ApiProperty({ example: 'Aarav Sharma' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'Applicant full name is required' })
  @MinLength(2, { message: 'Name must be at least 2 characters' })
  @MaxLength(200)
  applicantName!: string;

  @ApiProperty({ example: 'aarav@example.com' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toLowerCase() : value))
  @IsEmail({}, { message: 'Please enter a valid email address' })
  @MaxLength(255)
  applicantEmail!: string;

  @ApiProperty({ example: '+919876543210' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'Mobile number is required' })
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/, {
    message: 'Please enter a valid mobile or phone number',
  })
  @MaxLength(30)
  applicantPhone!: string;

  @ApiPropertyOptional({ example: '2010-05-14', description: 'ISO date YYYY-MM-DD' })
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value))
  @IsDateString({}, { message: 'Date of birth must be in YYYY-MM-DD format' })
  @IsOptional()
  dateOfBirth?: string;

  @ApiPropertyOptional({ example: 'Rajesh Sharma' })
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value.trim()))
  @IsString()
  @MaxLength(200)
  @IsOptional()
  guardianName?: string;

  @ApiPropertyOptional({ example: '2 years Shotokan basics' })
  @Transform(({ value }) => (typeof value === 'string' && value.trim() === '' ? undefined : value.trim()))
  @IsString()
  @MaxLength(2000)
  @IsOptional()
  previousExperience?: string;

  @ApiPropertyOptional({ example: 'Male' })
  @IsString()
  @MaxLength(32)
  @IsOptional()
  gender?: string;

  @ApiPropertyOptional({ example: 'O+' })
  @IsString()
  @MaxLength(16)
  @IsOptional()
  bloodGroup?: string;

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
  @MaxLength(30)
  @IsOptional()
  whatsappNumber?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(30)
  @IsOptional()
  alternateNumber?: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  address?: string;

  @ApiPropertyOptional()
  @IsString()
  @IsOptional()
  profilePhotoUrl?: string;
}

export class CreateTransferRequestDto {
  @ApiProperty({ format: 'uuid' })
  @IsUUID()
  targetDojoId!: string;

  @ApiPropertyOptional()
  @IsString()
  @MaxLength(1000)
  @IsOptional()
  reason?: string;
}

export class CreatePublicMasterApplicationDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  fullName!: string;

  @ApiProperty()
  @IsEmail()
  @MaxLength(255)
  email!: string;

  @ApiProperty()
  @IsString()
  @Matches(/^[+0-9][0-9\s\-()]{6,28}$/, { message: 'Valid phone number is required' })
  @MaxLength(30)
  phone!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  profilePhotoUrl?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  address?: string;

  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  dojoName!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  dojoLogoUrl?: string;

  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(1000)
  dojoAddress!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  categoryId?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  categoryName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  styleId?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  styleName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  dojoDescription?: string;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsString({ each: true })
  supportingDocs?: string[];

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  qualification?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(80)
  experienceYears?: number;
}

export interface PublicCategorySummary {
  id: string;
  name: string;
  code: string;
  description: string | null;
  imageUrl: string | null;
  displayOrder: number;
}

export interface PublicKarateStyleSummary {
  id: string;
  categoryId?: string | null;
  name: string;
  code: string;
  description: string | null;
  imageUrl?: string | null;
  features?: string[];
  displayOrder?: number;
}

export interface PublicOrganisationSummary {
  id: string;
  name: string;
  slug: string;
  karateStyles: PublicKarateStyleSummary[];
}

export interface PublicDojoSummary {
  id: string;
  organisationId: string;
  organisationName: string;
  name: string;
  code: string;
  address: string | null;
  area: string | null;
  city: string | null;
  district: string | null;
  state: string | null;
  pinCode: string | null;
  country: string;
  latitude: number | null;
  longitude: number | null;
  distanceKm: number | null;
  coverImageUrl: string | null;
  logoUrl?: string | null;
  description?: string | null;
  categoryId?: string | null;
  styleNames?: string[];
  socialLinks?: Record<string, string>;
  trainingInfo: string | null;
  entryFeeInr: number | null;
  monthlyFeeInr: number | null;
  masterName: string | null;
  masterBeltRank: string | null;
  masterExperienceYears: number | null;
  approvalStatus: string;
  googleMapsUrl: string | null;
  classDays: string[];
  contactNumber: string | null;
  karateStyles: PublicKarateStyleSummary[];
}

export interface PublicDojoMasterSummary {
  fullName: string;
  rank: string | null;
  experienceYears: number | null;
  trainedUnder: string | null;
  achievements: string | null;
  age: number | null;
  professionalWork: string | null;
  avatarUrl: string | null;
}

export interface PublicDojoInstructorItem {
  id: string;
  fullName: string;
  beltRank: string | null;
  experienceYears: number | null;
  profileImageUrl: string | null;
  isPrimary: boolean;
  status: string;
}

export interface PublicEventItem {
  id: string;
  organisationId: string;
  dojoId: string | null;
  dojoName: string | null;
  title: string;
  description: string | null;
  eventType: string;
  location: string | null;
  startsAt: string;
  endsAt: string;
  maxParticipants: number | null;
  bannerUrl?: string | null;
  registrationInfo?: string | null;
  contactInfo?: string | null;
}

export interface PublicDojoDetail extends PublicDojoSummary {
  contactNumber: string | null;
  email: string | null;
  master: PublicDojoMasterSummary | null;
  instructors: PublicDojoInstructorItem[];
  upcomingEvents: PublicEventItem[];
}

export interface PublicGalleryItem {
  id: string;
  organisationId: string;
  dojoId: string | null;
  dojoName: string | null;
  title: string;
  imageUrl: string;
  mimeType: string;
  createdAt: string;
}

export interface PublicTournamentCategoryItem {
  id: string;
  categoryType: string;
  kobudoEquipment: string | null;
  divisionName: string;
  ageGroup: string | null;
  beltGroup: string | null;
}

export interface PublicTournamentItem {
  id: string;
  organisationId: string;
  hostDojoId: string | null;
  hostDojoName: string | null;
  title: string;
  description: string | null;
  venue: string | null;
  tournamentDate: string;
  status: string;
  categories: PublicTournamentCategoryItem[];
}

export interface PublicAnnouncementItem {
  id: string;
  organisationId: string;
  dojoId: string | null;
  dojoName: string | null;
  title: string;
  shortDescription?: string | null;
  body: string;
  coverImageUrl?: string | null;
  publishedAt: string;
  expiresAt: string | null;
}

export interface PublicHomeResponse {
  organisations: PublicOrganisationSummary[];
  featuredDojos: PublicDojoSummary[];
  upcomingEvents: PublicEventItem[];
  upcomingTournaments: PublicTournamentItem[];
  announcements: PublicAnnouncementItem[];
}

export interface PaginatedResponse<T> {
  items: T[];
  page: number;
  limit: number;
  total: number;
  hasMore: boolean;
}

export interface StudentApplicationAcknowledgement {
  applicationId: string;
  referenceCode: string;
  organisationId: string;
  dojoId: string;
  dojoName: string;
  applicantName: string;
  applicantEmail: string;
  status: 'PENDING';
  submittedAt: string;
  message: string;
}

export interface MasterApplicationAcknowledgement {
  authorisationId: string;
  applicationCode: string;
  applicantName: string;
  applicantEmail: string;
  dojoName: string;
  status: 'PENDING';
  submittedAt: string;
  message: string;
}
