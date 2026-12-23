import {
  Body,
  Controller,
  Delete,
  Get,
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
  AddGmTournamentCategoryDto,
  ApproveGradingProgressionDto,
  AssignGmJudgeDto,
  CreateGmEventDto,
  CreateGmGradingEventDto,
  CreateGmTournamentDto,
  CreatePublicCategoryDto,
  CreatePublicStyleDto,
  PublishCmsPageDto,
  RegisterMediaAssetDto,
  ReplaceMediaAssetDto,
  SaveCmsDraftDto,
  SendGmNotificationDto,
  TournamentCandidateDecisionDto,
  UpdateGmEventDto,
  UpdateGmTournamentDto,
  UpdatePublicCategoryDto,
  UpdatePublicDojoInfoDto,
  UpdatePublicStyleDto,
  UpdatePublishStatusDto,
} from './grand-master-cms.dto';
import { GrandMasterCmsService } from './grand-master-cms.service';

@ApiTags('Grand Master CMS, Events, Tournaments & Notifications')
@ApiBearerAuth()
@Portals(PortalRole.GRAND_MASTER)
@Controller({ path: 'grand-master', version: '1' })
export class GrandMasterCmsController {
  constructor(private readonly cmsService: GrandMasterCmsService) {}

  // --- Native Public Portal CMS ---

  @Get('cms/summary')
  @ApiOperation({ summary: 'Summary metrics for Public UI Management card on Grand Master dashboard' })
  getCmsSummary(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.getCmsSummary(user);
  }

  @Get('cms/pages')
  @ApiOperation({ summary: 'List all structured Public Portal CMS pages' })
  listCmsPages(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listCmsPages(user);
  }

  @Get('cms/pages/:pageKey')
  getCmsPage(@CurrentUser() user: AuthUserSession, @Param('pageKey') pageKey: string) {
    return this.cmsService.getCmsPage(user, pageKey);
  }

  @Put('cms/pages/:pageKey/draft')
  saveCmsDraft(
    @CurrentUser() user: AuthUserSession,
    @Param('pageKey') pageKey: string,
    @Body() dto: SaveCmsDraftDto,
  ) {
    return this.cmsService.saveCmsDraft(user, pageKey, dto);
  }

  @Post('cms/pages/:pageKey/publish')
  publishCmsPage(
    @CurrentUser() user: AuthUserSession,
    @Param('pageKey') pageKey: string,
    @Body() dto: PublishCmsPageDto,
  ) {
    return this.cmsService.publishCmsPage(user, pageKey, dto);
  }

  @Post('cms/pages/:pageKey/unpublish')
  unpublishCmsPage(@CurrentUser() user: AuthUserSession, @Param('pageKey') pageKey: string) {
    return this.cmsService.unpublishCmsPage(user, pageKey);
  }

  @Post('cms/pages/:pageKey/archive')
  archiveCmsPage(@CurrentUser() user: AuthUserSession, @Param('pageKey') pageKey: string) {
    return this.cmsService.archiveCmsPage(user, pageKey);
  }

  @Get('cms/pages/:pageKey/revisions')
  listRevisions(@CurrentUser() user: AuthUserSession, @Param('pageKey') pageKey: string) {
    return this.cmsService.listRevisions(user, pageKey);
  }

  @Post('cms/pages/:pageKey/revisions/:revisionId/restore')
  restoreRevision(
    @CurrentUser() user: AuthUserSession,
    @Param('pageKey') pageKey: string,
    @Param('revisionId', ParseUUIDPipe) revisionId: string,
  ) {
    return this.cmsService.restoreRevision(user, pageKey, revisionId);
  }

  // --- Media Library ---

  @Get('media')
  listMedia(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listMedia(user);
  }

  @Post('media')
  registerMedia(@CurrentUser() user: AuthUserSession, @Body() dto: RegisterMediaAssetDto) {
    return this.cmsService.registerMedia(user, dto);
  }

