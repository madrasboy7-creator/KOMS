import { Body, Controller, Get, Param, ParseUUIDPipe, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { CurrentUser } from '../auth/auth.decorators';
import { AuthUserSession } from '../auth/auth.dto';
import { CreateSignedUploadDto } from './media.dto';
import { MediaService } from './media.service';

@ApiTags('Media Storage')
@ApiBearerAuth()
@Controller({ path: 'media', version: '1' })
export class MediaController {
  constructor(private readonly mediaService: MediaService) {}

  @Post('signed-upload')
  @ApiOperation({ summary: 'Create MediaObject record and issue Supabase Storage signed upload URL' })
  createSignedUpload(
    @CurrentUser() user: AuthUserSession,
    @Body() dto: CreateSignedUploadDto,
  ) {
    return this.mediaService.createSignedUpload(user, dto);
  }

  @Get(':mediaId/signed-url')
  @ApiOperation({ summary: 'Issue short-lived signed download URL with dojo/ownership isolation' })
  getSignedDownloadUrl(
    @CurrentUser() user: AuthUserSession,
    @Param('mediaId', ParseUUIDPipe) mediaId: string,
  ) {
    return this.mediaService.getSignedDownloadUrl(user, mediaId);
  }
}
