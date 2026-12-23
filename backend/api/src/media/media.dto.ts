import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import { IsIn, IsInt, IsNotEmpty, IsOptional, IsString, IsUUID, Max, MaxLength, Min } from 'class-validator';

export const ALLOWED_IMAGE_MIME_TYPES = [
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
  'application/pdf',
] as const;

export const MAX_MEDIA_UPLOAD_BYTES = 5 * 1024 * 1024; // 5 MB

const ALLOWED_BUCKETS = [
  'koms-public',
  'koms-private',
  'dojo-documents',
  'master-certificates',
  'tournament-assets',
  'organisation-assets',
  'grading-certificates',
] as const;

export type AllowedMediaBucket = (typeof ALLOWED_BUCKETS)[number];

export class CreateSignedUploadDto {
  @ApiProperty({ enum: ALLOWED_BUCKETS })
  @IsIn(ALLOWED_BUCKETS)
  bucketName!: AllowedMediaBucket;

  @ApiProperty({ example: 'dojos/ranga-nagar/cover.jpg' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(500)
  objectPath!: string;

  @ApiProperty({ example: 'image/jpeg', enum: ALLOWED_IMAGE_MIME_TYPES })
  @IsString()
  @IsNotEmpty()
  @IsIn(ALLOWED_IMAGE_MIME_TYPES, {
    message: 'Unsupported file type. Allowed: JPEG, PNG, WebP, or PDF.',
  })
  @MaxLength(120)
  mimeType!: string;

  @ApiProperty({ example: 102400 })
  @Type(() => Number)
  @IsInt()
  @Min(1)
  @Max(MAX_MEDIA_UPLOAD_BYTES, { message: 'File size exceeds 5 MB limit.' })
  byteSize!: number;

  @ApiPropertyOptional({ enum: ['PUBLIC', 'PRIVATE'], default: 'PRIVATE' })
  @IsOptional()
  @IsIn(['PUBLIC', 'PRIVATE'])
  visibility?: 'PUBLIC' | 'PRIVATE' = 'PRIVATE';

  @ApiPropertyOptional({ format: 'uuid' })
  @IsOptional()
  @IsUUID()
  dojoId?: string;
}
