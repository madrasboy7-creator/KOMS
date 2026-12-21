import { Body, Controller, Get, HttpCode, HttpStatus, Post, Req, UseGuards } from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiResponse, ApiTags } from '@nestjs/swagger';
import { RateLimitGuard } from '../common/guards/rate-limit.guard';
import { AuthenticatedRequest, CurrentUser, Public } from './auth.decorators';
import {
  AuthTokensResponse,
  AuthUserSession,
  ChangePasswordRequestDto,
  ChangePasswordResponse,
  ForgotPasswordRequestDto,
  ForgotPasswordResponse,
  LoginRequestDto,
  LogoutResponse,
  RefreshTokenRequestDto,
  RegisterDeviceTokenDto,
} from './auth.dto';
import { AuthService } from './auth.service';

@ApiTags('Auth')
@Controller({ path: 'auth', version: '1' })
export class AuthController {
  constructor(private readonly authService: AuthService) {}

  @Public()
  @UseGuards(RateLimitGuard)
  @Post('login')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Authenticate member credentials and resolve authoritative portal session' })
  @ApiResponse({ status: 200, description: 'Authenticated session returned' })
  @ApiResponse({ status: 401, description: 'Invalid credentials' })
  @ApiResponse({ status: 403, description: 'No active portal assignment or pending approval' })
  login(@Body() dto: LoginRequestDto): Promise<AuthTokensResponse> {
    return this.authService.loginWithPassword(dto);
  }

  @Public()
  @Post('refresh')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Refresh access token and re-resolve authoritative portal session' })
  @ApiResponse({ status: 200, description: 'Refreshed tokens and session returned' })
  @ApiResponse({ status: 401, description: 'Refresh token invalid or expired' })
  refresh(@Body() dto: RefreshTokenRequestDto): Promise<AuthTokensResponse> {
    return this.authService.refreshSession(dto);
  }

  @Post('logout')
  @HttpCode(HttpStatus.OK)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Invalidate active session on backend auth provider' })
  @ApiResponse({ status: 200, description: 'Session logged out' })
  logout(@Req() request: AuthenticatedRequest): Promise<LogoutResponse> {
    return this.authService.logout(request.accessToken);
  }

  @Get('me')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Return backend-authoritative active profile, role, and permissions' })
  @ApiResponse({ status: 200, description: 'Current authenticated session returned' })
  @ApiResponse({ status: 401, description: 'Missing or expired bearer token' })
  me(@CurrentUser() user: AuthUserSession): AuthUserSession {
    return user;
  }

  @Public()
  @UseGuards(RateLimitGuard)
  @Post('forgot-password')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Request password recovery email via Supabase Auth' })
  @ApiResponse({ status: 200, description: 'Recovery request accepted' })
  forgotPassword(@Body() dto: ForgotPasswordRequestDto): Promise<ForgotPasswordResponse> {
    return this.authService.requestPasswordReset(dto.email);
  }

  @Post('change-password')
  @HttpCode(HttpStatus.OK)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Change authenticated user password and clear mustChangePassword flag' })
  @ApiResponse({ status: 200, description: 'Password updated' })
  changePassword(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: ChangePasswordRequestDto,
  ): Promise<ChangePasswordResponse> {
    return this.authService.changePassword(user, dto);
  }

  @Post('device-tokens')
  @HttpCode(HttpStatus.OK)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Register or refresh the authenticated user FCM device token' })
  registerDeviceToken(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: RegisterDeviceTokenDto,
  ): Promise<{ registered: boolean }> {
    return this.authService.registerDeviceToken(
      user.userId,
      user.portalRole,
      dto.fcmToken,
      dto.platform ?? 'ANDROID',
    );
  }
}
