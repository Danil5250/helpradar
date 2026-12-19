import { ApiPropertyOptional } from '@nestjs/swagger';
import { Transform, Type } from 'class-transformer';
import { IsBoolean, IsInt, IsOptional, Max, Min } from 'class-validator';
import type { NotificationType } from '../notification.types';

export class ListNotificationsRequestDto {
  @ApiPropertyOptional({ default: 1, minimum: 1 })
  @IsOptional()
  @Type(() => Number)
  @IsInt({ message: 'PAGE_INVALID' })
  @Min(1, { message: 'PAGE_INVALID' })
  @Max(1000, { message: 'PAGE_INVALID' })
  page?: number;

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @Transform(({ value }) => value === true || value === 'true' || value === '1')
  @IsBoolean()
  unreadOnly?: boolean;
}

export class NotificationItemDto {
  id: number;
  type: NotificationType;
  titleUk: string;
  titleEn: string;
  bodyUk: string;
  bodyEn: string;
  link: string | null;
  readAt: string | null;
  createdAt: string;
}

export class NotificationListResponseDto {
  items: NotificationItemDto[];
  page: number;
  pageSize: number;
  hasMore: boolean;
  unreadCount: number;
}

export class NotificationUnreadCountDto {
  unreadCount: number;
}
