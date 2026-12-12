import type { AnnouncementTypeFilter } from '~/types/announcement';

export interface FeedQuery {
  q?: string;
  categoryIds?: string;
  urgentOnly?: boolean;
  dateFrom?: string;
  dateTo?: string;
  status?: string;
  type?: AnnouncementTypeFilter;
}

export function emptyFilters(type: AnnouncementTypeFilter | '' = '') {
  return { q: '', categories: [] as number[], urgent: false, period: '', from: '', to: '', status: '', type };
}
export type FeedSelection = ReturnType<typeof emptyFilters>;

// SRS 3.2.9. Use the same publication calendar as the API, including across DST changes.
export function feedQuery(filters: FeedSelection, now = new Date()): FeedQuery {
  const { q, categories, urgent, period, from, to, status, type } = filters;
  const query: FeedQuery = {};
  if (q.trim()) query.q = q.trim();
  if (categories.length) query.categoryIds = categories.join(',');
  if (urgent) query.urgentOnly = true;
  if (type) query.type = type;
  if (status) query.status = status;
  if (period === 'custom') {
    if (from) query.dateFrom = from;
    if (to) query.dateTo = to;
  } else if (period) {
    const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Kyiv' }).format(now);
    const start = new Date(today);
    start.setUTCDate(start.getUTCDate() - Number(period) + 1);
    query.dateFrom = start.toISOString().slice(0, 10);
    query.dateTo = today;
  }
  return query;
}

export function filterError(filters: FeedSelection) {
  if (Array.from(filters.q.trim()).length === 1) return 'search.short';
  if (filters.period === 'custom' && filters.from && filters.to && filters.from > filters.to) return 'search.range';
  return '';
}

export function highlightParts(text: string, query = '') {
  const words = (value: string) => value.toLowerCase().replace(/['’ʼ]/gu, '');
  const tokens = /[\p{L}\p{N}]+(?:['’ʼ][\p{L}\p{N}]+)*/gu;
  const terms = new Set(query.match(tokens)?.map(words));
  if (!terms.size) return [{ text, match: false }];
  return text
    .split(new RegExp('(' + tokens.source + ')', 'gu'))
    .filter(Boolean)
    .map((part) => ({ text: part, match: terms.has(words(part)) }));
}
