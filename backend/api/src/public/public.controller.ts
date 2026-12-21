import {
  Body,
  Controller,
  Get,
  HttpCode,
  HttpStatus,
  Param,
  ParseUUIDPipe,
  Post,
  Query,
} from '@nestjs/common';
import { ApiOperation, ApiResponse, ApiTags } from '@nestjs/swagger';
import { Public } from '../auth/auth.decorators';
import {
  CreatePublicStudentApplicationDto,
  DojoQueryDto,
  PaginatedResponse,
  PublicDojoDetail,
  PublicDojoSummary,
  PublicEventItem,
  PublicEventQueryDto,
  PublicGalleryItem,
  PublicHomeResponse,
  PublicPaginationQueryDto,
  PublicTournamentItem,
  PublicTournamentQueryDto,
  StudentApplicationAcknowledgement,
} from './public.dto';
import { PublicService } from './public.service';

@ApiTags('Public Portal')
@Public()
@Controller({ path: 'public', version: '1' })
export class PublicController {
  constructor(private readonly publicService: PublicService) {}

  @Get('home')
  @ApiOperation({ summary: 'Public landing data: active organisation, featured dojos, upcoming events/tournaments, announcements' })
  @ApiResponse({ status: 200, description: 'Public home summary returned' })
  getHome(): Promise<PublicHomeResponse> {
    return this.publicService.getHome();
  }

  @Get('cms')
  @ApiOperation({ summary: 'Published structured Public Portal CMS pages and sections (never returns drafts)' })
  @ApiResponse({ status: 200, description: 'Published CMS configuration returned' })
  getPublishedCms() {
    return this.publicService.getPublishedCms();
  }

  @Get('dojos')
  @ApiOperation({ summary: 'List publicly active dojos with search, filters, and pagination' })
  @ApiResponse({ status: 200, description: 'Paginated list of active dojos' })
  listDojos(@Query() query: DojoQueryDto): Promise<PaginatedResponse<PublicDojoSummary>> {
    return this.publicService.listDojos(query);
  }

  @Get('dojos/:dojoId')
  @ApiOperation({ summary: 'Get public details for a specific active dojo' })
  @ApiResponse({ status: 200, description: 'Public dojo details returned' })
  @ApiResponse({ status: 404, description: 'Dojo not found or inactive' })
  getDojoDetail(@Param('dojoId', ParseUUIDPipe) dojoId: string): Promise<PublicDojoDetail> {
    return this.publicService.getDojoDetail(dojoId);
  }

  @Get('events')
  @ApiOperation({ summary: 'List publicly visible events with upcoming/past filter and pagination' })
  @ApiResponse({ status: 200, description: 'Paginated list of public events' })
  listEvents(@Query() query: PublicEventQueryDto): Promise<PaginatedResponse<PublicEventItem>> {
    return this.publicService.listEvents(query);
  }

  @Get('events/:eventId')
  @ApiOperation({ summary: 'Get details for a publicly visible event' })
  @ApiResponse({ status: 200, description: 'Public event details returned' })
  @ApiResponse({ status: 404, description: 'Public event not found' })
  getEventDetail(@Param('eventId', ParseUUIDPipe) eventId: string): Promise<PublicEventItem> {
    return this.publicService.getEventDetail(eventId);
  }

  @Get('tournaments')
  @ApiOperation({ summary: 'List publicly visible tournaments with upcoming/past filter and pagination' })
  @ApiResponse({ status: 200, description: 'Paginated list of public tournaments' })
  listTournaments(
    @Query() query: PublicTournamentQueryDto,
  ): Promise<PaginatedResponse<PublicTournamentItem>> {
    return this.publicService.listTournaments(query);
  }

  @Get('tournaments/:tournamentId')
  @ApiOperation({ summary: 'Get public details and categories for a publicly visible tournament' })
  @ApiResponse({ status: 200, description: 'Public tournament details returned' })
  @ApiResponse({ status: 404, description: 'Public tournament not found' })
  getTournamentDetail(
    @Param('tournamentId', ParseUUIDPipe) tournamentId: string,
  ): Promise<PublicTournamentItem> {
    return this.publicService.getTournamentDetail(tournamentId);
  }

  @Get('gallery')
  @ApiOperation({ summary: 'List public gallery media assets' })
  @ApiResponse({ status: 200, description: 'Paginated list of public gallery items' })
  listGallery(
    @Query() query: PublicPaginationQueryDto,
  ): Promise<PaginatedResponse<PublicGalleryItem>> {
    return this.publicService.listGallery(query);
  }

  @Post('applications')
  @HttpCode(HttpStatus.CREATED)
  @ApiOperation({ summary: 'Submit a new student registration application (remains PENDING until Dojo Master approval)' })
  @ApiResponse({ status: 201, description: 'Application submitted with PENDING status' })
  @ApiResponse({ status: 409, description: 'Active pending application already exists for this dojo and email' })
  submitApplication(
    @Body() dto: CreatePublicStudentApplicationDto,
  ): Promise<StudentApplicationAcknowledgement> {
    return this.publicService.submitStudentApplication(dto);
  }
}
