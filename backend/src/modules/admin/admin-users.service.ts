import { Inject, Injectable, Logger, Optional } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectDataSource } from '@nestjs/typeorm';
import * as bcrypt from 'bcryptjs';
import { randomBytes } from 'crypto';
import { DataSource, EntityManager, In, Not } from 'typeorm';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import type { AuthUser } from '../auth/auth-user';
import { SessionService } from '../auth/session.service';
import {
  ComplaintStatus,
  ComplaintTargetType,
  OPEN_COMPLAINT_STATUSES,
} from '../complaints/complaint.types';
import { Complaint } from '../complaints/entities/complaint.entity';
import { userStatus } from '../complaints/moderation-targets.service';
import { MailService } from '../email/mail.service';
import {
  accountBlockedEmail,
  accountDeletedEmail,
  accountUnblockedEmail,
} from '../email/mail.templates';
import { NotificationsService } from '../notifications/notifications.service';
import {
  accountStatusTemplate,
  complaintResolvedTemplate,
} from '../notifications/notifications.templates';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { PersonInNeed } from '../users/entities/person-in-need.entity';
import { User } from '../users/entities/user.entity';
import { PERMANENT_BLOCK } from '../users/users.service';
import { Volunteer } from '../users/entities/volunteer.entity';
import { Role } from '../users/enums/role.enum';
import { isBlocked } from '../users/users.service';
import { AuditService } from './audit.service';

export const ADMIN_USERS_PAGE_SIZE = 20;
/** SRS 3.2.22.2: block for 1, 7 or 30 days, or permanently (null). */
export const BLOCK_DAYS = [1, 7, 30] as const;
export type BlockDays = (typeof BLOCK_DAYS)[number] | null;
export { PERMANENT_BLOCK } from '../users/users.service';

export type UserStatusFilter = 'active' | 'unverified' | 'blocked' | 'deleted';

/** Complaints about the user or about anything the user published. */
const COMPLAINTS_AGAINST_SQL = `(
  ("c"."target_type" = 'User' AND "c"."target_id" = "u"."id")
  OR ("c"."target_type" = 'Announcement' AND "c"."target_id" IN (SELECT "id" FROM "announcements" WHERE "user_id" = "u"."id"))
  OR ("c"."target_type" = 'Gathering' AND "c"."target_id" IN (SELECT "id" FROM "gatherings" WHERE "user_id" = "u"."id"))
  OR ("c"."target_type" = 'Comment' AND "c"."target_id" IN (SELECT "id" FROM "comments" WHERE "author_id" = "u"."id"))
)`;

const STATUS_SQL: Record<UserStatusFilter, string> = {
  deleted: '"u"."deleted_at" IS NOT NULL',
  blocked:
    '"u"."deleted_at" IS NULL AND "u"."blocked_until" IS NOT NULL AND "u"."blocked_until" > now()',
  unverified:
    '"u"."deleted_at" IS NULL AND "u"."is_confirmed_email" = false AND ("u"."blocked_until" IS NULL OR "u"."blocked_until" <= now())',
  active:
    '"u"."deleted_at" IS NULL AND "u"."is_confirmed_email" = true AND ("u"."blocked_until" IS NULL OR "u"."blocked_until" <= now())',
};

const hasMailbox = (email: string) => email.includes('@');

