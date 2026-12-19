import { Inject, Injectable, Logger } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { Cron, CronExpression } from '@nestjs/schedule';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource } from 'typeorm';
import appConfig from '../../config/app.config';
import { MailService } from '../email/mail.service';
import type { MailLocale } from '../email/mail.templates';
import { chatOfflineMessageEmail } from '../notifications/notifications.templates';
import { User } from '../users/entities/user.entity';
import { isBlocked } from '../users/users.service';
import { ChatDialog } from './entities/chat-dialog.entity';
import { StreamGateway } from './stream-gateway.service';

const STREAM_USER = /^user-(\d+)$/;
const OFFLINE_THRESHOLD_MS = 15 * 60_000;

/** SRS 3.2.16.3 step 6: send an e-mail notification when a recipient has been offline > 15 min with an unread message. */
@Injectable()
export class ChatNotificationTasks {
  private readonly logger = new Logger(ChatNotificationTasks.name);

  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly gateway: StreamGateway,
    private readonly mail: MailService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  @Cron(CronExpression.EVERY_MINUTE)
  async sendOfflineNotifications(
    offlineThresholdMs = OFFLINE_THRESHOLD_MS,
  ): Promise<number> {
    if (!this.gateway.isConfigured()) return 0;

    let candidates;
    try {
      candidates =
        await this.gateway.findOfflineUnreadCandidates(offlineThresholdMs);
    } catch (error) {
      this.logger.warn(
        `Could not check offline chat messages: ${error instanceof Error ? error.message : 'unknown error'}`,
      );
      return 0;
    }

    let sent = 0;
    const now = Date.now();
    for (const candidate of candidates) {
      const senderId = Number(STREAM_USER.exec(candidate.senderStreamId)?.[1]);
      const recipientId = Number(
        STREAM_USER.exec(candidate.recipientStreamId)?.[1],
      );
      if (!senderId || !recipientId) continue;

      const outboxId = await this.dataSource.transaction(async (manager) => {
        const dialog = await manager.findOne(ChatDialog, {
          where: { id: candidate.channelId },
          lock: { mode: 'pessimistic_write' },
        });
        if (!dialog) return null;
        if (dialog.lastNotifiedMessageId === candidate.messageId) return null;
        if (
          dialog.lastNotifiedAt &&
          now - dialog.lastNotifiedAt.getTime() < offlineThresholdMs
        ) {
          return null;
        }

        const [sender, recipient] = await Promise.all([
          manager.findOne(User, { where: { id: senderId } }),
          manager.findOne(User, { where: { id: recipientId } }),
        ]);
        if (
          !sender ||
          !recipient ||
          recipient.deletedAt ||
          !recipient.isConfirmedEmail ||
          !recipient.emailNotificationsEnabled ||
          !recipient.email.includes('@') ||
          isBlocked(recipient)
        ) {
          return null;
        }

        await manager.update(ChatDialog, dialog.id, {
          lastNotifiedMessageId: candidate.messageId,
          lastNotifiedAt: new Date(now),
        });

        const locale: MailLocale =
          recipient.preferredLanguage === 'en' ? 'en' : 'uk';
        const preview =
          candidate.text.trim() ||
          (candidate.attachmentsCount > 0
            ? locale === 'en'
              ? '[Attachment]'
              : '[Вкладення]'
            : '');
        const message = chatOfflineMessageEmail(
          locale,
          recipient.firstName,
          `${sender.firstName} ${sender.lastName}`,
          preview,
          `${this.config.appUrl}/chat`,
        );
        return (
          await this.mail.enqueue(
            manager,
            { to: recipient.email, ...message },
            'chat-offline-message',
          )
        ).id;
      });

      if (outboxId) {
        await this.mail.deliver(outboxId).catch((error: unknown) => {
          this.logger.warn(
            `Offline chat e-mail ${outboxId} stays queued: ${error instanceof Error ? error.message : 'unknown error'}`,
          );
        });
        sent += 1;
      }
    }
    return sent;
  }
}
