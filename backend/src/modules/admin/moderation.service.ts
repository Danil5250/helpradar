import { Inject, Injectable, Logger, Optional } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource, EntityManager, In } from 'typeorm';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import type { AuthUser } from '../auth/auth-user';
import { Comment } from '../comments/entities/comment.entity';
import { recalculateVolunteerRating } from '../comments/comments.service';
import {
  ComplaintReason,
  ComplaintStatus,
  ComplaintTargetType,
  OPEN_COMPLAINT_STATUSES,
} from '../complaints/complaint.types';
import { Complaint } from '../complaints/entities/complaint.entity';
import { ReportedMessage } from '../complaints/entities/reported-message.entity';
import { ReportedMessagesService } from '../complaints/reported-messages.service';
import { NotificationsService } from '../notifications/notifications.service';
import {
  complaintResolvedTemplate,
  moderationDecisionTemplate,
  type ModerationObjectKind,
} from '../notifications/notifications.templates';
import {
  ModerationTargetsService,
  type TargetSummary,
} from '../complaints/moderation-targets.service';
import { MailService } from '../email/mail.service';
import {
  moderationNoticeEmail,
  type ModerationNoticeKind,
} from '../email/mail.templates';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { User } from '../users/entities/user.entity';
import { AuditService } from './audit.service';
import { AdminAction } from './entities/admin-audit-log.entity';
import { ModerationLock } from './entities/moderation-lock.entity';

export const MODERATION_PAGE_SIZE = 20;
/** How long an opened item stays reserved for the administrator who opened it. */
export const MODERATION_LOCK_MINUTES = 15;

export type ModerationDecision =
  'approve' | 'hide' | 'delete' | 'request_changes' | 'restore';
export const MODERATION_DECISIONS: ModerationDecision[] = [
  'approve',
  'hide',
  'delete',
  'request_changes',
  'restore',
];
/** SRS 3.2.21.3 step 4 / SRS 3.6 item 10: these decisions need a reason. */
export const REASON_REQUIRED: ModerationDecision[] = [
  'hide',
  'delete',
  'request_changes',
];

export const MODERATED_TYPES = [
  ComplaintTargetType.Announcement,
  ComplaintTargetType.Gathering,
  ComplaintTargetType.User,
  ComplaintTargetType.Comment,
  ComplaintTargetType.Message,
] as const;
export type ModeratedType = (typeof MODERATED_TYPES)[number];

export interface QueueQuery {
  type?: ModeratedType;
  reason?: ComplaintReason;
  from?: string;
  to?: string;
  sort?: 'date' | 'complaints';
  page?: number;
}

export interface LockInfo {
  adminId: number;
  adminName: string;
  lockedUntil: string;
  mine: boolean;
}

/** Decisions that make sense for an object in its current state. Users are blocked from the user card. */
export function allowedDecisions(
  target: Pick<TargetSummary, 'type' | 'status' | 'available'>,
): ModerationDecision[] {
  if (!target.available) return [];
  switch (target.type) {
    case ComplaintTargetType.Announcement:
    case ComplaintTargetType.Gathering:
      return target.status === 'Hidden'
        ? ['approve', 'restore', 'delete']
        : ['approve', 'hide', 'delete', 'request_changes'];
    case ComplaintTargetType.Comment:
      return target.status === 'Hidden'
        ? ['approve', 'restore']
        : ['approve', 'hide'];
    case ComplaintTargetType.User:
      return ['approve'];
    case ComplaintTargetType.Message:
      return ['approve', 'delete'];
    default:
      return [];
  }
}

