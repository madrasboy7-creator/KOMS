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
  Put,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { CurrentUser, Portals } from '../auth/auth.decorators';
import { AuthUserSession } from '../auth/auth.dto';
import { PortalRole } from '../auth/portal-role.enum';
import {
  AssignJudgeSlotDto,
  AssignSeniorDto,
  AwardAchievementDto,
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateFeeTypeDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  CreateMasterTournamentDto,
  CreateTournamentCategoryDto,
  IssueCertificateDto,
  MasterApplicationQueryDto,
  MasterPaginationQueryDto,
  MasterReportQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RegisterTournamentParticipantDto,
  RejectApplicationDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
  UpdateDojoSettingsDto,
  UpdateMasterEventDto,
  UpdateMasterStudentDto,
  UpdateSeniorPermissionsDto,
} from './master.dto';
import { MasterService } from './master.service';

@ApiTags('Master Portal')
@ApiBearerAuth()
@Portals(PortalRole.MASTER)
@Controller({ path: 'dojo/:dojoId', version: '1' })
export class MasterController {
  constructor(private readonly masterService: MasterService) {}

  @Get('dashboard')
  @ApiOperation({ summary: 'Dojo-scoped Master dashboard statistics and recent activity' })
  getDashboard(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.getDashboard(user, dojoId);
  }

  // --- Applications ---

  @Get('applications')
  listApplications(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Query() query: MasterApplicationQueryDto,
  ) {
    return this.masterService.listApplications(user, dojoId, query);
  }

