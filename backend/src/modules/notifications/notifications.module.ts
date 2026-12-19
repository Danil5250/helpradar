import { Global, Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { AuthModule } from '../auth/auth.module';
import { MailModule } from '../email/mail.module';
import { User } from '../users/entities/user.entity';
import { Notification } from './entities/notification.entity';
import { NotificationsController } from './notifications.controller';
import { NotificationsService } from './notifications.service';
import { NotificationsTasks } from './notifications.tasks';

@Global()
@Module({
  imports: [
    TypeOrmModule.forFeature([Notification, User]),
    AuthModule,
    MailModule,
  ],
  controllers: [NotificationsController],
  providers: [NotificationsService, NotificationsTasks],
  exports: [NotificationsService],
})
export class NotificationsModule {}
