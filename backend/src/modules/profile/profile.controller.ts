import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Inject,
  Patch,
  Post,
  Query,
  Res,
  UploadedFile,
  UseFilters,
  UseGuards,
  UseInterceptors,
} from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { FileInterceptor } from '@nestjs/platform-express';
import {
  ApiBody,
  ApiConsumes,
  ApiCookieAuth,
  ApiOperation,
  ApiTags,
} from '@nestjs/swagger';
import type { Response } from 'express';
import { memoryStorage } from 'multer';
import { MessageResponseDto } from '../../common/dto/message.response.dto';
import appConfig from '../../config/app.config';
import { SESSION_COOKIE } from '../auth/auth.constants';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import { IpRateLimitGuard } from '../auth/guards/ip-rate-limit.guard';
import { SessionAuthGuard } from '../auth/guards/session-auth.guard';
import { MAX_AVATAR_BYTES } from '../storage/image-sanitizer.service';
import { AccountDeletionService } from './account-deletion.service';
import { AvatarUploadFilter } from './avatar-upload.filter';
import {
  AccountDeletionStatusResponseDto,
  DeleteAccountResponseDto,
} from './dto/account-deletion.response.dto';
import { ConfirmEmailChangeRequestDto } from './dto/confirm-email-change.request.dto';
import { DeleteAccountRequestDto } from './dto/delete-account.request.dto';
import { ProfileStatisticsRequestDto } from './dto/profile-statistics.request.dto';
import { ProfileStatisticsResponseDto } from './dto/profile-statistics.response.dto';
import { ProfileUpdatedResponseDto } from './dto/profile-updated.response.dto';
import { ProfileResponseDto } from './dto/profile.response.dto';
import { UpdateProfileRequestDto } from './dto/update-profile.request.dto';
import { UploadAvatarResponseDto } from './dto/upload-avatar.response.dto';
import { ProfileStatisticsService } from './profile-statistics.service';
import { ProfileService } from './profile.service';

@ApiTags('Profile')
@Controller('profile')
export class ProfileController {
  constructor(
    private readonly profile: ProfileService,
    private readonly statistics: ProfileStatisticsService,
    private readonly accountDeletion: AccountDeletionService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  // 3.2.12 Editing the personal profile
  @Get()
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'My profile (SRS 3.2.12)' })
  getOwn(@CurrentUser() user: AuthUser): Promise<ProfileResponseDto> {
    return this.profile.getOwn(user.id);
  }

  // 3.2.13 Viewing personal statistics
  @Get('statistics')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({ summary: 'My personal statistics (SRS 3.2.13)' })
  getStatistics(
    @CurrentUser() user: AuthUser,
    @Query() query: ProfileStatisticsRequestDto,
  ): Promise<ProfileStatisticsResponseDto> {
    return this.statistics.getPersonal(user.id, query.period ?? 'all');
  }

  @Patch()
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({
    summary:
      'Edit my profile; a new e-mail becomes active after confirmation (SRS 3.2.12)',
  })
  update(
    @CurrentUser() user: AuthUser,
    @Body() dto: UpdateProfileRequestDto,
  ): Promise<ProfileUpdatedResponseDto> {
    return this.profile.update(user, dto);
  }

  @Post('avatar')
  @HttpCode(200)
  @UseGuards(SessionAuthGuard)
  @UseFilters(AvatarUploadFilter)
  @UseInterceptors(
    FileInterceptor('avatar', {
      storage: memoryStorage(),
      limits: { fileSize: MAX_AVATAR_BYTES, files: 1, fields: 0 },
    }),
  )
  @ApiCookieAuth()
  @ApiConsumes('multipart/form-data')
  @ApiBody({
    schema: {
      type: 'object',
      properties: { avatar: { type: 'string', format: 'binary' } },
    },
  })
  @ApiOperation({
    summary:
      'Upload an avatar (JPEG, PNG or WebP, up to 5 MB; stored as 256×256)',
  })
  uploadAvatar(
    @CurrentUser() user: AuthUser,
    @UploadedFile() file?: Express.Multer.File,
  ): Promise<UploadAvatarResponseDto> {
    return this.profile.uploadAvatar(user, file);
  }

  @Post('confirm-email')
  @HttpCode(200)
  @UseGuards(IpRateLimitGuard)
  @ApiOperation({
    summary: 'Confirm a new e-mail address with the token from the e-mail',
  })
  confirmEmail(
    @Body() dto: ConfirmEmailChangeRequestDto,
  ): Promise<MessageResponseDto> {
    return this.profile.confirmEmailChange(dto.token);
  }

  // 3.2.22.5 User self-service data deletion & retention holds
  @Get('deletion-status')
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({
    summary:
      'Check pending self-service deletion status and active retention holds (SRS 3.2.22.5)',
  })
  getDeletionStatus(
    @CurrentUser() user: AuthUser,
  ): Promise<AccountDeletionStatusResponseDto> {
    return this.accountDeletion.getStatus(user.id);
  }

  @Post('delete-account')
  @HttpCode(200)
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({
    summary:
      'Request self-service account & personal-data erasure after password confirmation (SRS 3.2.22.5)',
  })
  async deleteAccount(
    @CurrentUser() user: AuthUser,
    @Body() dto: DeleteAccountRequestDto,
    @Res({ passthrough: true }) res: Response,
  ): Promise<DeleteAccountResponseDto> {
    const result = await this.accountDeletion.requestDeletion(
      user.id,
      dto.password,
    );
    if (result.status === 'deleted') {
      res.clearCookie(SESSION_COOKIE, {
        httpOnly: true,
        sameSite: 'lax',
        secure: this.config.isProduction,
        path: '/',
      });
    }
    return result;
  }

  @Delete('delete-account')
  @HttpCode(200)
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({
    summary:
      'Cancel a pending self-service account deletion request while on retention hold',
  })
  cancelDeletion(@CurrentUser() user: AuthUser): Promise<MessageResponseDto> {
    return this.accountDeletion.cancelDeletion(user.id);
  }
}