  @Get('applications/:applicationId')
  getApplicationDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
  ) {
    return this.masterService.getApplicationDetail(user, dojoId, applicationId);
  }

  @Post('applications/:applicationId/approve')
  @HttpCode(HttpStatus.OK)
  approveApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: ReviewApplicationDto,
  ) {
    return this.masterService.approveApplication(user, dojoId, applicationId, dto);
  }

  @Post('applications/:applicationId/reject')
  @HttpCode(HttpStatus.OK)
  rejectApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: RejectApplicationDto,
  ) {
    return this.masterService.rejectApplication(user, dojoId, applicationId, dto);
  }

  @Post('applications/:applicationId/request-correction')
  @HttpCode(HttpStatus.OK)
  requestCorrection(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: RequestCorrectionDto,
  ) {
    return this.masterService.requestCorrection(user, dojoId, applicationId, dto);
  }

  // --- Students ---

  @Get('students')
  listStudents(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Query() query: MasterStudentQueryDto,
  ) {
    return this.masterService.listStudents(user, dojoId, query);
  }

  @Get('students/:membershipId')
  getStudentDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('membershipId', ParseUUIDPipe) membershipId: string,
  ) {
    return this.masterService.getStudentDetail(user, dojoId, membershipId);
  }

  @Patch('students/:membershipId')
  updateStudentMembership(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('membershipId', ParseUUIDPipe) membershipId: string,
    @Body() dto: UpdateMasterStudentDto,
  ) {
    return this.masterService.updateStudentMembership(user, dojoId, membershipId, dto);
  }

  // --- Seniors & Permissions ---

  @Get('seniors')
  listSeniors(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listSeniors(user, dojoId);
  }

  @Post('seniors/assign')
  assignSenior(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: AssignSeniorDto,
  ) {
    return this.masterService.assignSenior(user, dojoId, dto);
  }

  @Post('seniors/:seniorUserId/revoke')
  @HttpCode(HttpStatus.OK)
  revokeSenior(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('seniorUserId', ParseUUIDPipe) seniorUserId: string,
  ) {
    return this.masterService.revokeSenior(user, dojoId, seniorUserId);
  }

  @Get('permissions/catalog')
  getPermissionCatalog(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.getPermissionCatalog(user, dojoId);
  }

  @Put('seniors/:seniorUserId/permissions')
  updateSeniorPermissions(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('seniorUserId', ParseUUIDPipe) seniorUserId: string,
    @Body() dto: UpdateSeniorPermissionsDto,
  ) {
    return this.masterService.updateSeniorPermissions(user, dojoId, seniorUserId, dto);
  }

  // --- Attendance ---

  @Get('attendance/sessions')
  listAttendanceSessions(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Query() query: MasterPaginationQueryDto,
  ) {
    return this.masterService.listAttendanceSessions(user, dojoId, query);
  }

  @Post('attendance/sessions')
  createAttendanceSession(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: CreateAttendanceSessionDto,
  ) {
    return this.masterService.createAttendanceSession(user, dojoId, dto);
  }

  @Get('attendance/sessions/:sessionId')
  getAttendanceSessionDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('sessionId', ParseUUIDPipe) sessionId: string,
  ) {
    return this.masterService.getAttendanceSessionDetail(user, dojoId, sessionId);
  }

  @Post('attendance/sessions/:sessionId/mark')
  @HttpCode(HttpStatus.OK)
  markAttendance(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('sessionId', ParseUUIDPipe) sessionId: string,
    @Body() dto: BulkMarkAttendanceDto,
  ) {
    return this.masterService.markAttendance(user, dojoId, sessionId, dto);
  }

  @Post('attendance/sessions/:sessionId/qr-checkin')
  @HttpCode(HttpStatus.OK)
  qrCheckIn(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('sessionId', ParseUUIDPipe) sessionId: string,
    @Body() dto: QrCheckInDto,
  ) {
    return this.masterService.qrCheckIn(user, dojoId, sessionId, dto);
  }

  // --- Belt & Grading ---

  @Get('gradings')
  getGradingOverview(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.getGradingOverview(user, dojoId);
  }

  @Post('gradings')
  recordGrading(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: RecordGradingDto,
  ) {
    return this.masterService.recordGrading(user, dojoId, dto);
  }

  // --- Achievements & Certificates ---

  @Get('achievements')
  listAchievements(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listAchievements(user, dojoId);
  }

  @Post('achievements')
  awardAchievement(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: AwardAchievementDto,
  ) {
    return this.masterService.awardAchievement(user, dojoId, dto);
  }

  @Get('certificates')
  listCertificates(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listCertificates(user, dojoId);
  }

  @Post('certificates')
  issueCertificate(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: IssueCertificateDto,
  ) {
    return this.masterService.issueCertificate(user, dojoId, dto);
  }

  // --- Manual INR Fees ---

  @Get('fees/types')
  listFeeTypes(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listFeeTypes(user, dojoId);
  }

  @Post('fees/types')
  createFeeType(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: CreateFeeTypeDto,
  ) {
    return this.masterService.createFeeType(user, dojoId, dto);
  }

  @Get('fees/assessments')
  listFeeAssessments(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Query() query: MasterPaginationQueryDto,
  ) {
    return this.masterService.listFeeAssessments(user, dojoId, query);
  }

  @Post('fees/assessments')
  createFeeAssessment(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: CreateFeeAssessmentDto,
  ) {
    return this.masterService.createFeeAssessment(user, dojoId, dto);
  }

  @Post('fees/assessments/:assessmentId/payments')
  @HttpCode(HttpStatus.OK)
  recordManualFeePayment(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('assessmentId', ParseUUIDPipe) assessmentId: string,
    @Body() dto: RecordManualFeePaymentDto,
  ) {
    return this.masterService.recordManualFeePayment(user, dojoId, assessmentId, dto);
  }

  @Get('fees/assessments/:assessmentId/history')
  getFeeHistory(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('assessmentId', ParseUUIDPipe) assessmentId: string,
  ) {
    return this.masterService.getFeeHistory(user, dojoId, assessmentId);
  }

  // --- Events ---

  @Get('events')
  listEvents(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listEvents(user, dojoId);
  }

  @Post('events')
  createEvent(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: CreateMasterEventDto,
  ) {
    return this.masterService.createEvent(user, dojoId, dto);
  }

  @Patch('events/:eventId')
  updateEvent(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('eventId', ParseUUIDPipe) eventId: string,
    @Body() dto: UpdateMasterEventDto,
  ) {
    return this.masterService.updateEvent(user, dojoId, eventId, dto);
  }

  @Get('events/:eventId/registrations')
  listEventRegistrations(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('eventId', ParseUUIDPipe) eventId: string,
  ) {
    return this.masterService.listEventRegistrations(user, dojoId, eventId);
  }

  // --- Tournaments & 5-Judge Scoring ---

  @Get('tournaments')
  listTournaments(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listTournaments(user, dojoId);
  }

  @Post('tournaments')
  createTournament(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: CreateMasterTournamentDto,
  ) {
    return this.masterService.createTournament(user, dojoId, dto);
  }

  @Get('tournaments/:tournamentId')
  getTournamentDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
  ) {
    return this.masterService.getTournamentDetail(user, dojoId, tournamentId);
  }

  @Post('tournaments/:tournamentId/categories')
  addTournamentCategory(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: CreateTournamentCategoryDto,
  ) {
    return this.masterService.addTournamentCategory(user, dojoId, tournamentId, dto);
  }

  @Post('tournaments/:tournamentId/participants')
  registerTournamentParticipant(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: RegisterTournamentParticipantDto,
  ) {
    return this.masterService.registerTournamentParticipant(user, dojoId, tournamentId, dto);
  }

  @Post('tournaments/:tournamentId/judges')
  assignJudgeSlot(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: AssignJudgeSlotDto,
  ) {
    return this.masterService.assignJudgeSlot(user, dojoId, tournamentId, dto);
  }

  @Post('tournaments/:tournamentId/scores')
  @HttpCode(HttpStatus.OK)
  submitJudgeScore(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: SubmitJudgeScoreDto,
  ) {
    return this.masterService.submitJudgeScore(user, dojoId, tournamentId, dto);
  }

  // --- Reports, Announcements, Settings & Audit ---

  @Get('reports')
  getDojoReports(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Query() query: MasterReportQueryDto,
  ) {
    return this.masterService.getDojoReports(user, dojoId, query);
  }

  @Get('announcements')
  listAnnouncements(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.listAnnouncements(user, dojoId);
  }

  @Post('announcements')
  createAnnouncement(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: CreateMasterAnnouncementDto,
  ) {
    return this.masterService.createAnnouncement(user, dojoId, dto);
  }

  @Get('settings')
  getDojoSettings(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.masterService.getDojoSettings(user, dojoId);
  }

  @Patch('settings')
  updateDojoSettings(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: UpdateDojoSettingsDto,
  ) {
    return this.masterService.updateDojoSettings(user, dojoId, dto);
  }

  @Get('audit-logs')
  listAuditLogs(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Query() query: MasterPaginationQueryDto,
  ) {
    return this.masterService.listAuditLogs(user, dojoId, query);
  }
}
