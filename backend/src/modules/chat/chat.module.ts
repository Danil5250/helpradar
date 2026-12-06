import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AuthModule } from '../auth/auth.module';
import { Gathering } from '../gatherings/entities/gathering.entity';
import { HelpResponse } from '../help/entities/help-response.entity';
import { User } from '../users/entities/user.entity';
import { ChatController } from './chat.controller';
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
  ],
  controllers: [ChatController],
  providers: [ChatService, StreamGateway],
  exports: [StreamGateway],
})
export class ChatModule {}
