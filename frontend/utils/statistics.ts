import type { MonthlyActivity } from '~/types/profile';

/** Palette shared with Admin dashboard charts (distinct for colour-blind readers). */
export const STATISTICS_CHART_COLORS = {
  help: '#4F7A1F',
  gatherings: '#E07800',
} as const;

const intlLocale = (locale: string) => (locale === 'en' ? 'en-GB' : 'uk-UA');

export function formatStatNumber(value: number, locale = 'uk'): string {
  return new Intl.NumberFormat(intlLocale(locale)).format(value);
}

export function formatStatCurrency(amount: number, locale = 'uk'): string {
  return `${formatStatNumber(amount, locale)} ₴`;
}

export function formatStatRating(rating: number | null, locale = 'uk'): string {
  if (rating === null) return '-';
  return new Intl.NumberFormat(intlLocale(locale), {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  }).format(rating);
}

export function formatResponseTime(
  hours: number | null,
  locale: string,
  labels: { minutes: (count: number) => string; hours: (count: string) => string }
): string {
  if (hours === null) return '-';
  if (hours < 1) return labels.minutes(Math.max(1, Math.round(hours * 60)));
  const rounded = Math.round(hours * 10) / 10;
  return labels.hours(formatStatNumber(rounded, locale));
}

export interface MonthlyChartSeries {
  key: string;
  label: string;
  color: string;
  values: Array<number | null>;
}

/**
 * Builds the 12-month bar chart series. Shows a second series for closed gatherings
 * only when the user actually closed at least one gathering in the last 12 months.
 */
export function buildMonthlyChartSeries(monthly: MonthlyActivity[], labels: { help: string; gatherings: string }): MonthlyChartSeries[] {
  const series: MonthlyChartSeries[] = [
    {
      key: 'help',
      label: labels.help,
      color: STATISTICS_CHART_COLORS.help,
      values: monthly.map((row) => row.completedHelp),
    },
  ];
  if (monthly.some((row) => row.closedGatherings > 0)) {
    series.push({
      key: 'gatherings',
      label: labels.gatherings,
      color: STATISTICS_CHART_COLORS.gatherings,
      values: monthly.map((row) => row.closedGatherings),
    });
  }
  return series;
}
