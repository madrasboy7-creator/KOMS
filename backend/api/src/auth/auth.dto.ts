import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import {
  IsBoolean,
  IsEmail,
  IsNotEmpty,
  IsOptional,
  IsString,
  MaxLength,
  MinLength,
} from 'class-validator';
import { PortalRole } from './portal-role.enum';

export class LoginRequestDto {
  @ApiProperty({ example: 'sensei@koms.example' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @IsNotEmpty({ message: 'Email or identifier is required' })
  @MaxLength(255)
  identifier!: string;

  @ApiProperty({ example: 'StrongPassword123!' })
  @IsString()
  @IsNotEmpty({ message: 'Password is required' })
  @MinLength(6, { message: 'Password must be at least 6 characters' })
  @MaxLength(200)
  password!: string;

  @ApiPropertyOptional({ default: true })
  @IsBoolean()
  @IsOptional()
  rememberMe?: boolean;
}

export class RefreshTokenRequestDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty({ message: 'Refresh token is required' })
  refreshToken!: string;
}

export class ForgotPasswordRequestDto {
  @ApiProperty({ example: 'member@koms.example' })
  @Transform(({ value }) => (typeof value === 'string' ? value.trim().toLowerCase() : value))
  @IsEmail({}, { message: 'Please enter a valid email address' })
  @MaxLength(255)
  email!: string;
}

export class ChangePasswordRequestDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty({ message: 'Current password is required' })
  @MaxLength(200)
  currentPassword!: string;

  @ApiProperty({ minLength: 8 })
  @IsString()
  @IsNotEmpty({ message: 'New password is required' })
  @MinLength(8, { message: 'New password must be at least 8 characters' })
  @MaxLength(200)
  newPassword!: string;
}

export interface ChangePasswordResponse {
  success: boolean;
  message: string;
}

export interface RoleAssignmentSummary {
  assignmentId: string;
  portalRole: PortalRole;
  organisationId: string;
  organisationName: string;
  dojoId: string | null;
  dojoName: string | null;
  hierarchyRank: number;
  /** Per-dojo explicit non-inherited permissions (populated for SENIOR assignments). */
  permissions?: string[];
}

export interface AuthUserSession {
  userId: string;
  fullName: string;
  email: string;
  phone: string | null;
  accountCode?: string | null;
  avatarUrl?: string | null;
  mustChangePassword?: boolean;
  accountStatus?: 'ACTIVE' | 'INACTIVE';
  portalRole: PortalRole;
  organisationId: string;
  organisationName: string;
  dojoId: string | null;
  dojoName: string | null;
  permissions: string[];
  assignments: RoleAssignmentSummary[];
}

export interface AuthTokensResponse {
  accessToken: string;
  refreshToken: string | null;
  tokenType: string;
  expiresInSeconds: number;
  expiresAtEpochMs: number;
  session: AuthUserSession;
}

export interface LogoutResponse {
  success: boolean;
  message: string;
}

export interface ForgotPasswordResponse {
  success: boolean;
  message: string;
}

export class RegisterDeviceTokenDto {
  @ApiProperty()
  @IsString()
  @IsNotEmpty({ message: 'FCM token is required' })
  @MaxLength(4096)
  fcmToken!: string;

  @ApiPropertyOptional({ default: 'ANDROID' })
  @IsString()
  @IsOptional()
  @MaxLength(32)
  platform?: string;
}
