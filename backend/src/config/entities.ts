import { AnnouncementPhoto } from '../modules/announcement/entities/announcement-photo.entity';
import { Announcement } from '../modules/announcement/entities/announcement.entity';
import { EmailVerificationToken } from '../modules/auth/entities/email-verification-token.entity';
import { PasswordResetToken } from '../modules/auth/entities/password-reset-token.entity';
import { LoginAttempt } from '../modules/auth/entities/login-attempt.entity';
import { UserSession } from '../modules/auth/entities/user-session.entity';
import { Category } from '../modules/categories/category.entity';
import { Comment } from '../modules/comments/entities/comment.entity';
import { EmailOutbox } from '../modules/email/entities/email-outbox.entity';
import { PersonInNeed } from '../modules/users/entities/person-in-need.entity';
import { User } from '../modules/users/entities/user.entity';
import { Volunteer } from '../modules/users/entities/volunteer.entity';
import { GatheringPhoto } from '../modules/gatherings/entities/gathering-photo.entity';
import { GatheringBalanceChange } from '../modules/gatherings/entities/gathering-balance-change.entity';
import { Gathering } from '../modules/gatherings/entities/gathering.entity';
import { GatheringDonation } from '../modules/payments/entities/gathering-donation.entity';
import { ChatBlock } from '../modules/chat/entities/chat-block.entity';
import { ChatDialog } from '../modules/chat/entities/chat-dialog.entity';
import { HelpResponse } from '../modules/help/entities/help-response.entity';
import { VolunteerResponseEvent } from '../modules/help/entities/volunteer-response-event.entity';
import { AnnouncementShare } from '../modules/sharing/entities/announcement-share.entity';
import { Complaint } from '../modules/complaints/entities/complaint.entity';
import { ReportedMessage } from '../modules/complaints/entities/reported-message.entity';
import { AdminAuditLog } from '../modules/admin/entities/admin-audit-log.entity';
import { ModerationLock } from '../modules/admin/entities/moderation-lock.entity';
import { Notification } from '../modules/notifications/entities/notification.entity';

export const ALL_ENTITIES = [
  User,
  PersonInNeed,
  Volunteer,
  Category,
  Announcement,
  AnnouncementPhoto,
  Comment,
  UserSession,
  EmailVerificationToken,
  PasswordResetToken,
  LoginAttempt,
  EmailOutbox,
  HelpResponse,
  VolunteerResponseEvent,
  Gathering,
  GatheringBalanceChange,
  GatheringDonation,
  GatheringPhoto,
  AnnouncementShare,
  ChatDialog,
  ChatBlock,
  Complaint,
  ReportedMessage,
  ModerationLock,
  AdminAuditLog,
  Notification,
];
