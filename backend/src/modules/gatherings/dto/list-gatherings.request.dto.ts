import { ApiPropertyOptional } from '@nestjs/swagger';
import { Type } from 'class-transformer';
import { IsIn, IsInt, IsOptional, Max, Min } from 'class-validator';
import { v } from '../../../common/validation';

export const GATHERING_SORTS = ['newest', 'urgent'] as const;
export type GatheringSort = (typeof GATHERING_SORTS)[number];
const PAGE = v('PAGE_INVALID', 'Invalid page number.');

export class ListGatheringsRequestDto {
  @ApiPropertyOptional({ default: 1, minimum: 1 })
  @IsOptional()
  @Type(() => Number)
  @IsInt(PAGE)
  @Min(1, PAGE)
  @Max(100_000, PAGE)
  page?: number;

  @ApiPropertyOptional({ enum: GATHERING_SORTS, default: 'newest' })
  @IsOptional()
  @IsIn(GATHERING_SORTS, v('SORT_INVALID', 'Invalid sort order.'))
  sort?: GatheringSort;
}
