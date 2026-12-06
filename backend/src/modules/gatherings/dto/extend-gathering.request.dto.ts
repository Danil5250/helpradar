import { ApiProperty } from '@nestjs/swagger';
import { IsInt, Max, Min } from 'class-validator';
import { v } from '../../../common/validation';
import { GATHERING_MAX_EXTENSION_DAYS } from '../gatherings.constants';

const DAYS = v('EXTENSION_INVALID', 'Choose 1 to 14 days.');

/** SRS 3.2.26: the author extends an active gathering by up to 14 days. */
export class ExtendGatheringRequestDto {
  @ApiProperty({
    minimum: 1,
    maximum: GATHERING_MAX_EXTENSION_DAYS,
    example: 7,
  })
  @IsInt(DAYS)
  @Min(1, DAYS)
  @Max(GATHERING_MAX_EXTENSION_DAYS, DAYS)
  days: number;
}
