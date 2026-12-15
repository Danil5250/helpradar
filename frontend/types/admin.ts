import type { UserRole } from '~/composables/useAuth';

export type ComplaintReason = 'Spam' | 'Fraud' | 'OffensiveContent' | 'PersonalDataViolation' | 'Other';
export const COMPLAINT_REASONS: ComplaintReason[] = ['Spam', 'Fraud', 'OffensiveContent', 'PersonalDataViolation', 'Other'];
export type ComplaintStatus = 'Pending' | 'InReview' | 'Resolved' | 'Rejected';
export type ModeratedType = 'Announcement' | 'Gathering' | 'User' | 'Comment' | 'Message';
export const MODERATED_TYPES: ModeratedType[] = ['Announcement', 'Gathering', 'User', 'Comment', 'Message'];
export type ModerationDecision = 'approve' | 'hide' | 'delete' | 'request_changes' | 'restore';
/** SRS 3.2.21.3 step 4: these decisions need a reason. */
export const REASON_REQUIRED: ModerationDecision[] = ['hide', 'delete', 'request_changes'];

export interface TwoFactorStatus {
  enabled: boolean;
  verified: boolean;
  lockedUntil: string | null;
}

export interface TargetSummary {
  type: ModeratedType;
  id: number;
  ownerId: number | null;
  ownerName: string | null;
  label: string;
  status: string;
  available: boolean;
  path: string | null;
}

export interface TargetDetails extends TargetSummary {
  text: string;
  facts: Array<{ key: string; value: string; valueUk?: string }>;
  photos: string[];
  isFlagged: boolean;
  moderationNote: string | null;
  createdAt: string | null;
}

export interface ModerationLock {
  adminId: number;
  adminName: string;
  lockedUntil: string;
  mine: boolean;
}

export interface QueueItem {
  targetType: ModeratedType;
  targetId: number;
  complaints: number;
  reasons: ComplaintReason[];
  flagged: boolean;
  lastActivityAt: string;
  target: TargetSummary | null;
  lock: ModerationLock | null;
}

export interface Page<T> {
  items: T[];
  total: number;
  page: number;
  pageSize: number;
}

export interface ComplaintView {
  id: number;
  reason: ComplaintReason;
  comment: string;
  status: ComplaintStatus;
  decision: string | null;
  reporterId: number;
  reporterName: string;
  reviewerName: string | null;
  createdAt: string;
  resolvedAt: string | null;
}

export interface ModerationItem {
  target: TargetDetails;
  complaints: ComplaintView[];
  allowedDecisions: ModerationDecision[];
  lock: ModerationLock | null;
}

export type UserStatus = 'Active' | 'Unverified' | 'Blocked' | 'Deleted';
export type UserStatusFilter = 'active' | 'unverified' | 'blocked' | 'deleted';
export type GatheringStatusFilter = 'Active' | 'Closed' | 'Hidden' | 'Deleted';
export type BlockDuration = '1' | '7' | '30' | 'permanent';

export interface AdminGathering {
  id: number;
  title: string;
  status: string;
  goal: number;
  collected: number;
  isUrgent: boolean;
  flagged: boolean;
  moderationNote: string | null;
  createdAt: string;
  expiresAt: string;
  authorId: number;
  authorName: string;
  complaints: number;
}

export interface AdminUser {
  id: number;
  name: string;
  email: string;
  role: UserRole;
  status: UserStatus;
  registeredAt: string;
  rating: number | null;
  complaintsCount: number;
  blockedUntil: string | null;
  blockedPermanently: boolean;
  blockReason: string | null;
}

export interface AdminUserCard {
  user: AdminUser & {
    phoneNumber: string | null;
    city: string | null;
    region: string | null;
    avatarUrl: string;
    twoFactorEnabled: boolean;
    complaintsFiled: number;
  };
  announcements: Array<{ id: number; title: string; type: string; status: string; createdAt: string }>;
  gatherings: Array<{ id: number; title: string; status: string; createdAt: string }>;
  complaints: Array<{
    id: number;
    reason: ComplaintReason;
    comment: string;
    targetType: ModeratedType;
    targetId: number;
    status: ComplaintStatus;
    decision: string | null;
    reporterName: string;
    createdAt: string;
  }>;
}

/** Ukrainian and English names of a help category (SRS 3.2.23). */
export interface CategoryNames {
  nameUk: string;
  name: string;
}

export interface AdminCategory {
  id: number;
  name: string;
  nameUk: string;
  announcements: number;
  gatherings: number;
}

export interface AuditEntry {
  id: number;
  adminId: number;
  adminName: string;
  action: string;
  targetType: string;
  targetId: number | null;
  targetLabel: string | null;
  reason: string | null;
  details: Record<string, string | number | boolean | null>;
  createdAt: string;
}

export interface Dashboard {
  period: { from: string; to: string; bucket: 'day' | 'month' };
  kpi: {
    activeRequests: number;
    newRequests: number;
    volunteersTotal: number;
    volunteersVerified: number;
    completedCases: number;
    fundsRaised: number;
    avgResponseHours: number | null;
  };
  trend: Array<{ bucket: string; requests: number; completed: number; responseHours: number | null }>;
  categories: Array<{ id: number; name: string; nameUk: string; total: number; requests: number }>;
  pendingModeration: number;
}
