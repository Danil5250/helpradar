import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import appConfig from './config/app.config';
import { ConfigModule, ConfigType } from '@nestjs/config';
import { buildDataSourceOptions } from './config/database.config';
import { UsersModule } from './modules/users/users.module';
import { AuthModule } from './modules/auth/auth.module';
import { CommonModule } from './common/common.module';
import { AnnouncementModule } from './modules/announcement/announcement.module';
import { GeocodingModule } from './modules/geocoding/geocoding.module';
import { StorageModule } from './modules/storage/storage.module';
import { CategoriesModule } from './modules/categories/categories.module';
import { CommentsModule } from './modules/comments/comments.module';
import { ProfileModule } from './modules/profile/profile.module';
import { ScheduleModule } from '@nestjs/schedule';
import { HealthController } from './modules/health/health.controller';
import { HelpModule } from './modules/help/help.module';
import { SharingModule } from './modules/sharing/sharing.module';
import { ChatModule } from './modules/chat/chat.module';
import { GatheringsModule } from './modules/gatherings/gatherings.module';
import { PaymentsModule } from './modules/payments/payments.module';
import { ComplaintsModule } from './modules/complaints/complaints.module';
import { AdminModule } from './modules/admin/admin.module';
import { NotificationsModule } from './modules/notifications/notifications.module';

@Module({
  imports: [
    // environment files are loaded by ./config/env (".env.local" first, then ".env")
    ConfigModule.forRoot({
      isGlobal: true,
      ignoreEnvFile: true,
      load: [appConfig],
    }),
    // scheduled jobs (expiry, reminders, clean-up) can be switched off, e.g. for tests
    ...(process.env.DISABLE_SCHEDULER === 'true'
      ? []
      : [ScheduleModule.forRoot()]),
    TypeOrmModule.forRootAsync({
      inject: [appConfig.KEY],
      useFactory: (config: ConfigType<typeof appConfig>) => ({
        ...buildDataSourceOptions(config),
        retryAttempts: 3,
        retryDelay: 1000,
      }),
    }),
    CommonModule,
    UsersModule,
    AuthModule,
    CategoriesModule,
    StorageModule,
    GeocodingModule,
    AnnouncementModule,
    CommentsModule,
    ProfileModule,
    HelpModule,
    SharingModule,
    ChatModule,
    GatheringsModule,
    PaymentsModule,
    ComplaintsModule,
    AdminModule,
    NotificationsModule,
  ],
  controllers: [HealthController],
})
export class AppModule {}
