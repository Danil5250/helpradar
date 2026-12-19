import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AuthModule } from '../auth/auth.module';
import { MailModule } from '../email/mail.module';
import { Gathering } from '../gatherings/entities/gathering.entity';
import { HelpResponse } from '../help/entities/help-response.entity';
import { User } from '../users/entities/user.entity';
import { ChatController } from './chat.controller';
import { ChatNotificationTasks } from './chat-notifications.tasks';
import { ChatService } from './chat.service';
import { ChatBlock } from './entities/chat-block.entity';
import { ChatDialog } from './entities/chat-dialog.entity';
import { StreamGateway } from './stream-gateway.service';

@Module({
  imports: [
    TypeOrmModule.forFeature([
      Announcement,
      HelpResponse,
      User,
      Gathering,
      ChatDialog,
      ChatBlock,
    ]),
    AuthModule,
    MailModule,
  ],
  controllers: [ChatController],
  providers: [ChatService, StreamGateway, ChatNotificationTasks],
  exports: [StreamGateway],
})
export class ChatModule {}
