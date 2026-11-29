import { ApiProperty } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import { IsString, Length } from 'class-validator';
import { v } from '../../../common/validation';

const REPORT = v('REPORT_INVALID', 'The report must be 10–2000 characters.');

export class GatheringReportRequestDto {
  @ApiProperty({ minLength: 10, maxLength: 2000 })
  @Transform(({ value }: { value: unknown }) =>
    typeof value === 'string' ? value.trim() : value,
  )
  @IsString(REPORT)
  @Length(10, 2000, REPORT)
  text: string;
}
