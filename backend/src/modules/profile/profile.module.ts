import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { AuthModule } from '../auth/auth.module';
import { EmailVerificationToken } from '../auth/entities/email-verification-token.entity';
import { Comment } from '../comments/entities/comment.entity';
import { MailModule } from '../email/mail.module';
import { StorageModule } from '../storage/storage.module';
import { User } from '../users/entities/user.entity';
import { AccountDeletionService } from './account-deletion.service';
import { ProfileController } from './profile.controller';
import { ProfileStatisticsService } from './profile-statistics.service';
import { ProfileService } from './profile.service';
import { ProfileTasks } from './profile.tasks';
import { PublicProfileController } from './public-profile.controller';

@Module({
  imports: [
    TypeOrmModule.forFeature([User, EmailVerificationToken, Comment]),
    AuthModule,
    MailModule,
    StorageModule,
  ],
  controllers: [ProfileController, PublicProfileController],
  providers: [
    ProfileService,
    ProfileStatisticsService,
    AccountDeletionService,
    ProfileTasks,
  ],
})
export class ProfileModule {}
