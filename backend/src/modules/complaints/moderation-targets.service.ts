import { Injectable } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { In, Repository } from 'typeorm';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import { Comment } from '../comments/entities/comment.entity';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { SignedUrlService } from '../storage/signed-url.service';
import { User } from '../users/entities/user.entity';
import { isBlocked } from '../users/users.service';
import { ComplaintTargetType } from './complaint.types';

/** Short description of a reported object, used by complaints and the moderation queue. */
export interface TargetSummary {
  type: ComplaintTargetType;
  id: number;
  /** The user responsible for the object (author, or the user itself). */
  ownerId: number | null;
  ownerName: string | null;
  label: string;
  /** Lifecycle state: the object's status, or Active / Blocked / Unverified / Deleted for users, Visible / Hidden for reviews. */
  status: string;
  /** False once the object is deleted: it cannot be reported any more. */
  available: boolean;
  /** Public page of the object in the web client, when there is one. */
  path: string | null;
}

/** Everything an administrator needs to decide on an object (SRS 3.2.21.3 step 2). */
export interface TargetDetails extends TargetSummary {
  text: string;
  /** Extra labelled facts (category, sums, e-mail ...), already formatted for display. */
  facts: Array<{ key: string; value: string }>;
  photos: string[];
  isFlagged: boolean;
  moderationNote: string | null;
  createdAt: string | null;
}

const fullName = (user: Pick<User, 'firstName' | 'lastName'> | undefined) =>
  user ? `${user.firstName} ${user.lastName}`.trim() : '';

export function userStatus(
  user: Pick<User, 'deletedAt' | 'blockedUntil' | 'isConfirmedEmail'>,
): string {
  if (user.deletedAt) return 'Deleted';
  if (isBlocked(user)) return 'Blocked';
  return user.isConfirmedEmail ? 'Active' : 'Unverified';
}

/** Loads the objects that complaints and moderation decisions point at. */
@Injectable()
export class ModerationTargetsService {
  constructor(
    @InjectRepository(Announcement)
    private readonly announcements: Repository<Announcement>,
    @InjectRepository(Gathering)
    private readonly gatherings: Repository<Gathering>,
    @InjectRepository(User) private readonly users: Repository<User>,
    @InjectRepository(Comment) private readonly comments: Repository<Comment>,
    private readonly signer: SignedUrlService,
  ) {}

  async summary(
    type: ComplaintTargetType,
    id: number,
  ): Promise<TargetSummary | null> {
    const [found] = await this.summaries([{ type, id }]);
    return found ?? null;
  }

  /** Batch variant for lists: missing objects are simply left out. */
  async summaries(
    items: Array<{ type: ComplaintTargetType; id: number }>,
  ): Promise<TargetSummary[]> {
    const ids = (type: ComplaintTargetType) => [
      ...new Set(items.filter((i) => i.type === type).map((i) => i.id)),
    ];
    const result: TargetSummary[] = [];

    const announcementIds = ids(ComplaintTargetType.Announcement);
    if (announcementIds.length)
      for (const a of await this.announcements.find({
        where: { id: In(announcementIds) },
        relations: { user: true },
      }))
        result.push(this.announcementSummary(a));

    const gatheringIds = ids(ComplaintTargetType.Gathering);
    if (gatheringIds.length)
      for (const g of await this.gatherings.find({
        where: { id: In(gatheringIds) },
        relations: { user: true },
      }))
        result.push(this.gatheringSummary(g));

    const userIds = ids(ComplaintTargetType.User);
    if (userIds.length)
      for (const u of await this.users.findBy({ id: In(userIds) }))
        result.push(this.userSummary(u));

    const commentIds = ids(ComplaintTargetType.Comment);
    if (commentIds.length)
      for (const c of await this.comments.find({
        where: { id: In(commentIds) },
        relations: { author: true, volunteer: { user: true } },
      }))
        result.push(this.commentSummary(c));

    return result;
  }

