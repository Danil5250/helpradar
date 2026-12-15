import { Injectable } from '@nestjs/common';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource } from 'typeorm';
import { validationFailed } from '../../common/errors';
import { FIRST_RESPONSE_SQL as firstResponse } from '../help/response-statistics';

/** Time zone of the platform: days and months of the charts are Kyiv days and months. */
const ZONE = 'Europe/Kyiv';
/** Up to this many days the charts show days, longer periods are shown by month. */
export const DAILY_BUCKETS_UP_TO = 62;
const MAX_RANGE_DAYS = 3 * 366;
const DATE = /^\d{4}-\d{2}-\d{2}$/;

export interface DashboardQuery {
  from: string;
  to: string;
  region?: string;
  city?: string;
}

const dayCount = (from: string, to: string) =>
  Math.round(
    (Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) /
      86_400_000,
  ) + 1;

/**
 * SRS 3.2.28 Admin analytics dashboard: KPI widgets and charts for a period (both dates inclusive,
 * Kyiv time) and, optionally, a region and city (taken from the profiles of the users involved).
 */
@Injectable()
export class DashboardService {
  constructor(@InjectDataSource() private readonly dataSource: DataSource) {}

  async dashboard(query: DashboardQuery) {
    this.validate(query);
    const params: unknown[] = [query.from, query.to];
    const start = `(($1::date)::timestamp AT TIME ZONE '${ZONE}')`;
    const end = `((($2::date) + 1)::timestamp AT TIME ZONE '${ZONE}')`;
    let geo: (userColumn: string) => string = () => '';
    if (query.region) {
      params.push(query.region);
      const regionParam = `$${params.length}`;
      let cityFilter = '';
      if (query.city) {
        params.push(query.city);
        cityFilter = ` AND "city" = $${params.length}`;
      }
      geo = (userColumn) =>
        ` AND ${userColumn} IN (SELECT "user_id" FROM "volunteers" WHERE "region" = ${regionParam}${cityFilter}
           UNION SELECT "user_id" FROM "persons_in_need" WHERE "region" = ${regionParam}${cityFilter})`;
    }
    const bucket =
      dayCount(query.from, query.to) <= DAILY_BUCKETS_UP_TO ? 'day' : 'month';
    const local = (column: string) =>
      `date_trunc('${bucket}', ${column} AT TIME ZONE '${ZONE}')`;
    const notBlocked =
      '("u"."blocked_until" IS NULL OR "u"."blocked_until" <= now())';

    const [kpi] = await this.dataSource.query<
      Array<Record<string, string | null>>
    >(
      `SELECT
         (SELECT count(*) FROM "announcements" "a" JOIN "users" "u" ON "u"."id" = "a"."user_id"
          WHERE "a"."type" = 'HelpRequest' AND "a"."status" = 'Active' AND "a"."expires_at" > now() AND ${notBlocked}
          ${geo('"a"."user_id"')}) AS "active_requests",
         (SELECT count(*) FROM "announcements" "a"
          WHERE "a"."type" = 'HelpRequest' AND "a"."created_at" >= ${start} AND "a"."created_at" < ${end}
          ${geo('"a"."user_id"')}) AS "new_requests",
         (SELECT count(*) FROM "volunteers" "v" JOIN "users" "u" ON "u"."id" = "v"."user_id"
          WHERE "u"."deleted_at" IS NULL AND "u"."role" = 'volunteer' ${geo('"v"."user_id"')}) AS "volunteers_total",
         (SELECT count(*) FROM "volunteers" "v" JOIN "users" "u" ON "u"."id" = "v"."user_id"
          WHERE "u"."deleted_at" IS NULL AND "u"."role" = 'volunteer' AND "u"."is_confirmed_email" AND ${notBlocked}
          ${geo('"v"."user_id"')}) AS "volunteers_verified",
         (SELECT count(*) FROM "help_responses" "r"
          WHERE "r"."help_status" = 'Completed' AND "r"."completed_at" >= ${start} AND "r"."completed_at" < ${end}
          ${geo('"r"."requester_id"')}) AS "completed",
         (SELECT coalesce(sum("g"."collected" + "g"."card_collected"), 0) FROM "gatherings" "g"
          WHERE "g"."status" <> 'Deleted' AND "g"."created_at" >= ${start} AND "g"."created_at" < ${end}
          ${geo('"g"."user_id"')}) AS "funds_raised",
         (SELECT avg(extract(epoch FROM ${firstResponse} - "a"."created_at")) / 3600 FROM "announcements" "a"
          WHERE "a"."type" = 'HelpRequest' AND "a"."created_at" >= ${start} AND "a"."created_at" < ${end}
          AND ${firstResponse} IS NOT NULL ${geo('"a"."user_id"')}) AS "avg_response_hours"`,
      params,
    );

    const series = await this.dataSource.query<Array<Record<string, any>>>(
      `WITH "b" AS (
         SELECT generate_series(
           date_trunc('${bucket}', ${start} AT TIME ZONE '${ZONE}'),
           date_trunc('${bucket}', (${end} - interval '1 second') AT TIME ZONE '${ZONE}'),
           interval '1 ${bucket}'
         ) AS "d"
       )
       SELECT to_char("b"."d", 'YYYY-MM-DD') AS "bucket",
         (SELECT count(*) FROM "announcements" "a"
          WHERE "a"."type" = 'HelpRequest' AND ${local('"a"."created_at"')} = "b"."d" ${geo('"a"."user_id"')}) AS "requests",
         (SELECT count(*) FROM "help_responses" "r"
          WHERE "r"."help_status" = 'Completed' AND ${local('"r"."completed_at"')} = "b"."d" ${geo('"r"."requester_id"')}) AS "completed",
         (SELECT avg(extract(epoch FROM ${firstResponse} - "a"."created_at")) / 3600 FROM "announcements" "a"
          WHERE "a"."type" = 'HelpRequest' AND ${local('"a"."created_at"')} = "b"."d"
          AND ${firstResponse} IS NOT NULL ${geo('"a"."user_id"')}) AS "response_hours"
       FROM "b" ORDER BY "b"."d"`,
      params,
    );

    const categories = await this.dataSource.query<Array<Record<string, any>>>(
      `SELECT "c"."id", "c"."name", "c"."name_uk", count("a"."id") AS "total",
              count("a"."id") FILTER (WHERE "a"."type" = 'HelpRequest') AS "requests"
       FROM "categories" "c"
       LEFT JOIN "announcements" "a" ON "a"."category_id" = "c"."id" AND "a"."status" <> 'Deleted'
         AND "a"."created_at" >= ${start} AND "a"."created_at" < ${end} ${geo('"a"."user_id"')}
       GROUP BY "c"."id", "c"."name", "c"."name_uk"
       ORDER BY "total" DESC, "c"."id" ASC`,
      params,
    );

    const hours = (value: unknown) =>
      value === null || value === undefined
        ? null
        : Math.round(Number(value) * 10) / 10;
    return {
      period: { from: query.from, to: query.to, bucket },
      kpi: {
        activeRequests: Number(kpi.active_requests),
        newRequests: Number(kpi.new_requests),
        volunteersTotal: Number(kpi.volunteers_total),
        volunteersVerified: Number(kpi.volunteers_verified),
        completedCases: Number(kpi.completed),
        fundsRaised: Number(kpi.funds_raised),
        avgResponseHours: hours(kpi.avg_response_hours),
      },
      trend: series.map((row) => ({
        bucket: row.bucket as string,
        requests: Number(row.requests),
        completed: Number(row.completed),
        responseHours: hours(row.response_hours),
      })),
      categories: categories.map((row) => ({
        id: row.id as number,
        name: row.name as string,
        nameUk: row.name_uk as string,
        total: Number(row.total),
        requests: Number(row.requests),
      })),
    };
  }

