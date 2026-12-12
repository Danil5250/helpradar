import type { ObjectLiteral, SelectQueryBuilder } from 'typeorm';
import { validationFailed } from './errors';
import type { FeedFiltersDto } from './feed-filters.dto';

// SRS Appendix A.2. Match the localized labels only while the stored category
// still has its default name. Custom category names are searched directly.
const categoryLabels = JSON.stringify({
  'Food & Water': 'Їжа та вода',
  'Medicine & Healthcare': 'Ліки та медична допомога',
  'Transportation & Evacuation': 'Транспорт та евакуація',
  'Temporary Shelter & Housing': 'Тимчасове житло та прихисток',
  'Clothing & Basic Needs': 'Одяг та речі першої потреби',
  'Psychological Support': 'Психологічна підтримка',
  'Animal & Pet Care': 'Догляд за тваринами',
  'Household & Repair Help': 'Побутова та ремонтна допомога',
  'Legal & Bureaucratic Aid': 'Юридична та бюрократична допомога',
  'Child Care & Education': 'Догляд за дітьми та освіта',
  'Other Mutual Aid': 'Інша взаємодопомога',
});

export function searchExcerpt(description: string, keyword?: string) {
  if (description.length <= 160) return description;
  const tokens = /[\p{L}\p{N}]+(?:['’ʼ][\p{L}\p{N}]+)*/gu;
  const fold = (word: string) => word.toLowerCase().replace(/['’ʼ]/gu, '');
  const terms = new Set(keyword?.match(tokens)?.map(fold));
  let start = 0;
  if (terms.size) {
    for (const match of description.matchAll(tokens)) {
      if (!terms.has(fold(match[0]))) continue;
      start = Math.max(0, match.index - 40);
      break;
    }
  }
  const excerpt = start
    ? '...' + description.slice(start).trimStart()
    : description;
  return excerpt.length > 160
    ? `${excerpt.slice(0, 157).trimEnd()}...`
    : excerpt;
}

// Keep these expressions in sync with the GIN indexes. The simple dictionary
// retains Ukrainian words and short terms. Fold Cyrillic even under a C locale.
const normalize = (sql: string) =>
  `translate(${sql}, 'АБВГҐДЕЁЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ’ʼ''', 'абвгґдеёєжзиіїйклмнопрстуфхцчшщъыьэюя')`;
export const feedVector = (prefix = '') =>
  `setweight(to_tsvector('simple', ${normalize(`coalesce(${prefix}title, '')`)}), 'A') ||
   setweight(to_tsvector('simple', ${normalize(prefix + 'description')}), 'B')`;
const search = `plainto_tsquery('simple', ${normalize(':keyword')})`;

/** SRS 3.2.9.3: OR within categories, AND between criteria, before pagination. */
export function applyFeedFilters<T extends ObjectLiteral>(
  qb: SelectQueryBuilder<T>,
  filters: FeedFiltersDto & { status?: string },
  feed: 'a' | 'gathering',
) {
  const { categoryIds, urgentOnly, dateFrom, dateTo, q, status } = filters;
  if (dateFrom && dateTo && dateFrom > dateTo)
    throw validationFailed({
      dateTo: {
        code: 'DATE_RANGE_INVALID',
        message: 'The start date must be earlier than the end date.',
      },
    });
  const date = feed === 'a' ? 'a.datePosted' : 'gathering.createdAt';
  if (categoryIds)
    qb.andWhere(`${feed}.categoryId IN (:...categoryIds)`, { categoryIds });
  if (urgentOnly) qb.andWhere(`${feed}.isUrgent = true`);
  if (feed === 'a' && status === 'Closed') {
    // Include effectively closed requests even before the expiry job runs.
    qb.andWhere(
      "(a.status = 'Closed' OR (a.status = 'Active' AND a.expiresAt <= now()))",
    );
  } else if (status) {
    qb.andWhere(`${feed}.status = :filterStatus`, { filterStatus: status });
    if (feed === 'a' && status === 'Active') qb.andWhere('a.expiresAt > now()');
  }
  if (dateFrom)
    qb.andWhere(
      `${date} >= (CAST(CAST(:dateFrom AS date) AS timestamp) AT TIME ZONE 'Europe/Kyiv')`,
      { dateFrom },
    );
  if (dateTo)
    qb.andWhere(
      `${date} < (CAST(CAST(:dateTo AS date) + 1 AS timestamp) AT TIME ZONE 'Europe/Kyiv')`,
      { dateTo },
    );
  if (q) {
    const vector = feedVector(feed + '.');
    const category = `name || ' ' || coalesce(CAST(:categoryLabels AS jsonb) ->> name, '')`;
    const match = `(${vector}) @@ ${search}`;
    // SRS 3.2.25: category names are searchable and may be renamed.
    qb.andWhere(
      feed === 'a'
        ? match
        : `(${match} OR gathering.categoryId IN (SELECT id FROM categories WHERE to_tsvector('simple', ${normalize(category)}) @@ ${search}))`,
      { keyword: q, categoryLabels },
    );
    if (feed === 'a')
      qb.addSelect(`ts_rank_cd((${vector}), ${search})`, 'relevance');
  }
  return qb;
}
