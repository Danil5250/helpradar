import { Injectable, Logger } from '@nestjs/common';
import { Cron, CronExpression } from '@nestjs/schedule';
import { GatheringsService } from './gatherings.service';

/** SRS 3.2.26: automatic closing of gatherings whose period has ended. */
@Injectable()
export class GatheringsTasks {
  private readonly logger = new Logger(GatheringsTasks.name);

  constructor(private readonly gatherings: GatheringsService) {}

  @Cron(CronExpression.EVERY_5_MINUTES)
  async closeExpired(): Promise<void> {
    const closed = await this.gatherings.closeExpired();
    if (closed) this.logger.log(`Closed ${closed} expired gathering(s)`);
  }

  @Cron(CronExpression.EVERY_MINUTE)
  async sendExpiryReminders(): Promise<void> {
    const reminded = await this.gatherings.sendExpiryReminders();
    if (reminded)
      this.logger.log(`Sent ${reminded} gathering expiry reminder(s)`);
  }
}
