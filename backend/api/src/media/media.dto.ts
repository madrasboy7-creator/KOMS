import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import { IsIn, IsInt, IsNotEmpty, IsOptional, IsString, IsUUID, MaxLength, Min } from 'class-validator';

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

  @ApiProperty({ example: 'image/jpeg' })
  @IsString()
  @IsNotEmpty()
  @MaxLength(120)
  mimeType!: string;

  @ApiProperty({ example: 102400 })
  @Type(() => Number)
  @IsInt()
  @Min(1)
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
