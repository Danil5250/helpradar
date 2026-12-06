/** SRS 3.4.12 Complaint class: reasons, objects and the review lifecycle. */
export enum ComplaintReason {
  Spam = 'Spam',
  Fraud = 'Fraud',
  OffensiveContent = 'OffensiveContent',
  PersonalDataViolation = 'PersonalDataViolation',
  Other = 'Other',
}

/**
 * Objects a complaint can point at. `Message` is part of the data model, but chat messages live in
 * the external chat service, so the web client does not offer it yet.
 */
export enum ComplaintTargetType {
  Announcement = 'Announcement',
  User = 'User',
  Message = 'Message',
  Gathering = 'Gathering',
  Comment = 'Comment',
}

/** Objects that users can report from the web client. */
export const REPORTABLE_TARGETS = [
  ComplaintTargetType.Announcement,
  ComplaintTargetType.Gathering,
  ComplaintTargetType.User,
  ComplaintTargetType.Comment,
] as const;

export type ReportableTarget = (typeof REPORTABLE_TARGETS)[number];

export enum ComplaintStatus {
  Pending = 'Pending',
  InReview = 'InReview',
  Resolved = 'Resolved',
  Rejected = 'Rejected',
}

export const OPEN_COMPLAINT_STATUSES = [
  ComplaintStatus.Pending,
  ComplaintStatus.InReview,
];
