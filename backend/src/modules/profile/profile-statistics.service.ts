import { Injectable } from '@nestjs/common';
import { InjectDataSource, InjectRepository } from '@nestjs/typeorm';
import { DataSource, Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import { FIRST_RESPONSE_SQL } from '../help/response-statistics';
import { User } from '../users/entities/user.entity';
import { Role } from '../users/enums/role.enum';
import { StatisticsPeriod } from './dto/profile-statistics.request.dto';
import {
  GatheringStatisticsResponseDto,
  MonthlyActivityResponseDto,
  PersonInNeedStatisticsResponseDto,
  ProfileStatisticsResponseDto,
  PublicProfileStatisticsDto,
  VolunteerStatisticsResponseDto,
} from './dto/profile-statistics.response.dto';

/** Time zone of the platform: monthly activity buckets use Kyiv calendar months. */
const ZONE = 'Europe/Kyiv';

const periodSince = (period: StatisticsPeriod): string | null => {
  if (period === '30d') return `(now() - interval '30 days')`;
  if (period === '12m')
    return `((date_trunc('month', now() AT TIME ZONE '${ZONE}') - interval '11 months') AT TIME ZONE '${ZONE}')`;
  return null;
};

const sinceFilter = (column: string, since: string | null): string =>
  since ? ` AND ${column} >= ${since}` : '';

const monthOf = (column: string): string =>
  `date_trunc('month', ${column} AT TIME ZONE '${ZONE}')`;

const roundTo = (value: unknown, decimals: number): number | null => {
  if (value === null || value === undefined) return null;
  const num = Number(value);
  if (!Number.isFinite(num)) return null;
  const factor = 10 ** decimals;
  return Math.round(num * factor) / factor;
};

const emptyGatherings = (): GatheringStatisticsResponseDto => ({
  created: 0,
  active: 0,
  closed: 0,
  fundsRaised: 0,
});

const toGatherings = (
  row: Record<string, unknown>,
): GatheringStatisticsResponseDto => ({
  created: Number(row.gatherings_created ?? 0),
  active: Number(row.gatherings_active ?? 0),
  closed: Number(row.gatherings_closed ?? 0),
  fundsRaised: Number(row.funds_raised ?? 0),
});

const toMonthly = (
  rows: Array<Record<string, unknown>>,
): MonthlyActivityResponseDto[] =>
  rows.map((row) => {
    const completedHelp = Number(row.completed_help ?? 0);
    const closedGatherings = Number(row.closed_gatherings ?? 0);
    return {
      month: String(row.month),
      completedHelp,
      closedGatherings,
      completed: completedHelp + closedGatherings,
    };
  });

const last12EmptyMonths = (): MonthlyActivityResponseDto[] => {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: ZONE,
    year: 'numeric',
    month: '2-digit',
  }).formatToParts(new Date());
  const year = Number(parts.find((part) => part.type === 'year')?.value);
  const month = Number(parts.find((part) => part.type === 'month')?.value);
  const result: MonthlyActivityResponseDto[] = [];
  for (let offset = 11; offset >= 0; offset -= 1) {
    const d = new Date(Date.UTC(year, month - 1 - offset, 1));
    const bucket = `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, '0')}-01`;
    result.push({
      month: bucket,
      completedHelp: 0,
      closedGatherings: 0,
      completed: 0,
    });
  }
  return result;
};

/**
 * SRS 3.2.13 Viewing Personal Statistics & SRS 3.2.15 public profile statistics summary.
 */
