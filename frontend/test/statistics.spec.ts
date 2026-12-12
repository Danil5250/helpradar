import { describe, expect, it } from 'vitest';
import {
  buildMonthlyChartSeries,
  formatResponseTime,
  formatStatCurrency,
  formatStatNumber,
  formatStatRating,
  STATISTICS_CHART_COLORS,
} from '../utils/statistics';

describe('personal statistics formatting and chart helpers', () => {
  it('formats numbers, currency and ratings according to locale', () => {
    expect(formatStatNumber(12500, 'en')).toBe('12,500');
    expect(formatStatCurrency(12500, 'en')).toBe('12,500 ₴');
    expect(formatStatRating(null, 'en')).toBe('-');
    expect(formatStatRating(4.7, 'en')).toBe('4.7');
    expect(formatStatRating(5, 'en')).toBe('5.0');
    expect(formatStatRating(4.5, 'uk')).toBe('4,5');
  });

  it('formats average time to first response in minutes below 1 hour and rounded hours otherwise', () => {
    const labels = {
      minutes: (count: number) => `${count} min`,
      hours: (count: string) => `${count} h`,
    };
    expect(formatResponseTime(null, 'en', labels)).toBe('-');
    expect(formatResponseTime(0.01, 'en', labels)).toBe('1 min');
    expect(formatResponseTime(0.25, 'en', labels)).toBe('15 min');
    expect(formatResponseTime(1, 'en', labels)).toBe('1 h');
    expect(formatResponseTime(2.56, 'en', labels)).toBe('2.6 h');
  });

  it('builds a single chart series when there are no closed gatherings and two series otherwise', () => {
    const labels = { help: 'Help provided', gatherings: 'Closed gatherings' };
    const helpOnly = buildMonthlyChartSeries(
      [
        { month: '2026-11-01', completedHelp: 1, closedGatherings: 0, completed: 1 },
        { month: '2026-12-01', completedHelp: 3, closedGatherings: 0, completed: 3 },
      ],
      labels
    );
    expect(helpOnly).toEqual([
      {
        key: 'help',
        label: 'Help provided',
        color: STATISTICS_CHART_COLORS.help,
        values: [1, 3],
      },
    ]);

    const withGatherings = buildMonthlyChartSeries(
      [
        { month: '2026-11-01', completedHelp: 1, closedGatherings: 2, completed: 3 },
        { month: '2026-12-01', completedHelp: 0, closedGatherings: 0, completed: 0 },
      ],
      labels
    );
    expect(withGatherings).toHaveLength(2);
    expect(withGatherings[1]).toEqual({
      key: 'gatherings',
      label: 'Closed gatherings',
      color: STATISTICS_CHART_COLORS.gatherings,
      values: [2, 0],
    });
  });
});
