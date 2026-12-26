import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  HttpStatus,
  Param,
  ParseUUIDPipe,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiResponse, ApiTags } from '@nestjs/swagger';
import { CurrentUser, Portals } from '../auth/auth.decorators';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import { PaginatedResponse } from '../public/public.dto';
import {
  DeactivateDeviceTokenDto,
  RegisterDeviceTokenDto,
  StudentAchievementItemDto,
  StudentAchievementsQueryDto,
  StudentAnnouncementItemDto,
  StudentAttendanceQueryDto,
  StudentAttendanceResponseDto,
  StudentAttendanceSummaryDto,
  StudentCertificateFileDto,
  StudentCertificateItemDto,
  StudentDashboardDto,
  StudentDeviceTokenDto,
  StudentDojoDto,
  StudentEventRegistrationDto,
  StudentFeeHistoryItemDto,
  StudentFeeReceiptDto,
  StudentFeesResponseDto,
  StudentGradingResponseDto,
  StudentNotificationItemDto,
  StudentNotificationsQueryDto,
  StudentNotificationsResponseDto,
  StudentPaginationQueryDto,
  StudentProfileDto,
  StudentQrTokenDto,
  StudentQrVerificationDto,
  StudentTournamentParticipationDto,
  UpdateStudentProfileDto,
  VerifyStudentQrDto,
} from './student.dto';
import { StudentService } from './student.service';

@ApiTags('Student Portal')
@ApiBearerAuth()
@Portals(PortalRole.STUDENT)
@Controller({ path: 'student', version: '1' })
export class StudentController {
  constructor(private readonly studentService: StudentService) {}

  @Get('dashboard')
  @ApiOperation({ summary: 'Retrieve authenticated student dashboard summary and recent activity' })
  getDashboard(@CurrentUser() user: AuthUserSession): Promise<StudentDashboardDto> {
    return this.studentService.getDashboard(user);
  }

  @Get('profile')
  @ApiOperation({ summary: 'Retrieve authenticated student profile and active membership' })
  getProfile(@CurrentUser() user: AuthUserSession): Promise<StudentProfileDto> {
    return this.studentService.getProfile(user);
  }

  @Patch('profile')
  @ApiOperation({ summary: 'Update permitted student contact fields (phone, email)' })
  @ApiResponse({ status: 200, description: 'Updated student profile returned' })
  updateProfile(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: UpdateStudentProfileDto,
  ): Promise<StudentProfileDto> {
    return this.studentService.updateProfile(user, dto);
  }

  @Get('dojo')
  @ApiOperation({ summary: 'Retrieve authenticated student assigned dojo details and operational settings' })
  getDojo(@CurrentUser() user: AuthUserSession): Promise<StudentDojoDto> {
    return this.studentService.getDojo(user);
  }

  @Get('qr-id')
  @ApiOperation({ summary: 'Issue or refresh a short-lived signed Digital Student QR ID token' })
  getQrId(@CurrentUser() user: AuthUserSession): Promise<StudentQrTokenDto> {
    return this.studentService.getQrId(user);
  }

  @Post('qr-id/verify')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Verify a Digital Student QR ID token against live membership status' })
  verifyQrId(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: VerifyStudentQrDto,
  ): Promise<StudentQrVerificationDto> {
    return this.studentService.verifyQrId(user, dto);
  }

  @Get('attendance')
  @ApiOperation({ summary: 'Retrieve student personal attendance summary and filtered history' })
  getAttendance(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentAttendanceQueryDto,
  ): Promise<StudentAttendanceResponseDto> {
    return this.studentService.getAttendance(user, query);
  }

  @Get('attendance/summary')
  @ApiOperation({ summary: 'Retrieve standalone monthly and overall student attendance summary (IST)' })
  getAttendanceSummary(@CurrentUser() user: AuthUserSession): Promise<StudentAttendanceSummaryDto> {
    return this.studentService.getAttendanceSummary(user);
  }

  @Get('gradings')
  @ApiOperation({ summary: 'Retrieve student current belt rank, style catalog, and grading history' })
  getGradings(@CurrentUser() user: AuthUserSession): Promise<StudentGradingResponseDto> {
    return this.studentService.getGradings(user);
  }

  @Get('achievements')
  @ApiOperation({ summary: 'Retrieve achievements awarded to the authenticated student' })
  getAchievements(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentAchievementsQueryDto,
  ): Promise<PaginatedResponse<StudentAchievementItemDto>> {
    return this.studentService.getAchievements(user, query);
  }

