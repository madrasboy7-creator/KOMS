import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform, Type } from 'class-transformer';
import {
  IsArray,
  IsBoolean,
  IsDateString,
  IsIn,
  IsInt,
  IsNotEmpty,
  IsObject,
  IsOptional,
  IsString,
  IsUrl,
  IsUUID,
  Max,
  MaxLength,
  Min,
  MinLength,
  ValidateNested,
} from 'class-validator';

export const ALLOWED_CMS_PAGE_KEYS = [
  'home',
  'about',
  'contact',
  'footer',
  'navigation',
  'dojo_directory',
  'events',
  'tournaments',
  'gallery',
] as const;

export const ALLOWED_CMS_SECTION_TYPES = [
  'HERO',
  'TEXT',
  'IMAGE_TEXT',
  'ABOUT_BLOCK',
  'PROMO_BANNER',
  'INFO_CARD',
  'FEATURED_DOJOS',
  'CATEGORIES_GRID',
  'STYLES_GRID',
  'EVENT_CARDS',
  'TOURNAMENT_CARDS',
  'GALLERY_GRID',
  'HIGHLIGHTS',
  'CONTACT_INFO',
  'FAQ_LIST',
  'FOOTER_LINKS',
  'CTA',
] as const;

export class CmsSectionInputDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(80)
  sectionKey!: string;

  @ApiProperty({ enum: ALLOWED_CMS_SECTION_TYPES })
  @IsIn(ALLOWED_CMS_SECTION_TYPES)
  sectionType!: (typeof ALLOWED_CMS_SECTION_TYPES)[number];

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  title?: string | null;

  @ApiProperty({ default: 0 })
  @IsInt()
  @Min(0)
  @Max(500)
  sortOrder!: number;

  @ApiProperty({ default: true })
  @IsBoolean()
  isVisible!: boolean;

  @ApiProperty({ type: Object })
  @IsObject()
  config!: Record<string, unknown>;
}

export class SaveCmsDraftDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  title!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(300)
  subtitle?: string | null;

  @ApiPropertyOptional({ type: Object })
  @IsOptional()
  @IsObject()
  draftConfig?: Record<string, unknown>;

  @ApiPropertyOptional({ type: [CmsSectionInputDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => CmsSectionInputDto)
  sections?: CmsSectionInputDto[];
}

export class PublishCmsPageDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(500)
  changeNote?: string;
}

