import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { AuthModule } from '../auth/auth.module';
import { Gathering } from '../gatherings/entities/gathering.entity';
import { GatheringDonation } from './entities/gathering-donation.entity';
import { MonobankClient } from './monobank.client';
import { PaymentsController } from './payments.controller';
import { PaymentsService } from './payments.service';

@Module({
  imports: [
    TypeOrmModule.forFeature([Gathering, GatheringDonation]),
    AuthModule,
  ],
  controllers: [PaymentsController],
  providers: [PaymentsService, MonobankClient],
})
export class PaymentsModule {}
