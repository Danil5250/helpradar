import { ApiProperty } from '@nestjs/swagger';
import {
  DONATION_STATUSES,
  type DonationStatus,
} from '../entities/gathering-donation.entity';

export class CreatePaymentResponseDto {
  @ApiProperty()
  invoiceId: string;

  @ApiProperty({ description: 'monobank page where the donor pays' })
  pageUrl: string;
}

export class PaymentStatusResponseDto {
  @ApiProperty()
  invoiceId: string;

  @ApiProperty({ enum: DONATION_STATUSES })
  status: DonationStatus;
}
