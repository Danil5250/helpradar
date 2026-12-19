import {
  Controller,
  Get,
  HttpCode,
  Param,
  ParseIntPipe,
  Patch,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiCookieAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import { SessionAuthGuard } from '../auth/guards/session-auth.guard';
import {
  ListNotificationsRequestDto,
  NotificationListResponseDto,
  NotificationUnreadCountDto,
} from './dto/notifications.dto';
import { NotificationsService } from './notifications.service';

@ApiTags('Notifications')
@Controller('notifications')
@UseGuards(SessionAuthGuard)
@ApiCookieAuth()
export class NotificationsController {
  constructor(private readonly notifications: NotificationsService) {}

  @Get()
  @ApiOperation({ summary: 'List my in-app notifications' })
  list(
    @CurrentUser() user: AuthUser,
    @Query() query: ListNotificationsRequestDto,
  ): Promise<NotificationListResponseDto> {
    return this.notifications.listForUser(user.id, query);
  }

  @Get('unread-count')
  @ApiOperation({ summary: 'Get unread notifications count' })
  async unreadCount(
    @CurrentUser() user: AuthUser,
  ): Promise<NotificationUnreadCountDto> {
    return { unreadCount: await this.notifications.unreadCount(user.id) };
  }

  @Post('read-all')
  @HttpCode(200)
  @ApiOperation({ summary: 'Mark all notifications as read' })
  markAllRead(
    @CurrentUser() user: AuthUser,
  ): Promise<NotificationUnreadCountDto> {
    return this.notifications.markAllRead(user.id);
  }

  @Patch(':id/read')
  @ApiOperation({ summary: 'Mark one notification as read' })
  markRead(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseIntPipe) id: number,
  ): Promise<NotificationUnreadCountDto> {
    return this.notifications.markRead(user.id, id);
  }
}