/** SRS 3.2.21 Content moderation: the queue of complaints and auto-flagged items, and decisions on them. */
@Injectable()
export class ModerationService {
  private readonly logger = new Logger(ModerationService.name);

  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly targets: ModerationTargetsService,
    private readonly audit: AuditService,
    private readonly mail: MailService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
    private readonly messages?: ReportedMessagesService,
    @Optional() private readonly notifications?: NotificationsService,
  ) {}

  /**
   * SRS 3.2.21.3 step 1: one row per object, combining its open complaints and the stop-word flag,
   * sorted by date or by the number of complaints, filtered by object type, reason and date.
   */
  async queue(query: QueueQuery, admin: AuthUser) {
    const page = query.page ?? 1;
    const params: unknown[] = [];
    const complaintFilter: string[] = [`"status" IN ('Pending', 'InReview')`];
    if (query.reason) {
      params.push(query.reason);
      complaintFilter.push(`"reason" = $${params.length}`);
    }
    const outer: string[] = [];
    if (query.type) {
      params.push(query.type);
      outer.push(`"q"."target_type" = $${params.length}`);
    }
    // a reason filter only makes sense for complaints, flagged items without complaints drop out
    if (query.reason) outer.push('"q"."complaints" > 0');
    if (query.from) {
      params.push(query.from);
      // Kyiv dates, both inclusive (like the dashboard)
      outer.push(
        `"q"."last_at" >= (($${params.length}::date)::timestamp AT TIME ZONE 'Europe/Kyiv')`,
      );
    }
    if (query.to) {
      params.push(query.to);
      outer.push(
        `"q"."last_at" < ((($${params.length}::date) + 1)::timestamp AT TIME ZONE 'Europe/Kyiv')`,
      );
    }
    const order =
      query.sort === 'complaints'
        ? '"q"."complaints" DESC, "q"."last_at" DESC'
        : '"q"."last_at" DESC, "q"."complaints" DESC';
    const base = `
      WITH "c" AS (
        SELECT "target_type", "target_id", count(*)::int AS "complaints", max("created_at") AS "last_at",
               array_agg(DISTINCT "reason") AS "reasons"
        FROM "complaints" WHERE ${complaintFilter.join(' AND ')}
        GROUP BY "target_type", "target_id"
      ), "f" AS (
        SELECT 'Announcement'::varchar AS "target_type", "id" AS "target_id", "created_at" AS "flagged_at"
        FROM "announcements" WHERE "is_flagged_for_moderation" AND "status" <> 'Deleted'
        UNION ALL
        SELECT 'Gathering'::varchar, "id", "created_at"
        FROM "gatherings" WHERE "is_flagged_for_moderation" AND "status" <> 'Deleted'
      ), "q" AS (
        SELECT coalesce("c"."target_type", "f"."target_type") AS "target_type",
               coalesce("c"."target_id", "f"."target_id") AS "target_id",
               coalesce("c"."complaints", 0) AS "complaints",
               coalesce("c"."reasons", '{}') AS "reasons",
               "f"."target_id" IS NOT NULL AS "flagged",
               greatest("c"."last_at", "f"."flagged_at") AS "last_at"
        FROM "c" FULL OUTER JOIN "f"
          ON "f"."target_type" = "c"."target_type" AND "f"."target_id" = "c"."target_id"
      )`;
    const where = outer.length ? `WHERE ${outer.join(' AND ')}` : '';
    const [{ total }] = await this.dataSource.query<Array<{ total: number }>>(
      `${base} SELECT count(*)::int AS "total" FROM "q" ${where}`,
      params,
    );
    const rows = await this.dataSource.query<Array<Record<string, any>>>(
      `${base} SELECT "q".* FROM "q" ${where} ORDER BY ${order}
       LIMIT ${MODERATION_PAGE_SIZE} OFFSET ${(page - 1) * MODERATION_PAGE_SIZE}`,
      params,
    );

    const items = rows.map((row) => ({
      type: row.target_type as ComplaintTargetType,
      id: Number(row.target_id),
    }));
    const [summaries, locks] = await Promise.all([
      this.targets.summaries(items),
      this.activeLocks(items),
    ]);
    const summaryOf = (type: string, id: number) =>
      summaries.find((s) => s.type === type && s.id === id) ?? null;
    return {
      items: rows.map((row) => {
        const id = Number(row.target_id);
        const lock = locks.get(`${row.target_type}:${id}`);
        return {
          targetType: row.target_type as ComplaintTargetType,
          targetId: id,
          complaints: Number(row.complaints),
          reasons: this.parseArray(row.reasons) as ComplaintReason[],
          flagged: !!row.flagged,
          lastActivityAt: new Date(row.last_at).toISOString(),
          target: summaryOf(row.target_type, id),
          lock: lock ? this.lockInfo(lock, admin) : null,
        };
      }),
      total,
      page,
      pageSize: MODERATION_PAGE_SIZE,
    };
  }

  /** Number of items waiting in the queue (the badge of the admin menu). */
  async pendingCount(): Promise<number> {
    const [{ total }] = await this.dataSource.query<Array<{ total: number }>>(
      `SELECT count(*)::int AS "total" FROM (
         SELECT "target_type", "target_id" FROM "complaints" WHERE "status" IN ('Pending', 'InReview')
         UNION
         SELECT 'Announcement', "id" FROM "announcements" WHERE "is_flagged_for_moderation" AND "status" <> 'Deleted'
         UNION
         SELECT 'Gathering', "id" FROM "gatherings" WHERE "is_flagged_for_moderation" AND "status" <> 'Deleted'
       ) "items"`,
    );
    return total;
  }

  /**
   * SRS 3.2.21.3 step 2: opens an item. The administrator who opens it reserves it for
   * {@link MODERATION_LOCK_MINUTES} minutes; the others see who works on it and cannot decide.
   */
  async open(admin: AuthUser, type: ModeratedType, id: number, reserve = true) {
    const details = await this.targets.details(type, id);
    if (!details) throw new AppException('NOT_FOUND');
    const acquired =
      reserve && (await this.acquire(this.dataSource.manager, admin, type, id));
    if (acquired)
      await this.dataSource.manager.update(
        Complaint,
        { targetType: type, targetId: id, status: ComplaintStatus.Pending },
        { status: ComplaintStatus.InReview, reviewerId: admin.id },
      );
    const [lock] = (await this.activeLocks([{ type, id }])).values();
    const complaints = await this.dataSource.query<Array<Record<string, any>>>(
      `SELECT "c"."id", "c"."reason", "c"."comment", "c"."status", "c"."decision", "c"."created_at", "c"."resolved_at",
              "c"."reporter_id", concat("r"."first_name", ' ', "r"."last_name") AS "reporter_name",
              concat("v"."first_name", ' ', "v"."last_name") AS "reviewer_name"
       FROM "complaints" "c"
       JOIN "users" "r" ON "r"."id" = "c"."reporter_id"
       LEFT JOIN "users" "v" ON "v"."id" = "c"."reviewer_id"
       WHERE "c"."target_type" = $1 AND "c"."target_id" = $2
       ORDER BY "c"."created_at" DESC LIMIT 100`,
      [type, id],
    );
    return {
      target: details,
      complaints: complaints.map((c) => ({
        id: c.id,
        reason: c.reason,
        comment: c.comment,
        status: c.status,
        decision: c.decision,
        reporterId: c.reporter_id,
        reporterName: c.reporter_name,
        reviewerName: c.reviewer_name?.trim() || null,
        createdAt: new Date(c.created_at).toISOString(),
        resolvedAt: c.resolved_at
          ? new Date(c.resolved_at).toISOString()
          : null,
      })),
      allowedDecisions: allowedDecisions(details),
      lock: lock ? this.lockInfo(lock, admin) : null,
    };
  }

  /** Leaves the item without a decision: it returns to the queue for everybody. */
  async release(admin: AuthUser, type: ModeratedType, id: number) {
    await this.dataSource.manager.delete(ModerationLock, {
      targetType: type,
      targetId: id,
      adminId: admin.id,
    });
    await this.dataSource.manager.update(
      Complaint,
      { targetType: type, targetId: id, status: ComplaintStatus.InReview },
      { status: ComplaintStatus.Pending, reviewerId: null },
    );
  }

  /**
   * SRS 3.2.21.3 steps 3 - 6: applies the decision, notifies the author, closes the complaints and
   * writes the audit log, all in one transaction.
   */
  async decide(
    admin: AuthUser,
    type: ModeratedType,
    id: number,
    decision: ModerationDecision,
    reason: string | null,
  ) {
    const outboxIds = await this.dataSource.transaction(async (manager) => {
      if (!(await this.acquire(manager, admin, type, id))) {
        const [lock] = (
          await this.activeLocks([{ type, id }], manager)
        ).values();
        throw new AppException('MODERATION_LOCKED', {
          lockedBy: lock?.adminName,
          lockedUntil: lock?.lockedUntil.toISOString(),
        });
      }
      const target = await this.targets.summary(type, id);
      if (!target) throw new AppException('NOT_FOUND');
      if (!allowedDecisions(target).includes(decision))
        throw new AppException('MODERATION_ACTION_UNAVAILABLE');

      const openComplaints = this.notifications
        ? await manager.find(Complaint, {
            where: {
              targetType: type,
              targetId: id,
              status: In(OPEN_COMPLAINT_STATUSES),
            },
          })
        : [];
      const outcome: 'Resolved' | 'Rejected' =
        decision === 'approve' ? 'Rejected' : 'Resolved';

      const queued: Array<string | null> = [];
      const applied = await this.apply(manager, type, id, decision, reason);
      queued.push(applied.outboxId);

      await manager.update(
        Complaint,
        { targetType: type, targetId: id, status: In(OPEN_COMPLAINT_STATUSES) },
        {
          status:
            decision === 'approve'
              ? ComplaintStatus.Rejected
              : ComplaintStatus.Resolved,
          decision: (reason ? `${decision}: ${reason}` : decision).slice(
            0,
            500,
          ),
          reviewerId: admin.id,
          resolvedAt: new Date(),
        },
      );

      if (this.notifications && openComplaints.length > 0) {
        const reporterIds = [
          ...new Set(openComplaints.map((c) => c.reporterId)),
        ].filter((reporterId) => reporterId !== applied.authorId);
        for (const reporterId of reporterIds) {
          const tpl = complaintResolvedTemplate({
            targetLabel: target.label,
            outcome,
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

      await manager.delete(ModerationLock, { targetType: type, targetId: id });
      await this.audit.log(manager, admin, {
        action: `moderation_${decision}` as AdminAction,
        targetType: type,
        targetId: id,
        targetLabel: target.label,
        reason,
        details: { previousStatus: target.status },
      });
      return queued;
    });
    if (this.notifications) {
      await this.notifications.deliverAll(outboxIds);
    } else {
      for (const outboxId of outboxIds) {
        if (!outboxId) continue;
        await this.mail.deliver(outboxId).catch((error: unknown) => {
          this.logger.warn(
            `Moderation notice ${outboxId} stays queued: ${error instanceof Error ? error.message : 'unknown error'}`,
          );
        });
      }
    }
    // the decided item is shown again, but not reserved any more
    return this.open(admin, type, id, false);
  }

  /** Changes the object itself and queues the author's notice; returns the outbox id of the notice and author id. */
  private async apply(
    manager: EntityManager,
    type: ModeratedType,
    id: number,
    decision: ModerationDecision,
    reason: string | null,
  ): Promise<{ outboxId: string | null; authorId: number | null }> {
    if (type === ComplaintTargetType.Announcement) {
      const a = await manager.findOneOrFail(Announcement, {
        where: { id },
        relations: { user: true },
      });
      const changes: Partial<Announcement> = { isFlaggedForModeration: false };
      if (decision === 'hide') changes.status = AnnouncementStatus.Hidden;
      if (decision === 'delete') changes.status = AnnouncementStatus.Deleted;
      if (decision === 'restore')
        changes.status =
          a.expiresAt.getTime() > Date.now()
            ? AnnouncementStatus.Active
            : AnnouncementStatus.Closed;
      if (decision !== 'approve')
        changes.moderationNote = decision === 'restore' ? null : reason;
      await manager.update(Announcement, id, changes);
      const outboxId = await this.notify(
        manager,
        a.user,
        decision,
        'announcement',
        a.title ?? '',
        reason,
        `/main/announcement/${id}`,
      );
      return { outboxId, authorId: a.userId };
    }
    if (type === ComplaintTargetType.Gathering) {
      const g = await manager.findOneOrFail(Gathering, {
        where: { id },
        relations: { user: true },
      });
      const changes: Partial<Gathering> = { isFlaggedForModeration: false };
      // a suspended gathering is not public and takes no donations (SRS 3.2.27)
      if (decision === 'hide') changes.status = GatheringStatus.Hidden;
      if (decision === 'delete') changes.status = GatheringStatus.Deleted;
      if (decision === 'restore')
        changes.status = g.closedAt
          ? GatheringStatus.Closed
          : GatheringStatus.Active;
      if (decision !== 'approve')
        changes.moderationNote = decision === 'restore' ? null : reason;
      await manager.update(Gathering, id, changes);
      const outboxId = await this.notify(
        manager,
        g.user,
        decision,
        'gathering',
        g.title,
        reason,
        `/gatherings/${id}`,
      );
      return { outboxId, authorId: g.userId };
    }
    if (type === ComplaintTargetType.Message) {
      const msg = await manager.findOne(ReportedMessage, { where: { id } });
      if (decision === 'delete') {
        if (!this.messages) throw new AppException('CHAT_UNAVAILABLE');
        await this.messages.remove(manager, id);
      }
      let outboxId: string | null = null;
      if (this.notifications && msg) {
        const tpl = moderationDecisionTemplate({
          decision,
          object: 'message',
          title: msg.text.slice(0, 80),
          reason,
          link: '/chat',
        });
        outboxId = await this.notifications.notify(manager, {
          userId: msg.authorId,
          type: 'moderation_decision',
          emailKind: `moderation-${decision}`,
          sendEmail: decision !== 'approve',
          ...tpl,
        });
      }
      return { outboxId, authorId: msg?.authorId ?? null };
    }
    if (type === ComplaintTargetType.Comment) {
      const c = await manager.findOneByOrFail(Comment, { id });
      if (decision === 'hide' || decision === 'restore') {
        await manager.update(Comment, id, {
          hiddenAt: decision === 'hide' ? new Date() : null,
        });
        await recalculateVolunteerRating(manager, c.volunteerId);
      }
      let outboxId: string | null = null;
      if (this.notifications) {
        const tpl = moderationDecisionTemplate({
          decision,
          object: 'comment',
          title: c.description.slice(0, 80),
          reason,
          link: '/profile',
        });
        outboxId = await this.notifications.notify(manager, {
          userId: c.authorId,
          type: 'moderation_decision',
          emailKind: `moderation-${decision}`,
          sendEmail: decision !== 'approve',
          ...tpl,
        });
      }
      return { outboxId, authorId: c.authorId };
    }
    return { outboxId: null, authorId: null };
  }

  private async notify(
    manager: EntityManager,
    author: User,
    decision: ModerationDecision,
    object: ModerationObjectKind,
    title: string,
    reason: string | null,
    path: string,
  ): Promise<string | null> {
    if (this.notifications) {
      const tpl = moderationDecisionTemplate({
        decision,
        object,
        title,
        reason,
        link: path,
      });
      return this.notifications.notify(manager, {
        userId: author.id,
        type: 'moderation_decision',
        emailKind: `moderation-${decision}`,
        sendEmail: decision !== 'approve',
        ...tpl,
      });
    }
    if (decision === 'approve' || !author.email.includes('@')) return null;
    if (object !== 'announcement' && object !== 'gathering') return null;
    const message = moderationNoticeEmail(
      author.preferredLanguage === 'en' ? 'en' : 'uk',
      author.firstName,
      decision as ModerationNoticeKind,
      object,
      title,
      reason,
      `${this.config.appUrl}${decision === 'delete' ? '' : path}`,
    );
    return (
      await this.mail.enqueue(
        manager,
        { to: author.email, ...message },
        `moderation-${decision}`,
      )
    ).id;
  }

  /** Takes or renews the lock. False when another administrator holds it. */
  private async acquire(
    manager: EntityManager,
    admin: AuthUser,
    type: string,
    id: number,
  ): Promise<boolean> {
    const rows = await manager.query<unknown[]>(
      `INSERT INTO "moderation_locks" ("target_type", "target_id", "admin_id", "locked_until")
       VALUES ($1, $2, $3, now() + interval '${MODERATION_LOCK_MINUTES} minutes')
       ON CONFLICT ("target_type", "target_id") DO UPDATE
         SET "admin_id" = EXCLUDED."admin_id", "locked_until" = EXCLUDED."locked_until"
         WHERE "moderation_locks"."locked_until" < now() OR "moderation_locks"."admin_id" = EXCLUDED."admin_id"
       RETURNING "admin_id"`,
      [type, id, admin.id],
    );
    return rows.length > 0;
  }

  private async activeLocks(
    items: Array<{ type: string; id: number }>,
    manager: EntityManager = this.dataSource.manager,
  ) {
    const result = new Map<
      string,
      { adminId: number; adminName: string; lockedUntil: Date }
    >();
    if (!items.length) return result;
    const rows = await manager.query<Array<Record<string, any>>>(
      `SELECT "l"."target_type", "l"."target_id", "l"."admin_id", "l"."locked_until",
              concat("u"."first_name", ' ', "u"."last_name") AS "admin_name"
       FROM "moderation_locks" "l" JOIN "users" "u" ON "u"."id" = "l"."admin_id"
       WHERE "l"."locked_until" > now()
         AND ("l"."target_type", "l"."target_id") IN (SELECT * FROM unnest($1::varchar[], $2::int[]))`,
      [items.map((i) => i.type), items.map((i) => i.id)],
    );
    for (const row of rows)
      result.set(`${row.target_type}:${row.target_id}`, {
        adminId: row.admin_id,
        adminName: row.admin_name,
        lockedUntil: new Date(row.locked_until),
      });
    return result;
  }

  private lockInfo(
    lock: { adminId: number; adminName: string; lockedUntil: Date },
    admin: AuthUser,
  ): LockInfo {
    return {
      adminId: lock.adminId,
      adminName: lock.adminName,
      lockedUntil: lock.lockedUntil.toISOString(),
      mine: lock.adminId === admin.id,
    };
  }

  /** node-postgres returns enum-free varchar[] aggregates either as arrays or as "{a,b}" literals. */
  private parseArray(value: unknown): string[] {
    if (Array.isArray(value)) return value as string[];
    if (typeof value === 'string')
      return value
        .replace(/^\{|\}$/g, '')
        .split(',')
        .filter(Boolean);
    return [];
  }
}