export class RegisterMediaAssetDto {
  @ApiProperty({ example: 'koms-media' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  bucketName!: string;

  @ApiProperty({ example: 'org/hero-banner.jpg' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  objectPath!: string;

  @ApiProperty({ example: 'image/jpeg' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  mimeType!: string;

  @ApiProperty({ default: 0 })
  @IsInt()
  @Min(0)
  byteSize!: number;

  @ApiPropertyOptional({ enum: ['PUBLIC', 'PRIVATE'], default: 'PUBLIC' })
  @IsOptional()
  @IsIn(['PUBLIC', 'PRIVATE'])
  visibility?: 'PUBLIC' | 'PRIVATE' = 'PUBLIC';

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  dojoId?: string;
}

export class CreateGmEventDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(4000)
  description?: string;

  @ApiProperty({ example: 'SEMINAR' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(64)
  eventType!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(255)
  location?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  dojoId?: string | null;

  @ApiProperty()
  @IsDateString()
  startsAt!: string;

  @ApiProperty()
  @IsDateString()
  endsAt!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  @Min(1)
  maxParticipants?: number;

  @ApiPropertyOptional({ default: true })
  @IsOptional()
  @IsBoolean()
  isPublic?: boolean = true;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  bannerUrl?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  registrationInfo?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(500)
  contactInfo?: string;

  @ApiPropertyOptional({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'], default: 'PUBLISHED' })
  @IsOptional()
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status?: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED' = 'PUBLISHED';

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  sendNotification?: boolean = false;

  @ApiPropertyOptional({ type: [String], enum: ['MASTER', 'SENIOR', 'STUDENT'] })
  @IsOptional()
  @IsArray()
  @IsIn(['MASTER', 'SENIOR', 'STUDENT'], { each: true })
  targetRoles?: Array<'MASTER' | 'SENIOR' | 'STUDENT'>;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsUUID('all', { each: true })
  targetDojoIds?: string[];
}

export class UpdateGmEventDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  title?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(4000)
  description?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(255)
  location?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsDateString()
  startsAt?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsDateString()
  endsAt?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isPublic?: boolean;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  bannerUrl?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  registrationInfo?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(500)
  contactInfo?: string;

  @ApiPropertyOptional({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'] })
  @IsOptional()
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status?: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED';

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  sendNotification?: boolean;
}

export class CreateGmTournamentDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(4000)
  description?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(255)
  venue?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  hostDojoId?: string | null;

  @ApiProperty({ example: '2027-01-20' })
  @IsDateString()
  tournamentDate!: string;

  @ApiPropertyOptional({ default: true })
  @IsOptional()
  @IsBoolean()
  isPublic?: boolean = true;

  @ApiPropertyOptional({ enum: ['DRAFT', 'SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'] })
  @IsOptional()
  @IsIn(['DRAFT', 'SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'])
  status?: string = 'SCHEDULED';

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  sendNotification?: boolean = false;

  @ApiPropertyOptional({ type: [String], enum: ['MASTER', 'SENIOR', 'STUDENT'] })
  @IsOptional()
  @IsArray()
  @IsIn(['MASTER', 'SENIOR', 'STUDENT'], { each: true })
  targetRoles?: Array<'MASTER' | 'SENIOR' | 'STUDENT'>;
}

export class UpdateGmTournamentDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  title?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(4000)
  description?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(255)
  venue?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsDateString()
  tournamentDate?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isPublic?: boolean;

  @ApiPropertyOptional({ enum: ['DRAFT', 'SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'] })
  @IsOptional()
  @IsIn(['DRAFT', 'SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'])
  status?: string;
}

export class AddGmTournamentCategoryDto {
  @ApiProperty({ enum: ['KATA', 'KUMITE', 'KOBUDO'] })
  @IsIn(['KATA', 'KUMITE', 'KOBUDO'])
  categoryType!: 'KATA' | 'KUMITE' | 'KOBUDO';

  @ApiPropertyOptional({ enum: ['NUNCHAKU', 'SAI', 'BO', 'TEKKO'] })
  @IsOptional()
  @IsIn(['NUNCHAKU', 'SAI', 'BO', 'TEKKO'])
  kobudoEquipment?: 'NUNCHAKU' | 'SAI' | 'BO' | 'TEKKO' | null;

  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(150)
  divisionName!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(64)
  ageGroup?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(64)
  beltGroup?: string;
}

export class AssignGmJudgeDto {
  @ApiProperty()
  @IsUUID()
  categoryId!: string;

  @ApiProperty()
  @IsUUID()
  judgeUserId!: string;

  @ApiProperty({ minimum: 1, maximum: 5 })
  @IsInt()
  @Min(1)
  @Max(5)
  judgeSlot!: number;
}

export class SendGmNotificationDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(200)
  title!: string;

  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(2000)
  body!: string;

  @ApiPropertyOptional({ example: 'ANNOUNCEMENT' })
  @IsOptional()
  @IsString()
  @MaxLength(64)
  notificationType?: string = 'ANNOUNCEMENT';

  @ApiPropertyOptional({ type: [String], enum: ['MASTER', 'SENIOR', 'STUDENT'] })
  @IsOptional()
  @IsArray()
  @IsIn(['MASTER', 'SENIOR', 'STUDENT'], { each: true })
  targetRoles?: Array<'MASTER' | 'SENIOR' | 'STUDENT'>;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsUUID('all', { each: true })
  targetDojoIds?: string[];

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(64)
  referenceType?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  referenceId?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUrl({ protocols: ['https'], require_protocol: true })
  @MaxLength(1000)
  imageUrl?: string;
}

export class TournamentCandidateDecisionDto {
  @ApiProperty({ enum: ['APPROVED', 'REJECTED', 'CHANGES_REQUESTED'] })
  @IsIn(['APPROVED', 'REJECTED', 'CHANGES_REQUESTED'])
  decision!: 'APPROVED' | 'REJECTED' | 'CHANGES_REQUESTED';

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(500)
  remarks?: string;
}

export class CreateGmGradingEventDto {
  @ApiProperty()
  @IsString()
  @MinLength(3)
  @MaxLength(200)
  title!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(4000)
  description?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(255)
  location?: string;

  @ApiProperty()
  @IsDateString()
  startsAt!: string;

  @ApiProperty()
  @IsDateString()
  endsAt!: string;

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  isPublic?: boolean = false;

  @ApiPropertyOptional({ default: true })
  @IsOptional()
  @IsBoolean()
  sendNotification?: boolean = true;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsUUID('all', { each: true })
  targetDojoIds?: string[];
}

export class ApproveGradingProgressionDto {
  @ApiProperty()
  @IsBoolean()
  approve!: boolean;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(500)
  remarks?: string;
}

export class CreatePublicCategoryDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  name!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(40)
  code?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  description?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  imageUrl?: string;

  @ApiPropertyOptional({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'], default: 'PUBLISHED' })
  @IsOptional()
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status?: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED' = 'PUBLISHED';

  @ApiPropertyOptional({ default: 0 })
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(1000)
  displayOrder?: number = 0;
}

export class UpdatePublicCategoryDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  name?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  description?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  imageUrl?: string | null;

  @ApiPropertyOptional({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'] })
  @IsOptional()
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status?: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED';

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(1000)
  displayOrder?: number;
}

export class CreatePublicStyleDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  name!: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(40)
  code?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  categoryId?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  description?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  imageUrl?: string;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsString({ each: true })
  features?: string[];

  @ApiPropertyOptional({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'], default: 'PUBLISHED' })
  @IsOptional()
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status?: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED' = 'PUBLISHED';

  @ApiPropertyOptional({ default: 0 })
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(1000)
  displayOrder?: number = 0;
}

export class UpdatePublicStyleDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  name?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  categoryId?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  description?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  imageUrl?: string | null;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsString({ each: true })
  features?: string[];

  @ApiPropertyOptional({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'] })
  @IsOptional()
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status?: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED';

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(0)
  @Max(1000)
  displayOrder?: number;
}

export class UpdatePublishStatusDto {
  @ApiProperty({ enum: ['DRAFT', 'PUBLISHED', 'UNPUBLISHED'] })
  @IsIn(['DRAFT', 'PUBLISHED', 'UNPUBLISHED'])
  status!: 'DRAFT' | 'PUBLISHED' | 'UNPUBLISHED';
}

export class UpdatePublicDojoInfoDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(200)
  name?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  logoUrl?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(1000)
  coverImageUrl?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(2000)
  description?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsUUID()
  categoryId?: string | null;

  @ApiPropertyOptional({ type: [String] })
  @IsOptional()
  @IsArray()
  @IsString({ each: true })
  styleNames?: string[];

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(120)
  area?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(100)
  city?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(100)
  state?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(30)
  contactNumber?: string | null;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(255)
  email?: string | null;

  @ApiPropertyOptional({ type: Object })
  @IsOptional()
  @IsObject()
  socialLinks?: Record<string, string>;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isPublic?: boolean;
}

export class ReplaceMediaAssetDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  objectPath!: string;

  @ApiProperty()
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  mimeType!: string;

  @ApiProperty()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  byteSize!: number;
}
