import { ApiProperty } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import {
  IsEnum,
  IsIn,
  IsInt,
  IsOptional,
  IsString,
  Max,
  MaxLength,
  Min,
} from 'class-validator';
import { v } from '../../../common/validation';
import {
  ComplaintReason,
  REPORTABLE_TARGETS,
  type ReportableTarget,
} from '../complaint.types';

const TARGET = v('COMPLAINT_TARGET_INVALID', 'Choose what you are reporting.');

/** SRS 3.2.7 "Report" button: what is reported and why. */
export class CreateComplaintRequestDto {
  @ApiProperty({ enum: REPORTABLE_TARGETS })
  @IsIn(REPORTABLE_TARGETS, TARGET)
  targetType: ReportableTarget;

  @ApiProperty({ example: 42 })
  @IsInt(TARGET)
  @Min(1, TARGET)
  @Max(2_147_483_647, TARGET)
  targetId: number;

  @ApiProperty({ enum: ComplaintReason })
  @IsEnum(
    ComplaintReason,
    v('COMPLAINT_REASON_REQUIRED', 'Choose the reason of the complaint.'),
  )
  reason: ComplaintReason;

  @ApiProperty({ required: false, maxLength: 500 })
  @IsOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString(v('COMPLAINT_COMMENT_INVALID', 'The comment is too long.'))
  @MaxLength(
    500,
    v(
      'COMPLAINT_COMMENT_INVALID',
      'The comment must be at most 500 characters.',
    ),
  )
  comment?: string;
}