  @Get('media/:mediaId/preview-url')
  getMediaPreviewUrl(
    @CurrentUser() user: AuthUserSession,
    @Param('mediaId', ParseUUIDPipe) mediaId: string,
  ) {
    return this.cmsService.getMediaPreviewUrl(user, mediaId);
  }

  @Put('media/:mediaId/replace')
  replaceMedia(
    @CurrentUser() user: AuthUserSession,
    @Param('mediaId', ParseUUIDPipe) mediaId: string,
    @Body() dto: ReplaceMediaAssetDto,
  ) {
    return this.cmsService.replaceMedia(user, mediaId, dto);
  }

  @Delete('media/:mediaId')
  deleteMedia(
    @CurrentUser() user: AuthUserSession,
    @Param('mediaId', ParseUUIDPipe) mediaId: string,
  ) {
    return this.cmsService.deleteMedia(user, mediaId);
  }

  // --- Martial Arts Categories & Styles ---

  @Get('categories')
  listCategories(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listCategories(user);
  }

  @Post('categories')
  createCategory(@CurrentUser() user: AuthUserSession, @Body() dto: CreatePublicCategoryDto) {
    return this.cmsService.createCategory(user, dto);
  }

  @Patch('categories/:categoryId')
  updateCategory(
    @CurrentUser() user: AuthUserSession,
    @Param('categoryId', ParseUUIDPipe) categoryId: string,
    @Body() dto: UpdatePublicCategoryDto,
  ) {
    return this.cmsService.updateCategory(user, categoryId, dto);
  }

  @Patch('categories/:categoryId/status')
  updateCategoryStatus(
    @CurrentUser() user: AuthUserSession,
    @Param('categoryId', ParseUUIDPipe) categoryId: string,
    @Body() dto: UpdatePublishStatusDto,
  ) {
    return this.cmsService.updateCategory(user, categoryId, { status: dto.status });
  }

  @Delete('categories/:categoryId')
  deleteCategory(
    @CurrentUser() user: AuthUserSession,
    @Param('categoryId', ParseUUIDPipe) categoryId: string,
    @Query('force') force?: string,
  ) {
    return this.cmsService.deleteCategory(user, categoryId, force === 'true');
  }

  @Get('styles')
  listStyles(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listStyles(user);
  }

  @Post('styles')
  createStyle(@CurrentUser() user: AuthUserSession, @Body() dto: CreatePublicStyleDto) {
    return this.cmsService.createStyle(user, dto);
  }

  @Patch('styles/:styleId')
  updateStyle(
    @CurrentUser() user: AuthUserSession,
    @Param('styleId', ParseUUIDPipe) styleId: string,
    @Body() dto: UpdatePublicStyleDto,
  ) {
    return this.cmsService.updateStyle(user, styleId, dto);
  }

  @Patch('styles/:styleId/status')
  updateStyleStatus(
    @CurrentUser() user: AuthUserSession,
    @Param('styleId', ParseUUIDPipe) styleId: string,
    @Body() dto: UpdatePublishStatusDto,
  ) {
    return this.cmsService.updateStyle(user, styleId, { status: dto.status });
  }

  @Delete('styles/:styleId')
  deleteStyle(
    @CurrentUser() user: AuthUserSession,
    @Param('styleId', ParseUUIDPipe) styleId: string,
    @Query('force') force?: string,
  ) {
    return this.cmsService.deleteStyle(user, styleId, force === 'true');
  }

  // --- Public Dojo Information Management (Approved Dojos only, no student/fee PII) ---

  @Get('public-dojos')
  listPublicDojos(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listPublicDojoInfos(user);
  }

  @Patch('public-dojos/:dojoId')
  updatePublicDojo(
    @CurrentUser() user: AuthUserSession,
    @Param('dojoId', ParseUUIDPipe) dojoId: string,
    @Body() dto: UpdatePublicDojoInfoDto,
  ) {
    return this.cmsService.updatePublicDojoInfo(user, dojoId, dto);
  }

