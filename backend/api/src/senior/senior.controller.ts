import {
  Body,
  Controller,
  Get,
  HttpCode,
  HttpStatus,
  Param,
  ParseUUIDPipe,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { CurrentUser, Portals } from '../auth/auth.decorators';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import {
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  MasterApplicationQueryDto,
  MasterPaginationQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RejectApplicationDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SeniorDojoScopeQueryDto,
  SubmitJudgeScoreDto,
  UpdateMasterEventDto,
} from './senior.dto';
import { SeniorService } from './senior.service';

@ApiTags('Senior Instructor Portal')
@ApiBearerAuth()
@Portals(PortalRole.SENIOR)
@Controller({ path: 'senior', version: '1' })
export class SeniorController {
  constructor(private readonly seniorService: SeniorService) {}

  @Get('dashboard')
  @ApiOperation({ summary: 'Senior Instructor dashboard with verified active granted permissions' })
  getDashboard(
    @CurrentUser() user: AuthUserSession,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.getDashboard(user, scope.dojoId);
  }

  @Get('applications')
  listApplications(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterApplicationQueryDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listApplications(user, query, scope.dojoId);
  }

  @Post('applications/:applicationId/approve')
  @HttpCode(HttpStatus.OK)
  approveApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: ReviewApplicationDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.approveApplication(user, applicationId, dto, scope.dojoId);
  }

  @Post('applications/:applicationId/request-correction')
  @HttpCode(HttpStatus.OK)
  requestCorrection(
    @CurrentUser() user: AuthUserSession,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: RequestCorrectionDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.requestCorrection(user, applicationId, dto, scope.dojoId);
  }

  @Post('applications/:applicationId/reject')
  @HttpCode(HttpStatus.OK)
  rejectApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: RejectApplicationDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.rejectApplication(user, applicationId, dto, scope.dojoId);
  }

  @Get('students')
  listStudents(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterStudentQueryDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listStudents(user, query, scope.dojoId);
  }

  @Get('students/:membershipId')
  getStudentDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('membershipId', ParseUUIDPipe) membershipId: string,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.getStudentDetail(user, membershipId, scope.dojoId);
  }

  @Get('attendance/sessions')
  listAttendanceSessions(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterPaginationQueryDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listAttendanceSessions(user, query, scope.dojoId);
  }

  @Post('attendance/sessions')
  createAttendanceSession(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateAttendanceSessionDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.createAttendanceSession(user, dto, scope.dojoId);
  }

  @Get('attendance/sessions/:sessionId')
  getAttendanceSessionDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('sessionId', ParseUUIDPipe) sessionId: string,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.getAttendanceSessionDetail(user, sessionId, scope.dojoId);
  }

  @Post('attendance/sessions/:sessionId/mark')
  @HttpCode(HttpStatus.OK)
  markAttendance(
    @CurrentUser() user: AuthUserSession,
    @Param('sessionId', ParseUUIDPipe) sessionId: string,
    @Body() dto: BulkMarkAttendanceDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.markAttendance(user, sessionId, dto, scope.dojoId);
  }

  @Post('attendance/sessions/:sessionId/qr-checkin')
  @HttpCode(HttpStatus.OK)
  qrCheckIn(
    @CurrentUser() user: AuthUserSession,
    @Param('sessionId', ParseUUIDPipe) sessionId: string,
    @Body() dto: QrCheckInDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.qrCheckIn(user, sessionId, dto, scope.dojoId);
  }

  @Get('fees/assessments')
  listFeeAssessments(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterPaginationQueryDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listFeeAssessments(user, query, scope.dojoId);
  }

  @Post('fees/assessments')
  createFeeAssessment(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateFeeAssessmentDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.createFeeAssessment(user, dto, scope.dojoId);
  }

  @Post('fees/assessments/:assessmentId/payments')
  @HttpCode(HttpStatus.OK)
  recordManualFeePayment(
    @CurrentUser() user: AuthUserSession,
    @Param('assessmentId', ParseUUIDPipe) assessmentId: string,
    @Body() dto: RecordManualFeePaymentDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.recordManualFeePayment(user, assessmentId, dto, scope.dojoId);
  }

  @Get('gradings')
  listGradings(
    @CurrentUser() user: AuthUserSession,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listGradings(user, scope.dojoId);
  }

  @Post('gradings')
  recordGrading(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: RecordGradingDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.recordGrading(user, dto, scope.dojoId);
  }

  @Get('events')
  listEvents(
    @CurrentUser() user: AuthUserSession,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listEvents(user, scope.dojoId);
  }

  @Post('events')
  createEvent(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateMasterEventDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.createEvent(user, dto, scope.dojoId);
  }

  @Patch('events/:eventId')
  updateEvent(
    @CurrentUser() user: AuthUserSession,
    @Param('eventId', ParseUUIDPipe) eventId: string,
    @Body() dto: UpdateMasterEventDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.updateEvent(user, eventId, dto, scope.dojoId);
  }

  @Get('events/:eventId/registrations')
  listEventRegistrations(
    @CurrentUser() user: AuthUserSession,
    @Param('eventId', ParseUUIDPipe) eventId: string,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listEventRegistrations(user, eventId, scope.dojoId);
  }

  @Get('tournaments')
  listTournaments(
    @CurrentUser() user: AuthUserSession,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listTournaments(user, scope.dojoId);
  }

  @Get('tournaments/:tournamentId')
  getTournamentDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.getTournamentDetail(user, tournamentId, scope.dojoId);
  }

  @Post('tournaments/:tournamentId/scores')
  @HttpCode(HttpStatus.OK)
  submitJudgeScore(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: SubmitJudgeScoreDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.submitJudgeScore(user, tournamentId, dto, scope.dojoId);
  }

  @Get('announcements')
  listAnnouncements(
    @CurrentUser() user: AuthUserSession,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.listAnnouncements(user, scope.dojoId);
  }

  @Post('announcements')
  createAnnouncement(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateMasterAnnouncementDto,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.createAnnouncement(user, dto, scope.dojoId);
  }

  @Get('settings')
  getDojoSettings(
    @CurrentUser() user: AuthUserSession,
    @Query() scope: SeniorDojoScopeQueryDto,
  ) {
    return this.seniorService.getDojoSettings(user, scope.dojoId);
  }
}
