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
import { FcmDispatcherService } from './fcm-dispatcher.service';
import {
  ApproveMasterApplicationDto,
  CreateMasterAuthorisationDto,
  DojoAppQueryDto,
  DojoInstructorInputDto,
  EditApprovedMasterDto,
  MasterApplicationQueryDto,
  MasterAuthQueryDto,
  OnboardingMasterDojoDto,
  RegisterCandidateAccountDto,
  RegisterDojoDto,
  RegisterMasterAccountDto,
  RejectDojoApplicationDto,
  RejectMasterApplicationDto,
  RequestCorrectionMasterApplicationDto,
  ReviewDojoApplicationDto,
  SuspendOrReactivateMasterDto,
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

  @Post('masters/register')
  @ApiOperation({ summary: 'Create a Master account with generated MASTER-KOMS ID and one-time password' })
  registerMasterAccount(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: RegisterMasterAccountDto,
  ) {
    return this.governanceService.registerMasterAccount(user, dto);
  }

  @Post('dojos/register')
  @ApiOperation({ summary: 'Register a dojo with instructors, schedule, fees, and Pending GM approval' })
  registerDojoWithMaster(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: RegisterDojoDto,
  ) {
    return this.governanceService.registerDojoWithMaster(user, dto);
  }

  @Post('dojos/:dojoId/instructors')
  @ApiOperation({ summary: 'Add an additional instructor to a dojo' })
  addDojoInstructor(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: DojoInstructorInputDto,
  ) {
    return this.governanceService.addDojoInstructor(user, dojoId, dto);
  }

  @Delete('dojos/:dojoId/instructors/:instructorId')
  @ApiOperation({ summary: 'Remove an additional instructor from a dojo' })
  removeDojoInstructor(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Param('instructorId', ParseUUIDPipe) instructorId: string,
  ) {
    return this.governanceService.removeDojoInstructor(user, dojoId, instructorId);
  }

  @Post('dojos/:dojoId/candidates')
  @ApiOperation({ summary: 'Generate a unique KOMS-CAND account and one-time password for a student' })
  registerCandidateAccount(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: RegisterCandidateAccountDto,
  ) {
    return this.governanceService.registerCandidateAccount(user, dojoId, dto);
  }

  @Get('onboarding/overview')
  @ApiOperation({ summary: 'Get Master & Dojo Management overview stats, masters, and dojos' })
  getOnboardingOverview(@CurrentUser() user: AuthUserSession) {
    return this.governanceService.getOnboardingOverview(user);
  }

  @Post('onboarding/master-dojo')
  @ApiOperation({ summary: 'Atomically create Master account + Dojo + Instructors + Approval Request' })
  onboardMasterAndDojo(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: OnboardingMasterDojoDto,
  ) {
    return this.governanceService.onboardMasterAndDojo(user, dto);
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

  // --- Dojo Master Approvals & Approved Masters Management ---

  @Get('master-applications')
  @ApiOperation({ summary: 'List Dojo Master applications with stats, status filter, and search' })
  listMasterApplications(
    @CurrentUser() user: AuthUserSession,
    @Query() query: MasterApplicationQueryDto,
  ) {
    return this.governanceService.listMasterApplications(user, query);
  }

  @Get('master-applications/:authId')
  @ApiOperation({ summary: 'Get full Dojo Master application detail and approval history' })
  getMasterApplicationDetail(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
  ) {
    return this.governanceService.getMasterApplicationDetail(user, authId);
  }

  @Post('master-applications/:authId/approve')
  @ApiOperation({ summary: 'Approve Dojo Master application, activate account, assign MASTER role & dojo' })
  async approveMasterApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: ApproveMasterApplicationDto,
  ) {
    const res = await this.governanceService.approveMasterApplication(user, authId, dto);
    const dispatch = await this.fcmDispatcher
      .dispatchPendingOutbox(user.organisationId, user.userId)
      .catch(() => null);
    return { ...res, fcmDispatch: dispatch };
  }

  @Post('master-applications/:authId/reject')
  @ApiOperation({ summary: 'Reject Dojo Master application with required reason' })
  async rejectMasterApplication(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: RejectMasterApplicationDto,
  ) {
    const res = await this.governanceService.rejectMasterApplication(user, authId, dto);
    const dispatch = await this.fcmDispatcher
      .dispatchPendingOutbox(user.organisationId, user.userId)
      .catch(() => null);
    return { ...res, fcmDispatch: dispatch };
  }

  @Post('master-applications/:authId/request-correction')
  @ApiOperation({ summary: 'Request corrections on a Dojo Master application (ACTION_REQUIRED)' })
  async requestMasterApplicationCorrection(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: RequestCorrectionMasterApplicationDto,
  ) {
    const res = await this.governanceService.requestMasterApplicationCorrection(user, authId, dto);
    const dispatch = await this.fcmDispatcher
      .dispatchPendingOutbox(user.organisationId, user.userId)
      .catch(() => null);
    return { ...res, fcmDispatch: dispatch };
  }

  @Post('master-applications/:authId/suspend')
  @ApiOperation({ summary: 'Suspend an approved Master account and revoke active backend access' })
  async suspendApprovedMaster(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: SuspendOrReactivateMasterDto,
  ) {
    const res = await this.governanceService.suspendApprovedMaster(user, authId, dto);
    const dispatch = await this.fcmDispatcher
      .dispatchPendingOutbox(user.organisationId, user.userId)
      .catch(() => null);
    return { ...res, fcmDispatch: dispatch };
  }

  @Post('master-applications/:authId/reactivate')
  @ApiOperation({ summary: 'Reactivate a suspended Master account and restore backend access' })
  async reactivateApprovedMaster(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: SuspendOrReactivateMasterDto,
  ) {
    const res = await this.governanceService.reactivateApprovedMaster(user, authId, dto);
    const dispatch = await this.fcmDispatcher
      .dispatchPendingOutbox(user.organisationId, user.userId)
      .catch(() => null);
    return { ...res, fcmDispatch: dispatch };
  }

  @Patch('master-applications/:authId/edit')
  @ApiOperation({ summary: 'Edit permitted profile details for an Approved Master' })
  editApprovedMaster(
    @CurrentUser() user: AuthUserSession,
    @Param('authId', ParseUUIDPipe) authId: string,
    @Body() dto: EditApprovedMasterDto,
  ) {
    return this.governanceService.editApprovedMaster(user, authId, dto);
  }
}
