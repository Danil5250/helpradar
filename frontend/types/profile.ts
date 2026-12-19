import type { DefaultSearchRadiusKm } from '~/types/announcement';
import type { UserRole } from '~/composables/useAuth';

export type SupportType = 'psychological' | 'humanitarian' | 'informational' | 'material';
export const SUPPORT_TYPES: SupportType[] = ['psychological', 'humanitarian', 'informational', 'material'];

export interface Profile {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  pendingEmail: string | null;
  role: UserRole;
  phoneNumber: string | null;
  avatarUrl: string;
  city: string | null;
  region: string | null;
  street: string | null;
  aboutMe: string;
  supports: SupportType[];
  rating: number | null;
  reviewsCount: number;
  deletionRequestedAt: string | null;
  emailNotificationsEnabled: boolean;
  preferredLanguage: 'uk' | 'en';
  showPhoneToConfirmedPartner: boolean;
  defaultSearchRadiusKm: DefaultSearchRadiusKm;
  createdAt: string;
}

export interface ProfilePayload {
  firstName?: string;
  lastName?: string;
  city?: string;
  region?: string;
  street?: string;
  phoneNumber?: string;
  aboutMe?: string;
  supports?: SupportType[];
  email?: string;
  locale?: string;
  emailNotificationsEnabled?: boolean;
  preferredLanguage?: 'uk' | 'en';
  showPhoneToConfirmedPartner?: boolean;
  defaultSearchRadiusKm?: DefaultSearchRadiusKm;
}

export interface ProfileUpdated {
  code: string;
  message: string;
  profile: Profile;
  emailChange: { code: 'CHECK_EMAIL' | 'EMAIL_QUEUED'; message: string; emailQueued: boolean } | null;
}

export interface PublicProfileStatistics {
  helpCompleted: number;
  requestsCount: number;
  gatheringsCount: number;
  fundsRaised: number;
}

export interface PublicProfile {
  id: number;
  name: string;
  phoneNumber: string | null;
  phoneHidden: boolean;
  avatarUrl: string;
  city: string | null;
  role: UserRole;
  rating: number | null;
  reviewsCount: number;
  statistics: PublicProfileStatistics;
  registeredAt: string;
}

export type StatisticsPeriod = '30d' | '12m' | 'all';
export const STATISTICS_PERIODS: readonly StatisticsPeriod[] = ['30d', '12m', 'all'];

export interface MonthlyActivity {
  month: string;
  completedHelp: number;
  closedGatherings: number;
  completed: number;
}

export interface VolunteerStatistics {
  responsesSent: number;
  offersCreated: number;
  activeOffers: number;
  helpCompleted: number;
  reviewsReceived: number;
  averageRating: number | null;
}

export interface PersonInNeedStatistics {
  requestsCreated: number;
  activeRequests: number;
  completedRequests: number;
  helpReceived: number;
  avgFirstResponseHours: number | null;
}

export interface GatheringStatistics {
  created: number;
  active: number;
  closed: number;
  fundsRaised: number;
}

export interface ProfileStatistics {
  period: StatisticsPeriod;
  role: UserRole;
  hasPeriodActivity: boolean;
  hasAnyActivity: boolean;
  volunteer: VolunteerStatistics | null;
  personInNeed: PersonInNeedStatistics | null;
  gatherings: GatheringStatistics;
  monthly: MonthlyActivity[];
}

export interface Review {
  id: number;
  rating: number;
  description: string;
  dateCreated: string;
  announcementId: number;
  author: { id: number; name: string; avatarUrl: string };
}

export type ReviewSort = 'newest' | 'rating';

export interface ReviewPage {
  items: Review[];
  page: number;
  pageSize: number;
  hasMore: boolean;
}

export interface ReviewPayload {
  rating: number;
  description?: string;
}

export interface AccountDeletionHolds {
  activeAssignments: number;
  openComplaints: number;
}

export interface AccountDeletionStatus {
  deletionRequestedAt: string | null;
  holds: AccountDeletionHolds;
  blockedByLastAdmin: boolean;
}

export interface DeleteAccountResult {
  status: 'deleted' | 'on_hold';
  code: 'ACCOUNT_DELETED' | 'ACCOUNT_DELETION_ON_HOLD';
  message: string;
  deletionRequestedAt: string | null;
  holds: AccountDeletionHolds;
}