/** SRS 3.2.22 User management. Every change is written to the audit log in the same transaction. */
@Injectable()
export class AdminUsersService {
  private readonly logger = new Logger(AdminUsersService.name);

  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly sessions: SessionService,
    private readonly audit: AuditService,
    private readonly mail: MailService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
    @Optional() private readonly notifications?: NotificationsService,
  ) {}

  /** SRS 3.2.22.2: search by name / e-mail, filter by status and role, 20 per page. */
  async list(query: {
    q?: string;
    role?: Role;
    status?: UserStatusFilter;
    page?: number;
  }) {
    const page = query.page ?? 1;
    const where: string[] = [];
    const params: unknown[] = [];
    if (query.q?.trim()) {
      params.push(`%${query.q.trim().replace(/[\\%_]/g, (m) => `\\${m}`)}%`);
      where.push(
        `(concat("u"."first_name", ' ', "u"."last_name") COLLATE "und-x-icu" ILIKE $${params.length} OR "u"."email" ILIKE $${params.length})`,
      );
    }
    if (query.role) {
      params.push(query.role);
      where.push(`"u"."role" = $${params.length}`);
    }
    if (query.status) where.push(STATUS_SQL[query.status]);
    const filter = where.length ? `WHERE ${where.join(' AND ')}` : '';

    const [{ total }] = await this.dataSource.query<Array<{ total: string }>>(
      `SELECT count(*) AS "total" FROM "users" "u" ${filter}`,
      params,
    );
    const rows = await this.dataSource.query<Array<Record<string, any>>>(
      `SELECT "u"."id", "u"."first_name", "u"."last_name", "u"."email", "u"."role", "u"."created_at",
              "u"."is_confirmed_email", "u"."blocked_until", "u"."block_reason", "u"."deleted_at",
              "v"."rating",
              (SELECT count(*) FROM "complaints" "c" WHERE ${COMPLAINTS_AGAINST_SQL}) AS "complaints"
       FROM "users" "u"
       LEFT JOIN "volunteers" "v" ON "v"."user_id" = "u"."id"
       ${filter}
       ORDER BY "u"."created_at" DESC, "u"."id" DESC
       LIMIT ${ADMIN_USERS_PAGE_SIZE} OFFSET ${(page - 1) * ADMIN_USERS_PAGE_SIZE}`,
      params,
    );
    return {
      items: rows.map((row) => this.toListItem(row)),
      total: Number(total),
      page,
      pageSize: ADMIN_USERS_PAGE_SIZE,
    };
  }

  /** SRS 3.2.22.3 step 1: the user card with announcements and complaint history. */
  async card(id: number) {
    const user = await this.dataSource.manager.findOne(User, {
      where: { id },
      relations: { volunteer: true, personInNeed: true },
    });
    if (!user) throw new AppException('USER_NOT_FOUND');
    const profile = user.volunteer ?? user.personInNeed;
    const [announcements, gatherings, complaints, filed] = await Promise.all([
      this.dataSource.manager.find(Announcement, {
        where: { userId: id, status: Not(AnnouncementStatus.Deleted) },
        order: { createdAt: 'DESC' },
        take: 20,
      }),
      this.dataSource.manager.find(Gathering, {
        where: { userId: id, status: Not(GatheringStatus.Deleted) },
        order: { createdAt: 'DESC' },
        take: 20,
      }),
      this.dataSource.query<Array<Record<string, any>>>(
        `SELECT "c"."id", "c"."reason", "c"."comment", "c"."target_type", "c"."target_id", "c"."status",
                "c"."decision", "c"."created_at", "c"."resolved_at",
                concat("r"."first_name", ' ', "r"."last_name") AS "reporter_name"
         FROM "complaints" "c"
         JOIN "users" "u" ON "u"."id" = $1
         JOIN "users" "r" ON "r"."id" = "c"."reporter_id"
         WHERE ${COMPLAINTS_AGAINST_SQL}
         ORDER BY "c"."created_at" DESC LIMIT 50`,
        [id],
      ),
      this.dataSource.manager.count(Complaint, { where: { reporterId: id } }),
    ]);
    return {
      user: {
        ...this.toListItem({
          id: user.id,
          first_name: user.firstName,
          last_name: user.lastName,
          email: user.email,
          role: user.role,
          created_at: user.createdAt,
          is_confirmed_email: user.isConfirmedEmail,
          blocked_until: user.blockedUntil,
          block_reason: user.blockReason,
          deleted_at: user.deletedAt,
          rating: user.volunteer?.rating ?? null,
          complaints: complaints.length,
        }),
        phoneNumber: user.phoneNumber,
        city: profile?.city ?? null,
        region: profile?.region ?? null,
        avatarUrl: user.avatarUrl,
        twoFactorEnabled: !!user.twoFactorEnabledAt,
        complaintsFiled: filed,
      },
      announcements: announcements.map((a) => ({
        id: a.id,
        title: a.title ?? '',
        type: a.type,
        status: a.status,
        createdAt: a.createdAt.toISOString(),
      })),
      gatherings: gatherings.map((g) => ({
        id: g.id,
        title: g.title,
        status: g.status,
        createdAt: g.createdAt.toISOString(),
      })),
      complaints: complaints.map((c) => ({
        id: c.id,
        reason: c.reason,
        comment: c.comment,
        targetType: c.target_type,
        targetId: c.target_id,
        status: c.status,
        decision: c.decision,
        reporterName: c.reporter_name,
        createdAt: new Date(c.created_at).toISOString(),
      })),
    };
  }

  /**
   * SRS 3.2.22.3 step 2: block with a mandatory reason. The sessions end at once; the user's
   * announcements and gatherings stay hidden while the block lasts and come back on its own when it expires.
   */
  async block(admin: AuthUser, id: number, days: BlockDays, reason: string) {
    if (id === admin.id) throw new AppException('ADMIN_SELF_ACTION');
    const until =
      days === null
        ? PERMANENT_BLOCK
        : new Date(Date.now() + days * 24 * 60 * 60 * 1000);
    const outboxIds = await this.dataSource.transaction(async (manager) => {
      const user = await this.lock(manager, id);
      if (user.deletedAt) throw new AppException('USER_NOT_ACTIVE');
      if (user.role === Role.Administrator)
        throw new AppException('ADMIN_TARGET_IS_ADMIN');
      await manager.update(User, id, {
        blockedUntil: until,
        blockReason: reason,
      });
      const openComplaints = this.notifications
        ? await manager.find(Complaint, {
            where: {
              targetType: ComplaintTargetType.User,
              targetId: id,
              status: In(OPEN_COMPLAINT_STATUSES),
            },
          })
        : [];
      // complaints about the user are answered by the block
      await manager.update(
        Complaint,
        {
          targetType: ComplaintTargetType.User,
          targetId: id,
          status: In(OPEN_COMPLAINT_STATUSES),
        },
        {
          status: ComplaintStatus.Resolved,
          decision: `block: ${reason}`.slice(0, 500),
          reviewerId: admin.id,
          resolvedAt: new Date(),
        },
      );
      const queued: Array<string | null> = [];
      if (this.notifications && openComplaints.length > 0) {
        const reporterIds = [
          ...new Set(openComplaints.map((c) => c.reporterId)),
        ];
        for (const reporterId of reporterIds) {
          const tpl = complaintResolvedTemplate({
            targetLabel: `${user.firstName} ${user.lastName}`,
            outcome: 'Resolved',
            link: '/main',
          });
          queued.push(
            await this.notifications.notify(manager, {
              userId: reporterId,
              type: 'complaint_resolved',
              emailKind: 'complaint-resolved',
              ...tpl,
            }),
          );
        }
      }
      await this.audit.log(manager, admin, {
        action: 'user_block',
        targetType: 'User',
        targetId: id,
        targetLabel: `${user.firstName} ${user.lastName}`,
        reason,
        details: { days, until: until.toISOString() },
      });
      queued.push(
        await this.enqueue(
          manager,
          user,
          accountBlockedEmail(
            user.preferredLanguage === 'en' ? 'en' : 'uk',
            user.firstName,
            days === null ? null : until,
            reason,
            this.config.appUrl,
          ),
          'account-blocked',
        ),
      );
      return queued;
    });
    await this.sessions.revokeAllForUser(id);
    if (this.notifications) {
      await this.notifications.deliverAll(outboxIds);
    } else {
      await this.deliver(outboxIds[outboxIds.length - 1] ?? null);
    }
    return this.card(id);
  }

  async unblock(admin: AuthUser, id: number) {
    const outboxId = await this.dataSource.transaction(async (manager) => {
      const user = await this.lock(manager, id);
      if (!isBlocked(user) || user.deletedAt)
        throw new AppException('USER_NOT_ACTIVE');
      await manager.update(User, id, { blockedUntil: null, blockReason: null });
      await this.audit.log(manager, admin, {
        action: 'user_unblock',
        targetType: 'User',
        targetId: id,
        targetLabel: `${user.firstName} ${user.lastName}`,
      });
      if (this.notifications) {
        const tpl = accountStatusTemplate({ kind: 'unblocked' });
        await this.notifications.notify(manager, {
          userId: id,
          type: 'account_status',
          sendEmail: false,
          ...tpl,
        });
      }
      return this.enqueue(
        manager,
        user,
        accountUnblockedEmail(
          user.preferredLanguage === 'en' ? 'en' : 'uk',
          user.firstName,
          `${this.config.appUrl}/login`,
        ),
        'account-unblocked',
      );
    });
    await this.deliver(outboxId);
    return this.card(id);
  }

  /**
   * SRS 3.2.22.3 step 3: grant or revoke the Administrator role. The platform never loses its last
   * administrator; a revoked user returns to the role of their profile.
   */
  async setAdmin(admin: AuthUser, id: number, grant: boolean) {
    await this.dataSource.transaction(async (manager) => {
      // one role change at a time, so two administrators cannot revoke each other at once
      await manager.query(
        `SELECT pg_advisory_xact_lock(hashtext('admin-roles'))`,
      );
      const user = await this.lock(manager, id);
      if (grant) {
        if (user.role === Role.Administrator) return;
        if (user.deletedAt || isBlocked(user) || !user.isConfirmedEmail)
          throw new AppException('USER_NOT_ACTIVE');
        await manager.update(User, id, { role: Role.Administrator });
      } else {
        if (user.role !== Role.Administrator)
          throw new AppException('USER_NOT_ACTIVE');
        const admins = await manager.count(User, {
          where: { role: Role.Administrator },
        });
        if (admins <= 1) throw new AppException('ADMIN_LAST_ADMIN');
        const [volunteer, personInNeed] = await Promise.all([
          manager.exists(Volunteer, { where: { userId: id } }),
          manager.exists(PersonInNeed, { where: { userId: id } }),
        ]);
        await manager.update(User, id, {
          role: volunteer
            ? Role.Volunteer
            : personInNeed
              ? Role.PersonInNeed
              : Role.Guest,
          // a new administrator sets the second factor up again
          twoFactorSecret: null,
          twoFactorEnabledAt: null,
          twoFactorLastStep: null,
          twoFactorFailedCount: 0,
          twoFactorLockedUntil: null,
        });
        await manager.query(
          'UPDATE "user_sessions" SET "admin_verified_at" = NULL WHERE "user_id" = $1',
          [id],
        );
      }
      await this.audit.log(manager, admin, {
        action: grant ? 'user_grant_admin' : 'user_revoke_admin',
        targetType: 'User',
        targetId: id,
        targetLabel: `${user.firstName} ${user.lastName}`,
      });
      if (this.notifications) {
        const tpl = accountStatusTemplate({
          kind: grant ? 'admin_granted' : 'admin_revoked',
        });
        await this.notifications.notify(manager, {
          userId: id,
          type: 'account_status',
          sendEmail: false,
          ...tpl,
        });
      }
    });
    return this.card(id);
  }

  /**
   * SRS 3.2.22.3 step 4: delete the account. Personal data is anonymised and the content removed, while
   * the row stays for complaints and the audit log (SRS 3.6 item 11: no premature destruction).
   */
  async remove(admin: AuthUser, id: number, reason: string) {
    if (id === admin.id) throw new AppException('ADMIN_SELF_ACTION');
    const outboxId = await this.dataSource.transaction(async (manager) => {
      const user = await this.lock(manager, id);
      if (user.deletedAt) throw new AppException('USER_NOT_ACTIVE');
      // the last administrator can never be deleted: administrators lose the role first
      if (user.role === Role.Administrator)
        throw new AppException('ADMIN_TARGET_IS_ADMIN');
      const label = `${user.firstName} ${user.lastName}`;
      const notice = await this.enqueue(
        manager,
        user,
        accountDeletedEmail(
          user.preferredLanguage === 'en' ? 'en' : 'uk',
          user.firstName,
          reason,
          this.config.appUrl,
        ),
        'account-deleted',
      );
      await manager.update(User, id, {
        firstName: 'Видалений',
        lastName: 'користувач',
        email: `deleted-${id}@deleted.invalid`,
        password: await bcrypt.hash(
          randomBytes(24).toString('hex'),
          this.config.bcryptRounds,
        ),
        phoneNumber: null,
        showPhoneToConfirmedPartner: false,
        emailNotificationsEnabled: false,
        defaultSearchRadiusKm: 10,
        birthDate: null,
        age: null,
        rnokpp: null,
        gender: null,
        avatarUrl: '/avatar-placeholder.svg',
        blockedUntil: null,
        blockReason: null,
        deletedAt: new Date(),
      });
      await manager.update(
        Volunteer,
        { userId: id },
        {
          region: null,
          city: null,
          description: '',
          supportDescription: '',
          isShowMyProfile: false,
        },
      );
      await manager.update(
        PersonInNeed,
        { userId: id },
        { region: null, city: null, aboutMe: '', street: null },
      );
      await manager.update(
        Announcement,
        { userId: id },
        {
          status: AnnouncementStatus.Deleted,
          currentLocation: null,
          latitude: 0,
          longitude: 0,
          approxLatitude: 0,
          approxLongitude: 0,
        },
      );
      await manager.update(
        Gathering,
        { userId: id, status: Not(GatheringStatus.Deleted) },
        { status: GatheringStatus.Deleted },
      );
      await this.audit.log(manager, admin, {
        action: 'user_delete',
        targetType: 'User',
        targetId: id,
        targetLabel: label,
        reason,
      });
      return notice;
    });
    await this.sessions.revokeAllForUser(id);
    await this.deliver(outboxId);
    return this.card(id);
  }

  private async lock(manager: EntityManager, id: number): Promise<User> {
    const user = await manager.findOne(User, {
      where: { id },
      lock: { mode: 'pessimistic_write' },
    });
    if (!user) throw new AppException('USER_NOT_FOUND');
    return user;
  }

  private async enqueue(
    manager: EntityManager,
    user: User,
    message: { subject: string; text: string; html?: string },
    kind: string,
  ): Promise<string | null> {
    if (!hasMailbox(user.email)) return null;
    return (
      await this.mail.enqueue(manager, { to: user.email, ...message }, kind)
    ).id;
  }

  /** The action is already saved: a mail problem only leaves the message in the outbox for a retry. */
  private async deliver(outboxId: string | null): Promise<void> {
    if (!outboxId) return;
    await this.mail.deliver(outboxId).catch((error: unknown) => {
      this.logger.warn(
        `Notice ${outboxId} stays queued: ${error instanceof Error ? error.message : 'unknown error'}`,
      );
    });
  }

  private toListItem(row: Record<string, any>) {
    const status = userStatus({
      deletedAt: row.deleted_at,
      blockedUntil: row.blocked_until ? new Date(row.blocked_until) : null,
      isConfirmedEmail: row.is_confirmed_email,
    });
    const blockedUntil = row.blocked_until ? new Date(row.blocked_until) : null;
    return {
      id: row.id as number,
      name: `${row.first_name} ${row.last_name}`.trim(),
      email: row.email as string,
      role: row.role as Role,
      status,
      registeredAt: new Date(row.created_at).toISOString(),
      rating:
        row.rating === null || row.rating === undefined
          ? null
          : Number(row.rating),
      complaintsCount: Number(row.complaints ?? 0),
      blockedUntil:
        status === 'Blocked' && blockedUntil
          ? blockedUntil.toISOString()
          : null,
      blockedPermanently:
        status === 'Blocked' &&
        !!blockedUntil &&
        blockedUntil.getTime() >= PERMANENT_BLOCK.getTime(),
      blockReason:
        status === 'Blocked' ? ((row.block_reason as string) ?? null) : null,
    };
  }
}
