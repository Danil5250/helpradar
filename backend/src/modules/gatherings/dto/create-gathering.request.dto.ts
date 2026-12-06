import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import {
  IsBoolean,
  IsInt,
  IsOptional,
  IsString,
  Length,
  Matches,
  Max,
  Min,
} from 'class-validator';
import { v } from '../../../common/validation';
import {
  GATHERING_DEFAULT_DAYS,
  GATHERING_MAX_DAYS,
  JAR_URL_REGEX,
  MAX_GOAL,
} from '../gatherings.constants';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;

const TITLE = v('TITLE_INVALID', 'Title must be 5–100 characters.');
const DESCRIPTION = v(
  'DESCRIPTION_INVALID',
  'Description must be 10–2000 characters.',
);
// SRS 3.2.25.2: both texts are 5 to 225 characters long
const WHO = v('WHO_NEEDS_HELP_INVALID', 'Enter 5–225 characters.');
const WHERE = v('WHERE_SPENT_INVALID', 'Enter 5–225 characters.');
const DURATION = v('DURATION_INVALID', 'Choose a period of 1 to 30 days.');
const GOAL = v('GOAL_INVALID', 'Enter a whole sum from 1 to 100 000 000 UAH.');
const COLLECTED = v(
  'COLLECTED_INVALID',
  'Enter a whole sum from 0 to 100 000 000 UAH.',
);
const CATEGORY = v('CATEGORY_INVALID', 'Choose a category from the list.');

export class CreateGatheringRequestDto {
  @ApiProperty({ minLength: 5, maxLength: 100 })
  @Transform(trim)
  @IsString(TITLE)
  @Length(5, 100, TITLE)
  title: string;

  @ApiProperty({ minLength: 10, maxLength: 2000 })
  @Transform(trim)
  @IsString(DESCRIPTION)
  @Length(10, 2000, DESCRIPTION)
  description: string;

  @ApiProperty({ minLength: 5, maxLength: 225 })
  @Transform(trim)
  @IsString(WHO)
  @Length(5, 225, WHO)
  whoNeedsHelp: string;

  @ApiProperty({ minLength: 5, maxLength: 225 })
  @Transform(trim)
  @IsString(WHERE)
  @Length(5, 225, WHERE)
  whereSpent: string;

  @ApiProperty({ example: 2 })
  @IsInt(CATEGORY)
  @Min(1, CATEGORY)
  @Max(999_999_999, CATEGORY)
  categoryId: number;

  @ApiProperty({ example: 45000, description: 'Whole hryvnias' })
  @IsInt(GOAL)
  @Min(1, GOAL)
  @Max(MAX_GOAL, GOAL)
  goal: number;

  @ApiPropertyOptional({ example: 38400, default: 0 })
  @IsOptional()
  @IsInt(COLLECTED)
  @Min(0, COLLECTED)
  @Max(MAX_GOAL, COLLECTED)
  collected?: number;

  @ApiProperty({ example: 'https://send.monobank.ua/jar/3wR9tL5bYz' })
  @Transform(trim)
  @Matches(
    JAR_URL_REGEX,
    v('JAR_URL_INVALID', 'Enter a link like send.monobank.ua/jar/...'),
  )
  jarUrl: string;

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean(v('URGENT_INVALID', 'Invalid value.'))
  isUrgent?: boolean;

  /** SRS 3.2.25.2: how long the gathering accepts support, 1 to 30 days (default 30). */
  @ApiPropertyOptional({
    minimum: 1,
    maximum: GATHERING_MAX_DAYS,
    default: GATHERING_DEFAULT_DAYS,
  })
  @IsOptional()
  @IsInt(DURATION)
  @Min(1, DURATION)
  @Max(GATHERING_MAX_DAYS, DURATION)
  durationDays?: number;
}
