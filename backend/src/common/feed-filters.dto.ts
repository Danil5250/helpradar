import { ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import {
  ArrayMaxSize,
  ArrayNotEmpty,
  IsArray,
  IsBoolean,
  IsDateString,
  IsInt,
  IsOptional,
  IsString,
  Length,
  Matches,
  Max,
  Min,
} from 'class-validator';
import { v } from './validation';

const CATEGORY = {
  ...v('CATEGORY_INVALID', 'Choose one or more valid categories.'),
  each: true,
};
const DATE = v('DATE_INVALID', 'Use a valid date in YYYY-MM-DD format.');

/** SRS 3.2.8–3.2.9. Calendar dates are inclusive in Europe/Kyiv. */
export class FeedFiltersDto {
  @ApiPropertyOptional({
    minLength: 2,
    maxLength: 100,
    description: 'Full-text search (SRS 3.2.8)',
  })
  @IsOptional()
  @Transform(({ value }) => (typeof value === 'string' ? value.trim() : value))
  @IsString()
  @Length(2, 100, v('SEARCH_LENGTH', 'Enter 2 to 100 characters.'))
  q?: string;

  @ApiPropertyOptional({
    type: [Number],
    description:
      'Any of these category IDs. Repeat the parameter or separate IDs with commas.',
  })
  @IsOptional()
  @Transform(({ value }) =>
    [value]
      .flat()
      .flatMap((item: unknown) =>
        typeof item === 'string'
          ? item.split(',').map((id) => (/^\d+$/.test(id) ? Number(id) : NaN))
          : [item],
      ),
  )
  @IsArray()
  @ArrayNotEmpty()
  @ArrayMaxSize(100)
  @IsInt(CATEGORY)
  @Min(1, CATEGORY)
  @Max(2147483647, CATEGORY)
  categoryIds?: number[];

  @ApiPropertyOptional({ type: Boolean })
  @IsOptional()
  @Transform(({ value }) =>
    value === 'true' ? true : value === 'false' ? false : value,
  )
  @IsBoolean(v('URGENT_INVALID', 'Choose true or false.'))
  urgentOnly?: boolean;

  @ApiPropertyOptional({ format: 'date' })
  @IsOptional()
  @Matches(/^\d{4}-\d{2}-\d{2}$/, DATE)
  @IsDateString({ strict: true }, DATE)
  dateFrom?: string;

  @ApiPropertyOptional({ format: 'date' })
  @IsOptional()
  @Matches(/^\d{4}-\d{2}-\d{2}$/, DATE)
  @IsDateString({ strict: true }, DATE)
  dateTo?: string;
}
