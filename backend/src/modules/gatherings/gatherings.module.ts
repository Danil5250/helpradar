import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { AnnouncementModule } from '../announcement/announcement.module';
import { AuthModule } from '../auth/auth.module';
import { CategoriesModule } from '../categories/categories.module';
import { StorageModule } from '../storage/storage.module';
import { GatheringPhoto } from './entities/gathering-photo.entity';
import { Gathering } from './entities/gathering.entity';
import { GatheringsController } from './gatherings.controller';
import { GatheringsService } from './gatherings.service';
import { GatheringsTasks } from './gatherings.tasks';

@Module({
  imports: [
    TypeOrmModule.forFeature([Gathering, GatheringPhoto]),
    AnnouncementModule,
    AuthModule,
    CategoriesModule,
    StorageModule,
  ],
  controllers: [GatheringsController],
  providers: [GatheringsService, GatheringsTasks],
})
export class GatheringsModule {}
