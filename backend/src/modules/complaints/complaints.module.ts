import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AuthModule } from '../auth/auth.module';
import { Comment } from '../comments/entities/comment.entity';
import { Gathering } from '../gatherings/entities/gathering.entity';
import { StorageModule } from '../storage/storage.module';
import { User } from '../users/entities/user.entity';
import { ComplaintsController } from './complaints.controller';
import { ComplaintsService } from './complaints.service';
import { Complaint } from './entities/complaint.entity';
import { ModerationTargetsService } from './moderation-targets.service';

@Module({
  imports: [
    TypeOrmModule.forFeature([
      Complaint,
      Announcement,
      Gathering,
      User,
      Comment,
    ]),
    AuthModule,
    StorageModule,
  ],
  controllers: [ComplaintsController],
  providers: [ComplaintsService, ModerationTargetsService],
  exports: [ModerationTargetsService],
})
export class ComplaintsModule {}
