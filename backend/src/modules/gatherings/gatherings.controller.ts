import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Patch,
  Post,
  Put,
  Query,
  UploadedFile,
  UseFilters,
  UseGuards,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import {
  ApiBody,
  ApiConsumes,
  ApiCookieAuth,
  ApiOperation,
  ApiTags,
} from '@nestjs/swagger';
import { memoryStorage } from 'multer';
import { PhotoUploadFilter } from '../announcement/photo-upload.filter';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import {
  OptionalSessionGuard,
  SessionAuthGuard,
} from '../auth/guards/session-auth.guard';
import { MAX_PHOTO_BYTES } from '../storage/image-sanitizer.service';
import { CreateGatheringRequestDto } from './dto/create-gathering.request.dto';
import { ExtendGatheringRequestDto } from './dto/extend-gathering.request.dto';
import { GatheringReportRequestDto } from './dto/gathering-report.request.dto';
import {
  GatheringActionResponseDto,
  GatheringPageResponseDto,
  GatheringPhotoResponseDto,
  GatheringResponseDto,
  OwnGatheringsResponseDto,
} from './dto/gathering.response.dto';
import {
  ListGatheringsRequestDto,
  OwnGatheringsQueryDto,
} from './dto/list-gatherings.request.dto';
import { UpdateGatheringRequestDto } from './dto/update-gathering.request.dto';
import { GatheringsService } from './gatherings.service';
import { ParseGatheringIdPipe } from './parse-gathering-id.pipe';

const photoInterceptor = () =>
  FileInterceptor('photo', {
    storage: memoryStorage(),
    limits: { fileSize: MAX_PHOTO_BYTES, files: 1, fields: 0 },
  });
const PHOTO_BODY = {
  schema: {
    type: 'object',
    properties: { photo: { type: 'string', format: 'binary' } },
  },
};

@ApiTags('Gatherings')
@Controller('gatherings')
export class GatheringsController {
  constructor(private readonly gatherings: GatheringsService) {}

  @Get()
  @UseGuards(OptionalSessionGuard)
  @ApiOperation({ summary: 'Active and closed gatherings, 20 per page' })
  findAll(
    @Query() query: ListGatheringsRequestDto,
    @CurrentUser() user?: AuthUser,
  ): Promise<GatheringPageResponseDto> {
    return this.gatherings.findAll(query, user);
  }

  // declared before ":id" so that it is not treated as an id
  @Get('mine')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'My gatherings' })
  async findMine(
    @CurrentUser() user: AuthUser,
    @Query() query: OwnGatheringsQueryDto,
  ): Promise<OwnGatheringsResponseDto> {
    return { items: await this.gatherings.findMine(user, query) };
  }

  @Get(':id')
  @UseGuards(OptionalSessionGuard)
  @ApiOperation({ summary: 'Gathering details' })
  async findOne(
    @Param('id', ParseGatheringIdPipe) id: number,
    @CurrentUser() user?: AuthUser,
  ): Promise<{ gathering: GatheringResponseDto }> {
    return { gathering: await this.gatherings.getOne(id, user) };
  }

  @Post()
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Create a gathering (SRS 3.2.25)' })
  async create(
    @CurrentUser() user: AuthUser,
    @Body() dto: CreateGatheringRequestDto,
  ): Promise<GatheringActionResponseDto> {
    return {
      code: 'GATHERING_PUBLISHED',
      gathering: await this.gatherings.create(user, dto),
    };
  }

  @Patch(':id')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Edit an active gathering (SRS 3.2.26)' })
  async update(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
    @Body() dto: UpdateGatheringRequestDto,
  ): Promise<GatheringActionResponseDto> {
    return {
      code: 'CHANGES_SAVED',
      gathering: await this.gatherings.update(user, id, dto),
    };
  }

  @Post(':id/close')
  @HttpCode(200)
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Close a gathering' })
  async close(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
  ): Promise<GatheringActionResponseDto> {
    return {
      code: 'GATHERING_CLOSED',
      gathering: await this.gatherings.close(user, id),
    };
  }

  @Post(':id/extend')
  @HttpCode(200)
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Extend an active gathering by 1 to 14 days' })
  async extend(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
    @Body() dto: ExtendGatheringRequestDto,
  ): Promise<GatheringActionResponseDto> {
    return {
      code: 'GATHERING_EXTENDED',
      gathering: await this.gatherings.extend(user, id, dto.days),
    };
  }

  @Put(':id/report')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Publish the report of a closed gathering' })
  async report(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
    @Body() dto: GatheringReportRequestDto,
  ): Promise<GatheringActionResponseDto> {
    return {
      code: 'REPORT_SAVED',
      gathering: await this.gatherings.saveReport(user, id, dto.text),
    };
  }

  @Delete(':id')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Delete a gathering (status Deleted)' })
  async remove(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
  ): Promise<{ code: string }> {
    await this.gatherings.remove(user, id);
    return { code: 'GATHERING_DELETED' };
  }

  @Post(':id/photos')
  @UseGuards(SessionAuthGuard)
  @UseFilters(PhotoUploadFilter)
  @UseInterceptors(photoInterceptor())
  @ApiCookieAuth()
  @ApiConsumes('multipart/form-data')
  @ApiBody(PHOTO_BODY)
  @ApiOperation({ summary: 'Attach a photo (max. 5)' })
  async addPhoto(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
    @UploadedFile() file?: Express.Multer.File,
  ): Promise<{ photo: GatheringPhotoResponseDto }> {
    return { photo: await this.gatherings.addPhoto(user, id, 'photo', file) };
  }

  @Post(':id/report/photos')
  @UseGuards(SessionAuthGuard)
  @UseFilters(PhotoUploadFilter)
  @UseInterceptors(photoInterceptor())
  @ApiCookieAuth()
  @ApiConsumes('multipart/form-data')
  @ApiBody(PHOTO_BODY)
  @ApiOperation({ summary: 'Attach a photo to the report (max. 5)' })
  async addReportPhoto(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
    @UploadedFile() file?: Express.Multer.File,
  ): Promise<{ photo: GatheringPhotoResponseDto }> {
    return { photo: await this.gatherings.addPhoto(user, id, 'report', file) };
  }

  @Delete(':id/photos/:photoId')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'Remove a photo' })
  async removePhoto(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseGatheringIdPipe) id: number,
    @Param('photoId', ParseGatheringIdPipe) photoId: number,
  ): Promise<{ code: string }> {
    await this.gatherings.removePhoto(user, id, photoId);
    return { code: 'PHOTO_REMOVED' };
  }
}
