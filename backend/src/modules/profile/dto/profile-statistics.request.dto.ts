import { ApiPropertyOptional } from '@nestjs/swagger';
import { IsIn, IsOptional } from 'class-validator';
import { v } from '../../../common/validation';

/** SRS 3.2.13.2 Inputs: period selector for personal statistics. */
export const STATISTICS_PERIODS = ['30d', '12m', 'all'] as const;
export type StatisticsPeriod = (typeof STATISTICS_PERIODS)[number];

export class ProfileStatisticsRequestDto {
  @ApiPropertyOptional({
    enum: STATISTICS_PERIODS,
    default: 'all',
    description: 'Statistics period: last 30 days, last 12 months or all time',
  })
  @IsOptional()
  @IsIn(STATISTICS_PERIODS, v('PERIOD_INVALID', 'Choose a valid period.'))
  period?: StatisticsPeriod;
}
