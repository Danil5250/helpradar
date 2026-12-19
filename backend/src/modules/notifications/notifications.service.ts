import { Inject, Injectable, Logger } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectRepository } from '@nestjs/typeorm';
import { EntityManager, IsNull, LessThan, Repository } from 'typeorm';
import appConfig from '../../config/app.config';
import { MailService } from '../email/mail.service';
import type { MailLocale } from '../email/mail.templates';
import { User } from '../users/entities/user.entity';
import {
  NotificationItemDto,
  NotificationListResponseDto,
} from './dto/notifications.dto';
import { Notification } from './entities/notification.entity';
import type { NotificationType } from './notification.types';
import type { EmailBuilder, InAppPayload } from './notifications.templates';

export const NOTIFICATIONS_PAGE_SIZE = 20;
const READ_RETENTION_DAYS = 90;

export interface NotifyOptions {
  userId: number;
  type: NotificationType;
  inApp: InAppPayload;
  email?: EmailBuilder | null;
  emailKind?: string;
  sendEmail?: boolean;
  mandatoryEmail?: boolean;
  createInApp?: boolean;
}

const clip = (value: string, max: number): string =>
  value.length > max ? `${value.slice(0, max - 1)}…` : value;

@Injectable()
export class NotificationsService {
  private readonly logger = new Logger(NotificationsService.name);

  constructor(
    @InjectRepository(Notification)
    private readonly notifications: Repository<Notification>,
    private readonly mail: MailService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  /**
   * Stores an in-app notification and optionally queues a localized e-mail in the SAME database
   * transaction. Call `deliverAll()` after the transaction commits.
   */
  async notify(
    manager: EntityManager,
    options: NotifyOptions,
  ): Promise<string | null> {
    const user = await manager.findOne(User, { where: { id: options.userId } });
    if (!user || user.deletedAt) return null;

    if (options.createInApp !== false) {
      await manager.save(
        Notification,
        manager.create(Notification, {
          userId: user.id,
          type: options.type,
          titleUk: clip(options.inApp.titleUk, 200),
          titleEn: clip(options.inApp.titleEn, 200),
          bodyUk: clip(options.inApp.bodyUk, 1000),
          bodyEn: clip(options.inApp.bodyEn, 1000),
          link: options.inApp.link ? clip(options.inApp.link, 255) : null,
          readAt: null,
        }),
      );
    }

    const shouldEmail =
      options.sendEmail !== false &&
      Boolean(options.email) &&
      user.isConfirmedEmail &&
      user.email.includes('@') &&
      (options.mandatoryEmail === true || user.emailNotificationsEnabled);

    if (!shouldEmail || !options.email) return null;

    const locale: MailLocale = user.preferredLanguage === 'en' ? 'en' : 'uk';
    const message = options.email(locale, user.firstName, this.config.appUrl);
    const outbox = await this.mail.enqueue(
      manager,
      { to: user.email, ...message },
      options.emailKind ?? options.type,
    );
    return outbox.id;
  }

  /** Attempts immediate delivery of all queued outbox IDs after transaction commit. */
  async deliverAll(outboxIds: Array<string | null | undefined>): Promise<void> {
    for (const id of outboxIds) {
      if (!id) continue;
      await this.mail.deliver(id).catch((error: unknown) => {
        this.logger.warn(
          `Notification e-mail ${id} stays queued: ${error instanceof Error ? error.message : 'unknown error'}`,
        );
      });
    }
  }

  async listForUser(
    userId: number,
    options: { page?: number; unreadOnly?: boolean } = {},
  ): Promise<NotificationListResponseDto> {
    const page = Math.max(1, options.page ?? 1);
    const where = options.unreadOnly
      ? { userId, readAt: IsNull() }
      : { userId };

    const [rows, unreadCount] = await Promise.all([
      this.notifications.find({
        where,
        order: { createdAt: 'DESC', id: 'DESC' },
        skip: (page - 1) * NOTIFICATIONS_PAGE_SIZE,
        take: NOTIFICATIONS_PAGE_SIZE + 1,
      }),
      this.unreadCount(userId),
    ]);

    const hasMore = rows.length > NOTIFICATIONS_PAGE_SIZE;
    const items: NotificationItemDto[] = rows
      .slice(0, NOTIFICATIONS_PAGE_SIZE)
      .map((row) => ({
        id: row.id,
        type: row.type,
        titleUk: row.titleUk,
        titleEn: row.titleEn,
        bodyUk: row.bodyUk,
        bodyEn: row.bodyEn,
        link: row.link,
        readAt: row.readAt?.toISOString() ?? null,
        createdAt: row.createdAt.toISOString(),
      }));

    return {
      items,
      page,
      pageSize: NOTIFICATIONS_PAGE_SIZE,
      hasMore,
      unreadCount,
    };
  }

  unreadCount(userId: number): Promise<number> {
    return this.notifications.count({ where: { userId, readAt: IsNull() } });
  }

  async markRead(userId: number, id: number): Promise<{ unreadCount: number }> {
    await this.notifications.update(
      { id, userId, readAt: IsNull() },
      { readAt: new Date() },
    );
    return { unreadCount: await this.unreadCount(userId) };
  }

  async markAllRead(userId: number): Promise<{ unreadCount: number }> {
    await this.notifications.update(
      { userId, readAt: IsNull() },
      { readAt: new Date() },
    );
    return { unreadCount: 0 };
  }

  async purgeOldRead(): Promise<number> {
    const cutoff = new Date(Date.now() - READ_RETENTION_DAYS * 86_400_000);
    const result = await this.notifications.delete({
      readAt: LessThan(cutoff),
    });
    return result.affected ?? 0;
  }
}