  async details(
    type: ComplaintTargetType,
    id: number,
  ): Promise<TargetDetails | null> {
    switch (type) {
      case ComplaintTargetType.Announcement: {
        const a = await this.announcements.findOne({
          where: { id },
          relations: { user: true, category: true, photos: true },
          order: { photos: { position: 'ASC' } },
        });
        if (!a) return null;
        return {
          ...this.announcementSummary(a),
          text: a.description,
          facts: [
            { key: 'type', value: a.type },
            { key: 'category', value: a.category.name },
            { key: 'expires', value: a.expiresAt.toISOString() },
            { key: 'urgent', value: a.isUrgent ? 'yes' : 'no' },
          ],
          photos: (a.photos ?? []).map((p) => this.signer.sign(p.storageKey)),
          isFlagged: a.isFlaggedForModeration,
          moderationNote: a.moderationNote,
          createdAt: a.createdAt.toISOString(),
        };
      }
      case ComplaintTargetType.Gathering: {
        const g = await this.gatherings.findOne({
          where: { id },
          relations: { user: true, category: true, photos: true },
        });
        if (!g) return null;
        return {
          ...this.gatheringSummary(g),
          text: g.description,
          facts: [
            { key: 'category', value: g.category.name },
            { key: 'who', value: g.whoNeedsHelp },
            { key: 'where', value: g.whereSpent },
            { key: 'goal', value: String(g.goal) },
            { key: 'collected', value: String(g.collected + g.cardCollected) },
            { key: 'jar', value: g.jarUrl },
          ],
          photos: (g.photos ?? []).map((p) => this.signer.sign(p.storageKey)),
          isFlagged: g.isFlaggedForModeration,
          moderationNote: g.moderationNote,
          createdAt: g.createdAt.toISOString(),
        };
      }
      case ComplaintTargetType.User: {
        const u = await this.users.findOne({
          where: { id },
          relations: { volunteer: true, personInNeed: true },
        });
        if (!u) return null;
        const profile = u.volunteer ?? u.personInNeed;
        return {
          ...this.userSummary(u),
          text: u.volunteer?.description || u.personInNeed?.aboutMe || '',
          facts: [
            { key: 'email', value: u.email },
            { key: 'role', value: u.role },
            {
              key: 'city',
              value: [profile?.city, profile?.region]
                .filter(Boolean)
                .join(', '),
            },
          ],
          photos: [this.signer.resolve(u.avatarUrl)],
          isFlagged: false,
          moderationNote: u.blockReason,
          createdAt: u.createdAt.toISOString(),
        };
      }
      case ComplaintTargetType.Comment: {
        const c = await this.comments.findOne({
          where: { id },
          relations: {
            author: true,
            volunteer: { user: true },
            announcement: true,
          },
        });
        if (!c) return null;
        return {
          ...this.commentSummary(c),
          text: c.description,
          facts: [
            { key: 'rating', value: String(c.rating) },
            { key: 'volunteer', value: fullName(c.volunteer?.user) },
            { key: 'announcement', value: c.announcement?.title ?? '' },
          ],
          photos: [],
          isFlagged: false,
          moderationNote: null,
          createdAt: c.dateCreated.toISOString(),
        };
      }
      default:
        return null;
    }
  }

  private announcementSummary(a: Announcement): TargetSummary {
    return {
      type: ComplaintTargetType.Announcement,
      id: a.id,
      ownerId: a.userId,
      ownerName: fullName(a.user),
      label: a.title || a.description.slice(0, 100),
      status: a.status,
      available: a.status !== AnnouncementStatus.Deleted,
      path: `/main/announcement/${a.id}`,
    };
  }

  private gatheringSummary(g: Gathering): TargetSummary {
    return {
      type: ComplaintTargetType.Gathering,
      id: g.id,
      ownerId: g.userId,
      ownerName: fullName(g.user),
      label: g.title,
      status: g.status,
      available: g.status !== GatheringStatus.Deleted,
      path: `/gatherings/${g.id}`,
    };
  }

  private userSummary(u: User): TargetSummary {
    const status = userStatus(u);
    return {
      type: ComplaintTargetType.User,
      id: u.id,
      ownerId: u.id,
      ownerName: fullName(u),
      label: fullName(u),
      status,
      available: status !== 'Deleted',
      path: `/users/${u.id}`,
    };
  }

  private commentSummary(c: Comment): TargetSummary {
    return {
      type: ComplaintTargetType.Comment,
      id: c.id,
      ownerId: c.authorId,
      ownerName: fullName(c.author),
      label: c.description.slice(0, 100) || `★ ${c.rating}`,
      status: c.hiddenAt ? 'Hidden' : 'Visible',
      available: true,
      path: c.volunteer?.user ? `/users/${c.volunteer.user.id}` : null,
    };
  }
}
