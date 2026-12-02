import { ApiProperty } from '@nestjs/swagger';
import { IsInt, IsUUID, Max, Min } from 'class-validator';

export class CreateCheckoutRequestDto {
  @ApiProperty({
    description: 'Donation in whole UAH',
    minimum: 50,
    maximum: 999999,
  })
  @IsInt()
  @Min(50)
  @Max(999999)
  amount: number;

  @ApiProperty({
    description: 'UUID reused when retrying the same checkout attempt',
    format: 'uuid',
  })
  @IsUUID('4')
  attemptId: string;
}
