import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AuthModule } from '../auth/auth.module';
import { ChatModule } from '../chat/chat.module';
import { ChatDialog } from '../chat/entities/chat-dialog.entity';
import { Comment } from '../comments/entities/comment.entity';
import { Gathering } from '../gatherings/entities/gathering.entity';
import { StorageModule } from '../storage/storage.module';
import { User } from '../users/entities/user.entity';
import { ComplaintsController } from './complaints.controller';
import { ComplaintsService } from './complaints.service';
import { Complaint } from './entities/complaint.entity';
import { ReportedMessage } from './entities/reported-message.entity';
import { ModerationTargetsService } from './moderation-targets.service';
import { ReportedMessagesService } from './reported-messages.service';

@Module({
  imports: [
    TypeOrmModule.forFeature([
      Complaint,
      Announcement,
      Gathering,
      User,
      Comment,
      ReportedMessage,
      ChatDialog,
    ]),
    AuthModule,
    ChatModule,
    StorageModule,
  ],
  controllers: [ComplaintsController],
  providers: [
    ComplaintsService,
    ModerationTargetsService,
    ReportedMessagesService,
  ],
  exports: [ModerationTargetsService, ReportedMessagesService],
})
export class ComplaintsModule {}
