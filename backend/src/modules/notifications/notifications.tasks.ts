import { Injectable, Logger } from '@nestjs/common';
import { Cron, CronExpression } from '@nestjs/schedule';
import { NotificationsService } from './notifications.service';

/** Removes old read in-app notifications after 90 days. */
@Injectable()
export class NotificationsTasks {
  private readonly logger = new Logger(NotificationsTasks.name);

  constructor(private readonly notifications: NotificationsService) {}

  @Cron(CronExpression.EVERY_DAY_AT_4AM)
  async purgeOldRead(): Promise<void> {
    const removed = await this.notifications.purgeOldRead();
    if (removed > 0) {
      this.logger.log(`Removed ${removed} old read notification(s)`);
    }
  }
}
