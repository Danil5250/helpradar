import { Role } from '../../users/enums/role.enum';
import type { StatisticsPeriod } from './profile-statistics.request.dto';

/** Completed activities bucket for one calendar month (Kyiv time). */
export class MonthlyActivityResponseDto {
  /** First day of the month (YYYY-MM-DD, Kyiv time). */
  month: string;
  /** Completed help cases in this month (provided for volunteers, received for persons in need). */
  completedHelp: number;
  /** Gatherings closed by this user in this month. */
  closedGatherings: number;
  /** Total completed activities in this month (completedHelp + closedGatherings). */
  completed: number;
}

/** Volunteer-specific metrics (SRS 3.2.13.3). */
export class VolunteerStatisticsResponseDto {
  responsesSent: number;
  offersCreated: number;
  activeOffers: number;
  helpCompleted: number;
  reviewsReceived: number;
  /** Average rating in the selected period rounded to 0.1, or null when there are no reviews. */
  averageRating: number | null;
}

/** Person-in-need-specific metrics (SRS 3.2.13.3). */
export class PersonInNeedStatisticsResponseDto {
  requestsCreated: number;
  activeRequests: number;
  completedRequests: number;
  /** Completed help received (completed requests + completed direct help offers). */
  helpReceived: number;
  /** Average hours from request creation to the first volunteer response, or null when none. */
  avgFirstResponseHours: number | null;
}

/** Gathering fundraising metrics for the user. */
export class GatheringStatisticsResponseDto {
  created: number;
  active: number;
  closed: number;
  /** UAH from successful card payments and net manual increases per active or closed gathering in the period. */
  fundsRaised: number;
}

/** SRS 3.2.13 Viewing Personal Statistics. */
export class ProfileStatisticsResponseDto {
  period: StatisticsPeriod;
  role: Role;
  /** True when the user has any activity in the selected period (or currently active items). */
  hasPeriodActivity: boolean;
  /** True when the user has any activity on the platform at all (SRS 3.2.13.5). */
  hasAnyActivity: boolean;
  /** Present when role is Volunteer. */
  volunteer: VolunteerStatisticsResponseDto | null;
  /** Present when role is PersonInNeed. */
  personInNeed: PersonInNeedStatisticsResponseDto | null;
  gatherings: GatheringStatisticsResponseDto;
  /** Completed activities per month for the last 12 calendar months (Kyiv time). */
  monthly: MonthlyActivityResponseDto[];
}

/** Compact all-time public statistics shown on a user's public profile (SRS 3.2.15.3). */
export class PublicProfileStatisticsDto {
  /** Completed help cases (provided for volunteers, received for persons in need). */
  helpCompleted: number;
  /** Responses sent (for volunteers) or help requests created (for persons in need). */
  requestsCount: number;
  /** Active and closed gatherings created by this user. */
  gatheringsCount: number;
  /** Total UAH raised (collected + card_collected) across Active and Closed gatherings. */
  fundsRaised: number;
}