  @Get('certificates')
  @ApiOperation({ summary: 'Retrieve certificates issued to the authenticated student' })
  getCertificates(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentCertificateItemDto>> {
    return this.studentService.getCertificates(user, query);
  }

  @Get('certificates/:certificateId')
  @ApiOperation({ summary: 'Retrieve single issued certificate details for the authenticated student' })
  getCertificateDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('certificateId', ParseUUIDPipe) certificateId: string,
  ): Promise<StudentCertificateItemDto> {
    return this.studentService.getCertificateDetail(user, certificateId);
  }

  @Get('certificates/:certificateId/file')
  @ApiOperation({ summary: 'Retrieve authorised certificate download metadata' })
  getCertificateFile(
    @CurrentUser() user: AuthUserSession,
    @Param('certificateId', ParseUUIDPipe) certificateId: string,
  ): Promise<StudentCertificateFileDto> {
    return this.studentService.getCertificateFile(user, certificateId);
  }

  @Get('fees')
  @ApiOperation({ summary: 'Retrieve manual INR fee summary and personal fee assessments' })
  getFees(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentPaginationQueryDto,
  ): Promise<StudentFeesResponseDto> {
    return this.studentService.getFees(user, query);
  }

  @Get('fees/history')
  @ApiOperation({ summary: 'Retrieve student manual INR fee collection and waiver transaction history' })
  getFeeHistory(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentFeeHistoryItemDto>> {
    return this.studentService.getFeeHistory(user, query);
  }

  @Get('fees/receipts')
  @ApiOperation({ summary: 'Retrieve student manual INR collection receipt records (zero payment gateway)' })
  getFeeReceipts(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentFeeReceiptDto>> {
    return this.studentService.getFeeReceipts(user, query);
  }

  @Get('fees/receipts/:receiptId')
  @ApiOperation({ summary: 'Retrieve single permanent fee receipt detail for the authenticated student' })
  getFeeReceiptDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('receiptId', ParseUUIDPipe) receiptId: string,
  ): Promise<StudentFeeReceiptDto> {
    return this.studentService.getFeeReceiptDetail(user, receiptId);
  }

  @Get('tournaments')
  @ApiOperation({ summary: 'Retrieve authenticated student tournament participations (Kata, Kumite, Kobudo) and 5-judge results' })
  getTournaments(@CurrentUser() user: AuthUserSession): Promise<StudentTournamentParticipationDto[]> {
    return this.studentService.getTournaments(user);
  }

  @Get('events')
  @ApiOperation({ summary: 'Retrieve authenticated student dojo and public event registrations' })
  getEvents(@CurrentUser() user: AuthUserSession): Promise<StudentEventRegistrationDto[]> {
    return this.studentService.getEvents(user);
  }

  @Get('announcements')
  @ApiOperation({ summary: 'Retrieve organisation and dojo announcements visible to the student' })
  getAnnouncements(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentPaginationQueryDto,
  ): Promise<PaginatedResponse<StudentAnnouncementItemDto>> {
    return this.studentService.getAnnouncements(user, query);
  }

  @Get('announcements/:announcementId')
  @ApiOperation({ summary: 'Retrieve a single announcement visible to the student' })
  getAnnouncementDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('announcementId', ParseUUIDPipe) announcementId: string,
  ): Promise<StudentAnnouncementItemDto> {
    return this.studentService.getAnnouncementDetail(user, announcementId);
  }

  @Get('notifications')
  @ApiOperation({ summary: 'Retrieve student personal notifications and unread count' })
  getNotifications(
    @CurrentUser() user: AuthUserSession,
    @Query() query: StudentNotificationsQueryDto,
  ): Promise<StudentNotificationsResponseDto> {
    return this.studentService.getNotifications(user, query);
  }

  @Patch('notifications/:notificationId/read')
  @ApiOperation({ summary: 'Mark a personal student notification as read' })
  markNotificationRead(
    @CurrentUser() user: AuthUserSession,
    @Param('notificationId', ParseUUIDPipe) notificationId: string,
  ): Promise<StudentNotificationItemDto> {
    return this.studentService.markNotificationRead(user, notificationId);
  }

  @Post('notifications/read-all')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Mark all unread notifications for the authenticated student as read' })
  markAllNotificationsRead(
    @CurrentUser() user: AuthUserSession,
  ): Promise<{ updatedCount: number }> {
    return this.studentService.markAllNotificationsRead(user);
  }

  @Post('notifications/device-tokens')
  @ApiOperation({ summary: 'Register or refresh an authenticated student FCM device token' })
  registerDeviceToken(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: RegisterDeviceTokenDto,
  ): Promise<StudentDeviceTokenDto> {
    return this.studentService.registerDeviceToken(user, dto);
  }

  @Delete('notifications/device-tokens')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Deactivate an FCM device token owned by the authenticated student' })
  deactivateDeviceToken(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: DeactivateDeviceTokenDto,
  ): Promise<{ deactivatedCount: number }> {
    return this.studentService.deactivateDeviceToken(user, dto);
  }
}