  // --- Explicit Push Notifications ---

  @Post('notifications/send')
  sendNotification(@CurrentUser() user: AuthUserSession, @Body() dto: SendGmNotificationDto) {
    return this.cmsService.sendNotification(user, dto);
  }

  // --- Organisation Events ---

  @Get('events')
  listEvents(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listEvents(user);
  }

  @Post('events')
  createEvent(@CurrentUser() user: AuthUserSession, @Body() dto: CreateGmEventDto) {
    return this.cmsService.createEvent(user, dto);
  }

  @Patch('events/:eventId')
  updateEvent(
    @CurrentUser() user: AuthUserSession,
    @Param('eventId', ParseUUIDPipe) eventId: string,
    @Body() dto: UpdateGmEventDto,
  ) {
    return this.cmsService.updateEvent(user, eventId, dto);
  }

  @Delete('events/:eventId')
  deleteEvent(
    @CurrentUser() user: AuthUserSession,
    @Param('eventId', ParseUUIDPipe) eventId: string,
  ) {
    return this.cmsService.deleteEvent(user, eventId);
  }

  // --- Organisation Tournaments (Preserves 5-judge scoring rules) ---

  @Get('tournaments')
  listTournaments(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listTournaments(user);
  }

  @Post('tournaments')
  createTournament(@CurrentUser() user: AuthUserSession, @Body() dto: CreateGmTournamentDto) {
    return this.cmsService.createTournament(user, dto);
  }

  @Patch('tournaments/:tournamentId')
  updateTournament(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: UpdateGmTournamentDto,
  ) {
    return this.cmsService.updateTournament(user, tournamentId, dto);
  }

  @Post('tournaments/:tournamentId/categories')
  addCategory(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: AddGmTournamentCategoryDto,
  ) {
    return this.cmsService.addTournamentCategory(user, tournamentId, dto);
  }

  @Post('tournaments/:tournamentId/judges')
  assignJudge(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Body() dto: AssignGmJudgeDto,
  ) {
    return this.cmsService.assignJudge(user, tournamentId, dto);
  }

  @Get('tournaments/:tournamentId/candidates')
  @ApiOperation({ summary: 'List tournament candidates submitted across dojos' })
  listTournamentCandidates(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
  ) {
    return this.cmsService.listTournamentCandidates(user, tournamentId);
  }

  @Post('tournaments/:tournamentId/candidates/:participantId/decision')
  @ApiOperation({ summary: 'Approve, reject, or request changes for a tournament candidate' })
  decideTournamentCandidate(
    @CurrentUser() user: AuthUserSession,
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
    @Param('participantId', ParseUUIDPipe) participantId: string,
    @Body() dto: TournamentCandidateDecisionDto,
  ) {
    return this.cmsService.decideTournamentCandidate(user, tournamentId, participantId, dto);
  }

  @Get('gradings')
  @ApiOperation({ summary: 'List organisation grading events and student grading records' })
  listGradingsOverview(@CurrentUser() user: AuthUserSession) {
    return this.cmsService.listGradingsOverview(user);
  }

  @Post('gradings')
  @ApiOperation({ summary: 'Create an organisation grading event and publish notices' })
  createGradingEvent(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateGmGradingEventDto,
  ) {
    return this.cmsService.createGradingEvent(user, dto);
  }

  @Post('gradings/:gradingRecordId/approve')
  @ApiOperation({ summary: 'Approve or reject belt progression for a grading record' })
  approveGradingProgression(
    @CurrentUser() user: AuthUserSession,
    @Param('gradingRecordId', ParseUUIDPipe) gradingRecordId: string,
    @Body() dto: ApproveGradingProgressionDto,
  ) {
    return this.cmsService.approveGradingProgression(user, gradingRecordId, dto);
  }
}
