import { ApiProperty } from '@nestjs/swagger';
import { IsString, MaxLength, MinLength } from 'class-validator';

/** SRS 3.2.22.5: password re-entry required before erasing the account. */
export class DeleteAccountRequestDto {
  @ApiProperty({ description: 'Current account password for confirmation' })
  @IsString({ message: 'PASSWORD_REQUIRED' })
  @MinLength(1, { message: 'PASSWORD_REQUIRED' })
  @MaxLength(128, { message: 'PASSWORD_INCORRECT' })
  password: string;
}
