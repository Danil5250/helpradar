import { ApiProperty } from '@nestjs/swagger';
import { IsInt, Max, Min } from 'class-validator';
import { v } from '../../../common/validation';
import { MAX_DONATION, MIN_DONATION } from '../payments.constants';

const GATHERING = v('GATHERING_INVALID', 'Choose a gathering.');
const AMOUNT = v(
  'AMOUNT_INVALID',
  `Enter a whole sum from ${MIN_DONATION} to 999 999 UAH.`,
);

export class CreatePaymentRequestDto {
  @ApiProperty({ example: 42, description: 'Id of the gathering' })
  @IsInt(GATHERING)
  @Min(1, GATHERING)
  @Max(999_999_999, GATHERING)
  gatheringId: number;

  @ApiProperty({
    example: 100,
    minimum: MIN_DONATION,
    maximum: MAX_DONATION,
    description: 'Donation in whole UAH',
  })
  @IsInt(AMOUNT)
  @Min(MIN_DONATION, AMOUNT)
  @Max(MAX_DONATION, AMOUNT)
  amount: number;
}