@Injectable()
export class ProfileStatisticsService {
  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    @InjectRepository(User) private readonly users: Repository<User>,
  ) {}

  async getPersonal(
    userId: number,
    period: StatisticsPeriod = 'all',
  ): Promise<ProfileStatisticsResponseDto> {
    const user = await this.users.findOne({
      where: { id: userId },
      relations: { volunteer: true, personInNeed: true },
    });
    if (!user) throw new AppException('USER_NOT_FOUND');

    const since = periodSince(period);

    if (user.role === Role.Volunteer && user.volunteer) {
      return this.volunteerStats(user.id, user.volunteer.id, period, since);
    }
    if (user.role === Role.PersonInNeed) {
      return this.personInNeedStats(user.id, period, since);
    }
    return {
      period,
      role: user.role,
      hasPeriodActivity: false,
      hasAnyActivity: false,
      volunteer: null,
      personInNeed: null,
      gatherings: emptyGatherings(),
      monthly: last12EmptyMonths(),
    };
  }

  /** All-time public summary shown on a user's public profile (SRS 3.2.15.3). */
  async getPublicSummary(user: User): Promise<PublicProfileStatisticsDto> {
    if (user.role === Role.Volunteer && user.volunteer) {
      const [row] = await this.dataSource.query<Array<Record<string, unknown>>>(
        `SELECT
           (
             (SELECT count(*) FROM "announcements" "a"
              WHERE "a"."type" = 'HelpRequest' AND "a"."status" = 'Completed'
                AND "a"."volunteer_who_complete_id" = $2)
             +
             (SELECT count(*) FROM "help_responses" "r"
              WHERE "r"."announcement_id" IS NULL AND "r"."volunteer_id" = $2
                AND "r"."status" = 'Accepted' AND "r"."help_status" = 'Completed')
           ) AS "help_completed",
           (SELECT count(*) FROM "volunteer_response_events" "r"
            WHERE "r"."volunteer_id" = $2) AS "requests_count",
           (SELECT count(*) FROM "gatherings" "g"
            WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed')) AS "gatherings_count",
           (SELECT COALESCE(SUM("g"."collected" + "g"."card_collected"), 0) FROM "gatherings" "g"
            WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed')) AS "funds_raised"`,
        [user.id, user.volunteer.id],
      );
      return {
        helpCompleted: Number(row?.help_completed ?? 0),
        requestsCount: Number(row?.requests_count ?? 0),
        gatheringsCount: Number(row?.gatherings_count ?? 0),
        fundsRaised: Number(row?.funds_raised ?? 0),
      };
    }

    if (user.role === Role.PersonInNeed) {
      const [row] = await this.dataSource.query<Array<Record<string, unknown>>>(
        `SELECT
           (
             (SELECT count(*) FROM "announcements" "a"
              WHERE "a"."type" = 'HelpRequest' AND "a"."user_id" = $1 AND "a"."status" = 'Completed')
             +
             (SELECT count(*) FROM "help_responses" "r"
              WHERE "r"."announcement_id" IS NULL AND "r"."requester_id" = $1
                AND "r"."status" = 'Accepted' AND "r"."help_status" = 'Completed')
           ) AS "help_completed",
           (SELECT count(*) FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpRequest' AND "a"."status" <> 'Deleted') AS "requests_count",
           (SELECT count(*) FROM "gatherings" "g"
            WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed')) AS "gatherings_count",
           (SELECT COALESCE(SUM("g"."collected" + "g"."card_collected"), 0) FROM "gatherings" "g"
            WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed')) AS "funds_raised"`,
        [user.id],
      );
      return {
        helpCompleted: Number(row?.help_completed ?? 0),
        requestsCount: Number(row?.requests_count ?? 0),
        gatheringsCount: Number(row?.gatherings_count ?? 0),
        fundsRaised: Number(row?.funds_raised ?? 0),
      };
    }

    return {
      helpCompleted: 0,
      requestsCount: 0,
      gatheringsCount: 0,
      fundsRaised: 0,
    };
  }

  private async volunteerStats(
    userId: number,
    volunteerId: number,
    period: StatisticsPeriod,
    since: string | null,
  ): Promise<ProfileStatisticsResponseDto> {
    const [[kpi], monthlyRows] = await Promise.all([
      this.dataSource.query<Array<Record<string, unknown>>>(
        `SELECT
           (SELECT count(*) FROM "volunteer_response_events" "r"
            WHERE "r"."volunteer_id" = $2
              ${sinceFilter('"r"."sent_at"', since)}) AS "responses_sent",
           (SELECT count(*) FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpOffer' AND "a"."status" <> 'Deleted'
              ${sinceFilter('"a"."created_at"', since)}) AS "offers_created",
           (SELECT count(*) FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpOffer'
              AND "a"."status" = 'Active' AND "a"."expires_at" > now()) AS "active_offers",
           (
             (SELECT count(*) FROM "announcements" "a"
              WHERE "a"."type" = 'HelpRequest' AND "a"."status" = 'Completed'
                AND "a"."volunteer_who_complete_id" = $2
                ${sinceFilter('COALESCE("a"."completed_at", "a"."created_at")', since)})
             +
             (SELECT count(*) FROM "help_responses" "r"
              WHERE "r"."announcement_id" IS NULL AND "r"."volunteer_id" = $2
                AND "r"."status" = 'Accepted' AND "r"."help_status" = 'Completed'
                ${sinceFilter('COALESCE("r"."completed_at", "r"."date_created")', since)})
           ) AS "help_completed",
           (SELECT count(*) FROM "comments" "c"
            WHERE "c"."volunteer_id" = $2 AND "c"."hidden_at" IS NULL
              ${sinceFilter('"c"."date_created"', since)}) AS "reviews_received",
           (SELECT ROUND(AVG("c"."rating"), 1) FROM "comments" "c"
            WHERE "c"."volunteer_id" = $2 AND "c"."hidden_at" IS NULL
              ${sinceFilter('"c"."date_created"', since)}) AS "average_rating",
           ${this.gatheringSelects(since)},
           (
             EXISTS (SELECT 1 FROM "help_responses" "r" WHERE "r"."volunteer_id" = $2)
             OR EXISTS (SELECT 1 FROM "announcements" "a" WHERE "a"."user_id" = $1 AND "a"."status" <> 'Deleted')
             OR EXISTS (SELECT 1 FROM "announcements" "a" WHERE "a"."status" = 'Completed' AND "a"."volunteer_who_complete_id" = $2)
             OR EXISTS (SELECT 1 FROM "comments" "c" WHERE "c"."volunteer_id" = $2 AND "c"."hidden_at" IS NULL)
             OR EXISTS (SELECT 1 FROM "gatherings" "g" WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed'))
           ) AS "has_any_activity"`,
        [userId, volunteerId],
      ),
      this.dataSource.query<Array<Record<string, unknown>>>(
        `WITH "months" AS (
           SELECT generate_series(
             date_trunc('month', now() AT TIME ZONE '${ZONE}') - interval '11 months',
             date_trunc('month', now() AT TIME ZONE '${ZONE}'),
             interval '1 month'
           ) AS "m"
         )
         SELECT to_char("months"."m", 'YYYY-MM-DD') AS "month",
           (
             (SELECT count(*) FROM "announcements" "a"
              WHERE "a"."type" = 'HelpRequest' AND "a"."status" = 'Completed'
                AND "a"."volunteer_who_complete_id" = $2
                AND ${monthOf('COALESCE("a"."completed_at", "a"."created_at")')} = "months"."m")
             +
             (SELECT count(*) FROM "help_responses" "r"
              WHERE "r"."announcement_id" IS NULL AND "r"."volunteer_id" = $2
                AND "r"."status" = 'Accepted' AND "r"."help_status" = 'Completed'
                AND ${monthOf('COALESCE("r"."completed_at", "r"."date_created")')} = "months"."m")
           ) AS "completed_help",
           (SELECT count(*) FROM "gatherings" "g"
            WHERE "g"."user_id" = $1 AND "g"."status" = 'Closed'
              AND ${monthOf('COALESCE("g"."closed_at", "g"."created_at")')} = "months"."m") AS "closed_gatherings"
         FROM "months" ORDER BY "months"."m" ASC`,
        [userId, volunteerId],
      ),
    ]);

    const row = kpi ?? {};
    const volunteer: VolunteerStatisticsResponseDto = {
      responsesSent: Number(row.responses_sent ?? 0),
      offersCreated: Number(row.offers_created ?? 0),
      activeOffers: Number(row.active_offers ?? 0),
      helpCompleted: Number(row.help_completed ?? 0),
      reviewsReceived: Number(row.reviews_received ?? 0),
      averageRating: roundTo(row.average_rating, 1),
    };
    const gatherings = toGatherings(row);
    const monthly = toMonthly(monthlyRows);
    const hasPeriodActivity =
      volunteer.responsesSent > 0 ||
      volunteer.offersCreated > 0 ||
      volunteer.activeOffers > 0 ||
      volunteer.helpCompleted > 0 ||
      volunteer.reviewsReceived > 0 ||
      gatherings.created > 0 ||
      gatherings.active > 0 ||
      gatherings.closed > 0 ||
      gatherings.fundsRaised > 0;
    const hasAnyActivity =
      Boolean(row.has_any_activity) ||
      hasPeriodActivity ||
      monthly.some((item) => item.completed > 0);

    return {
      period,
      role: Role.Volunteer,
      hasPeriodActivity,
      hasAnyActivity,
      volunteer,
      personInNeed: null,
      gatherings,
      monthly,
    };
  }

  private async personInNeedStats(
    userId: number,
    period: StatisticsPeriod,
    since: string | null,
  ): Promise<ProfileStatisticsResponseDto> {
    const [[kpi], monthlyRows] = await Promise.all([
      this.dataSource.query<Array<Record<string, unknown>>>(
        `SELECT
           (SELECT count(*) FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpRequest' AND "a"."status" <> 'Deleted'
              ${sinceFilter('"a"."created_at"', since)}) AS "requests_created",
           (SELECT count(*) FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpRequest'
              AND "a"."status" = 'Active' AND "a"."expires_at" > now()) AS "active_requests",
           (SELECT count(*) FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpRequest' AND "a"."status" = 'Completed'
              ${sinceFilter('COALESCE("a"."completed_at", "a"."created_at")', since)}) AS "completed_requests",
           (SELECT count(*) FROM "help_responses" "r"
            WHERE "r"."announcement_id" IS NULL AND "r"."requester_id" = $1
              AND "r"."status" = 'Accepted' AND "r"."help_status" = 'Completed'
              ${sinceFilter('COALESCE("r"."completed_at", "r"."date_created")', since)}) AS "direct_help_received",
           (SELECT AVG(GREATEST(0, EXTRACT(EPOCH FROM ${FIRST_RESPONSE_SQL} - "a"."created_at"))) / 3600
            FROM "announcements" "a"
            WHERE "a"."user_id" = $1 AND "a"."type" = 'HelpRequest' AND "a"."status" <> 'Deleted'
              ${sinceFilter('"a"."created_at"', since)}
              AND ${FIRST_RESPONSE_SQL} IS NOT NULL) AS "avg_first_response_hours",
           ${this.gatheringSelects(since)},
           (
             EXISTS (SELECT 1 FROM "announcements" "a" WHERE "a"."user_id" = $1 AND "a"."status" <> 'Deleted')
             OR EXISTS (SELECT 1 FROM "help_responses" "r" WHERE "r"."requester_id" = $1)
             OR EXISTS (SELECT 1 FROM "gatherings" "g" WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed'))
           ) AS "has_any_activity"`,
        [userId],
      ),
      this.dataSource.query<Array<Record<string, unknown>>>(
        `WITH "months" AS (
           SELECT generate_series(
             date_trunc('month', now() AT TIME ZONE '${ZONE}') - interval '11 months',
             date_trunc('month', now() AT TIME ZONE '${ZONE}'),
             interval '1 month'
           ) AS "m"
         )
         SELECT to_char("months"."m", 'YYYY-MM-DD') AS "month",
           (
             (SELECT count(*) FROM "announcements" "a"
              WHERE "a"."type" = 'HelpRequest' AND "a"."user_id" = $1
                AND "a"."status" = 'Completed'
                AND ${monthOf('COALESCE("a"."completed_at", "a"."created_at")')} = "months"."m")
             +
             (SELECT count(*) FROM "help_responses" "r"
              WHERE "r"."announcement_id" IS NULL AND "r"."requester_id" = $1
                AND "r"."status" = 'Accepted' AND "r"."help_status" = 'Completed'
                AND ${monthOf('COALESCE("r"."completed_at", "r"."date_created")')} = "months"."m")
           ) AS "completed_help",
           (SELECT count(*) FROM "gatherings" "g"
            WHERE "g"."user_id" = $1 AND "g"."status" = 'Closed'
              AND ${monthOf('COALESCE("g"."closed_at", "g"."created_at")')} = "months"."m") AS "closed_gatherings"
         FROM "months" ORDER BY "months"."m" ASC`,
        [userId],
      ),
    ]);

    const row = kpi ?? {};
    const completedRequests = Number(row.completed_requests ?? 0);
    const directHelpReceived = Number(row.direct_help_received ?? 0);
    const personInNeed: PersonInNeedStatisticsResponseDto = {
      requestsCreated: Number(row.requests_created ?? 0),
      activeRequests: Number(row.active_requests ?? 0),
      completedRequests,
      helpReceived: completedRequests + directHelpReceived,
      avgFirstResponseHours: roundTo(row.avg_first_response_hours, 2),
    };
    const gatherings = toGatherings(row);
    const monthly = toMonthly(monthlyRows);
    const hasPeriodActivity =
      personInNeed.requestsCreated > 0 ||
      personInNeed.activeRequests > 0 ||
      personInNeed.completedRequests > 0 ||
      personInNeed.helpReceived > 0 ||
      gatherings.created > 0 ||
      gatherings.active > 0 ||
      gatherings.closed > 0 ||
      gatherings.fundsRaised > 0;
    const hasAnyActivity =
      Boolean(row.has_any_activity) ||
      hasPeriodActivity ||
      monthly.some((item) => item.completed > 0);

    return {
      period,
      role: Role.PersonInNeed,
      hasPeriodActivity,
      hasAnyActivity,
      volunteer: null,
      personInNeed,
      gatherings,
      monthly,
    };
  }

  private gatheringSelects(since: string | null): string {
    // The opening manual balance belongs to publication. For older gatherings
    // count only the net increase since the cutoff, separately from paid invoices.
    const funds = since
      ? `(CASE WHEN "g"."created_at" >= ${since} THEN "g"."collected"
               ELSE GREATEST(0, (SELECT SUM("b"."delta") FROM "gathering_balance_changes" "b"
                                 WHERE "b"."gathering_id" = "g"."id" AND "b"."changed_at" >= ${since}))
          END)
          + COALESCE((SELECT SUM("d"."amount") FROM "gathering_donations" "d"
                      WHERE "d"."gathering_id" = "g"."id" AND "d"."status" = 'success'
                        AND "d"."paid_at" >= ${since}), 0)`
      : '"g"."collected" + "g"."card_collected"';
    return `(SELECT count(*) FROM "gatherings" "g"
             WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed')
               ${sinceFilter('"g"."created_at"', since)}) AS "gatherings_created",
            (SELECT count(*) FROM "gatherings" "g"
             WHERE "g"."user_id" = $1 AND "g"."status" = 'Active'
               AND "g"."expires_at" > now()) AS "gatherings_active",
            (SELECT count(*) FROM "gatherings" "g"
             WHERE "g"."user_id" = $1 AND "g"."status" = 'Closed'
               ${sinceFilter('COALESCE("g"."closed_at", "g"."created_at")', since)}) AS "gatherings_closed",
            (SELECT COALESCE(SUM(${funds}), 0) FROM "gatherings" "g"
             WHERE "g"."user_id" = $1 AND "g"."status" IN ('Active', 'Closed')) AS "funds_raised"`;
  }
}
