import {
  Body,
  Controller,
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
import { FcmDispatcherService } from './fcm-dispatcher.service';
import {
  CreateMasterAuthorisationDto,
  DojoAppQueryDto,
  MasterAuthQueryDto,
  RejectDojoApplicationDto,
  ReviewDojoApplicationDto,
  UpdateMasterAuthStatusDto,
} from './grand-master-governance.dto';
import { GrandMasterGovernanceService } from './grand-master-governance.service';

@ApiTags('Grand Master Authorisations, Dojo Approvals & FCM Outbox')
@ApiBearerAuth()
@Portals(PortalRole.GRAND_MASTER)
@Controller({ path: 'grand-master', version: '1' })
export class GrandMasterGovernanceController {
  constructor(
    private readonly governanceService: GrandMasterGovernanceService,
    private readonly fcmDispatcher: FcmDispatcherService,
  ) {}

  // --- Master Authorisations ---

  @Get('authorisations')
  @ApiOperation({ summary: 'List Master authorisations' })
  listAuthorisations(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterAuthQueryDto,
  ) {
    return this.governanceService.listAuthorisations(user, query);
  }

  @Post('authorisations')
  @ApiOperation({ summary: 'Grant or record Master authorisation for an eligible user' })
  createAuthorisation(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateMasterAuthorisationDto,
  ) {
    return this.governanceService.createOrGrantAuthorisation(user, dto);
  }

  @Patch('authorisations/:authId/status')
  @ApiOperation({ summary: 'Approve, reject, suspend, or revoke a Master authorisation' })
  updateAuthorisationStatus(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: UpdateMasterAuthStatusDto,
  ) {
    return this.governanceService.updateAuthorisationStatus(user, authId, dto);
  }

  // --- Dojo Registration Approvals ---

  @Get('dojo-applications')
  @ApiOperation({ summary: 'List dojo registration applications submitted by authorised Masters' })
  listDojoApplications(
    @CurrentUser() user: AuthUserSession,
    @Query() query: DojoAppQueryDto,
  ) {
    return this.governanceService.listDojoApplications(user, query);
  }

  @Post('dojo-applications/:applicationId/approve')
  approveDojoApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: ReviewDojoApplicationDto,
  ) {
    return this.governanceService.approveDojoApplication(user, applicationId, dto);
  }

  @Post('dojo-applications/:applicationId/reject')
  rejectDojoApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: RejectDojoApplicationDto,
  ) {
    return this.governanceService.rejectDojoApplication(user, applicationId, dto);
  }

  @Post('dojo-applications/:applicationId/request-correction')
  requestCorrectionDojoApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('applicationId', ParseUUIDPipe) applicationId: string,
    @Body() dto: RejectDojoApplicationDto,
  ) {
    return this.governanceService.requestCorrectionDojoApplication(user, applicationId, dto);
  }

  // --- FCM Outbox Dispatcher ---

  @Post('notifications/dispatch')
  @ApiOperation({ summary: 'Dispatch pending notification_outbox jobs via Firebase Cloud Messaging HTTP v1' })
  dispatchOutbox(@CurrentUser() user: AuthUserSession) {
    return this.fcmDispatcher.dispatchPendingOutbox(user.organisationId, user.userId);
  }
}
