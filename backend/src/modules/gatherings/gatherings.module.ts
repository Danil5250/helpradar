import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import Stripe from 'stripe';
import appConfig, { type AppConfig } from '../../config/app.config';
import { AnnouncementModule } from '../announcement/announcement.module';
import { AuthModule } from '../auth/auth.module';
import { CategoriesModule } from '../categories/categories.module';
import { StorageModule } from '../storage/storage.module';
import { GatheringPhoto } from './entities/gathering-photo.entity';
import { Gathering } from './entities/gathering.entity';
import { GatheringDonation } from './entities/gathering-donation.entity';
import { GatheringPaymentsController } from './gathering-payments.controller';
import { GatheringPaymentsService } from './gathering-payments.service';
import { GatheringsController } from './gatherings.controller';
import { GatheringsService } from './gatherings.service';

@Module({
  imports: [
    TypeOrmModule.forFeature([Gathering, GatheringPhoto, GatheringDonation]),
    AnnouncementModule,
    AuthModule,
    CategoriesModule,
    StorageModule,
  ],
  controllers: [GatheringsController, GatheringPaymentsController],
  providers: [
    GatheringsService,
    GatheringPaymentsService,
    {
      provide: Stripe,
      inject: [appConfig.KEY],
      useFactory: (config: AppConfig) =>
        config.stripe.secretKey
          ? new Stripe(config.stripe.secretKey, {
              timeout: 10000,
              maxNetworkRetries: 1,
            })
          : null,
    },
  ],
})
export class GatheringsModule {}
