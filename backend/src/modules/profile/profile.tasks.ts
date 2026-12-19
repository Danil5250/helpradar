import { Injectable, Logger } from '@nestjs/common';
import { Cron, CronExpression } from '@nestjs/schedule';
import { AccountDeletionService } from './account-deletion.service';

/** SRS 3.5.4: execute pending self-service account deletions within 24h after retention holds clear. */
@Injectable()
export class ProfileTasks {
  private readonly logger = new Logger(ProfileTasks.name);

  constructor(private readonly accountDeletion: AccountDeletionService) {}

  @Cron(CronExpression.EVERY_HOUR)
  async processPendingDeletions(): Promise<void> {
    const completed = await this.accountDeletion.processPendingDeletions();
    if (completed > 0) {
      this.logger.log(
        `Completed ${completed} pending self-service account deletion(s)`,
      );
    }
  }
}
