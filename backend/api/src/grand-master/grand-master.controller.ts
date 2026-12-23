import {
  Body,
  Controller,
  Delete,
  Get,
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
  AnalyticsFilterQueryDto,
  CreateDojoDto,
  CreateGrandMasterAnnouncementDto,
  CreateMasterAssignmentDto,
  EligibleMastersQueryDto,
  GrandMasterAnnouncementQueryDto,
  GrandMasterAuditQueryDto,
  GrandMasterDojoQueryDto,
  MasterDirectoryQueryDto,
  ReassignMasterDto,
  RevokeMasterAssignmentDto,
  UpdateDojoDto,
  UpdateDojoStatusDto,
  UpdateGrandMasterAnnouncementDto,
  UpdateOrganisationDto,
  UpdateOrganisationSettingsDto,
} from './grand-master.dto';
import { GrandMasterService } from './grand-master.service';

@ApiTags('Grand Master Portal')
@ApiBearerAuth()
@Portals(PortalRole.GRAND_MASTER)
@Controller({ path: 'grand-master', version: '1' })
export class GrandMasterController {
  constructor(private readonly grandMasterService: GrandMasterService) {}

  @Get('dashboard')
  @ApiOperation({ summary: 'Organisation-level Grand Master dashboard and analytics summary' })
  getDashboard(@CurrentUser() user: AuthUserSession) {
    return this.grandMasterService.getDashboard(user);
  }

  // --- Organisation Profile ---

  @Get('organisation')
  getOrganisation(@CurrentUser() user: AuthUserSession) {
    return this.grandMasterService.getOrganisation(user);
  }

  @Patch('organisation')
  updateOrganisation(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: UpdateOrganisationDto,
  ) {
    return this.grandMasterService.updateOrganisation(user, dto);
  }

  // --- Dojo Management ---

  @Get('dojos')
  listDojos(
    @CurrentUser() user: AuthUserSession,
    @Query() query: GrandMasterDojoQueryDto,
  ) {
    return this.grandMasterService.listDojos(user, query);
  }

  @Post('dojos')
  createDojo(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateDojoDto,
  ) {
    return this.grandMasterService.createDojo(user, dto);
  }

  @Get('dojos/:dojoId')
  getDojoDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
  ) {
    return this.grandMasterService.getDojoDetail(user, dojoId);
  }

  @Patch('dojos/:dojoId')
  updateDojo(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: UpdateDojoDto,
  ) {
    return this.grandMasterService.updateDojo(user, dojoId, dto);
  }

  @Patch('dojos/:dojoId/status')
  updateDojoStatus(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: UpdateDojoStatusDto,
  ) {
    return this.grandMasterService.updateDojoStatus(user, dojoId, dto);
  }

  // --- Master Management ---

  @Get('masters')
  listMasters(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterDirectoryQueryDto,
  ) {
    return this.grandMasterService.listMasters(user, query);
  }

  @Get('masters/eligible')
  listEligibleUsers(
    @CurrentUser() user: AuthUserSession,
    @Query() query: EligibleMastersQueryDto,
  ) {
    return this.grandMasterService.listEligibleUsersForMaster(user, query);
  }

  @Get('master-assignments')
  listMasterAssignments(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterDirectoryQueryDto,
  ) {
    return this.grandMasterService.listMasters(user, query);
  }

  @Post('master-assignments')
  createMasterAssignment(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateMasterAssignmentDto,
  ) {
    return this.grandMasterService.createMasterAssignment(user, dto);
  }

  @Patch('master-assignments/:assignmentId')
  reassignMaster(
    @CurrentUser() user: AuthUserSession,
    @Param('assignmentId', ParseUUIDPipe) assignmentId: string,
    @Body() dto: ReassignMasterDto,
  ) {
    return this.grandMasterService.reassignMaster(user, assignmentId, dto);
  }

  @Patch('master-assignments/:assignmentId/revoke')
  revokeMasterAssignment(
    @CurrentUser() user: AuthUserSession,
    @Param('assignmentId', ParseUUIDPipe) assignmentId: string,
    @Body() dto: RevokeMasterAssignmentDto,
  ) {
    return this.grandMasterService.revokeMasterAssignment(user, assignmentId, dto);
  }

  // --- Announcements ---

  @Get('announcements')
  listAnnouncements(
    @CurrentUser() user: AuthUserSession,
    @Query() query: GrandMasterAnnouncementQueryDto,
  ) {
    return this.grandMasterService.listAnnouncements(user, query);
  }

  @Post('announcements')
  createAnnouncement(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateGrandMasterAnnouncementDto,
  ) {
    return this.grandMasterService.createAnnouncement(user, dto);
  }

  @Patch('announcements/:announcementId')
  updateAnnouncement(
    @CurrentUser() user: AuthUserSession,
    @Param('announcementId', ParseUUIDPipe) announcementId: string,
    @Body() dto: UpdateGrandMasterAnnouncementDto,
  ) {
    return this.grandMasterService.updateAnnouncement(user, announcementId, dto);
  }

  @Delete('announcements/:announcementId')
  deleteAnnouncement(
    @CurrentUser() user: AuthUserSession,
    @Param('announcementId', ParseUUIDPipe) announcementId: string,
  ) {
    return this.grandMasterService.deleteAnnouncement(user, announcementId);
  }

  // --- Analytics (Aggregate-only) ---

  @Get('analytics/overview')
  getAnalyticsOverview(
    @CurrentUser() user: AuthUserSession,
    @Query() query: AnalyticsFilterQueryDto,
  ) {
    return this.grandMasterService.getAnalyticsOverview(user, query);
  }

  @Get('analytics/dojos')
  getAnalyticsDojos(@CurrentUser() user: AuthUserSession) {
    return this.grandMasterService.getAnalyticsDojos(user);
  }

  @Get('analytics/attendance')
  getAnalyticsAttendance(
    @CurrentUser() user: AuthUserSession,
    @Query() query: AnalyticsFilterQueryDto,
  ) {
    return this.grandMasterService.getAnalyticsAttendance(user, query);
  }

  @Get('analytics/fees')
  getAnalyticsFees(
    @CurrentUser() user: AuthUserSession,
    @Query() query: AnalyticsFilterQueryDto,
  ) {
    return this.grandMasterService.getAnalyticsFees(user, query);
  }

  // --- Audit Logs ---

  @Get('audit-logs')
  listAuditLogs(
    @CurrentUser() user: AuthUserSession,
    @Query() query: GrandMasterAuditQueryDto,
  ) {
    return this.grandMasterService.listAuditLogs(user, query);
  }

  // --- Organisation Settings ---

  @Get('settings')
  getSettings(@CurrentUser() user: AuthUserSession) {
    return this.grandMasterService.getSettings(user);
  }

  @Patch('settings')
  updateSettings(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: UpdateOrganisationSettingsDto,
  ) {
    return this.grandMasterService.updateSettings(user, dto);
  }
}
