export type NotificationType =
  | 'new_response'
  | 'help_accepted'
  | 'help_declined'
  | 'help_withdrawn'
  | 'help_cancelled'
  | 'help_completed'
  | 'review_received'
  | 'announcement_expiring'
  | 'gathering_expiring'
  | 'moderation_decision'
  | 'complaint_resolved'
  | 'account_status';

export interface NotificationItem {
  id: number;
  type: NotificationType;
  titleUk: string;
  titleEn: string;
  bodyUk: string;
  bodyEn: string;
  link: string | null;
  readAt: string | null;
  createdAt: string;
}

export interface NotificationListResponse {
  items: NotificationItem[];
  page: number;
  pageSize: number;
  hasMore: boolean;
  unreadCount: number;
}