  /** Regions and cities that appear in the profiles: the options of the location filter. */
  async regions(): Promise<Array<{ region: string; cities: string[] }>> {
    const rows = await this.dataSource.query<
      Array<{ region: string; city: string | null }>
    >(
      `SELECT DISTINCT "region", "city" FROM (
         SELECT "region", "city" FROM "volunteers" UNION SELECT "region", "city" FROM "persons_in_need"
       ) "p" WHERE coalesce("region", '') <> '' ORDER BY "region", "city"`,
    );
    const byRegion = new Map<string, Set<string>>();
    for (const { region, city } of rows) {
      const cities = byRegion.get(region) ?? new Set<string>();
      if (city) cities.add(city);
      byRegion.set(region, cities);
    }
    return [...byRegion].map(([region, cities]) => ({
      region,
      cities: [...cities],
    }));
  }

  private validate(query: DashboardQuery): void {
    const invalid = (message: string) =>
      validationFailed({ period: { code: 'PERIOD_INVALID', message } });
    if (
      !DATE.test(query.from) ||
      !DATE.test(query.to) ||
      Number.isNaN(Date.parse(query.from)) ||
      Number.isNaN(Date.parse(query.to))
    )
      throw invalid('Choose the start and end dates.');
    if (query.from > query.to)
      throw invalid('The start date must be before the end date.');
    if (dayCount(query.from, query.to) > MAX_RANGE_DAYS)
      throw invalid('Choose a period of at most three years.');
    if (query.city && !query.region)
      throw invalid('Choose a region for the city.');
  }
}
