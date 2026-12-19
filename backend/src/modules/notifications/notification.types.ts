export const NOTIFICATION_TYPES = [
  'new_response',
  'help_accepted',
  'help_declined',
  'help_withdrawn',
  'help_cancelled',
  'help_completed',
  'review_received',
  'announcement_expiring',
  'gathering_expiring',
  'moderation_decision',
  'complaint_resolved',
  'account_status',
] as const;

export type NotificationType = (typeof NOTIFICATION_TYPES)[number];
