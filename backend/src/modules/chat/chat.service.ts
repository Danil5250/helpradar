import { Injectable } from '@nestjs/common';
import { InjectDataSource, InjectRepository } from '@nestjs/typeorm';
import { DataSource, EntityManager, Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import type { AuthUser } from '../auth/auth-user';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { HelpResponse } from '../help/entities/help-response.entity';
import { User } from '../users/entities/user.entity';
import { isBlocked } from '../users/users.service';
import {
  ChatChannelRef,
  channelId,
  chatUserId,
  MAX_SEARCH_MATCHES,
  parseChannelId,
} from './chat.constants';
import {
  ChatBlockResponseDto,
  ChatContextResponseDto,
  ChatListResponseDto,
  ChatSessionResponseDto,
  OpenChatResponseDto,
} from './dto/chat.response.dto';
import { ListChatsRequestDto } from './dto/list-chats.request.dto';
import { OpenChatRequestDto } from './dto/open-chat.request.dto';
import { ChatBlock } from './entities/chat-block.entity';
import { ChatDialog } from './entities/chat-dialog.entity';
import { ChatUser, StreamGateway } from './stream-gateway.service';

/** SRS 3.2.16: dialogues of a help response, and questions to the author of a gathering. */
@Injectable()
export class ChatService {
  private indexing: Promise<void> | null = null;

  constructor(
    @InjectRepository(Announcement)
    private readonly announcements: Repository<Announcement>,
    @InjectRepository(HelpResponse)
    private readonly responses: Repository<HelpResponse>,
    @InjectRepository(User) private readonly users: Repository<User>,
    @InjectRepository(Gathering)
    private readonly gatherings: Repository<Gathering>,
    @InjectRepository(ChatDialog)
    private readonly dialogs: Repository<ChatDialog>,
    @InjectRepository(ChatBlock)
    private readonly blocks: Repository<ChatBlock>,
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly gateway: StreamGateway,
  ) {}

  session(user: AuthUser): Promise<ChatSessionResponseDto> {
    return this.gateway.createSession(this.toChatUser(user));
  }

  async open(
    user: AuthUser,
    dto: OpenChatRequestDto,
  ): Promise<OpenChatResponseDto> {
    const partner = await this.users.findOneBy({ id: dto.userId });
    if (!partner || partner.id === user.id || isBlocked(partner))
      throw new AppException('CHAT_NOT_ALLOWED');
    const subject = dto.gatheringId
      ? await this.gatheringSubject(dto.gatheringId, partner.id)
      : await this.announcementSubject(
          dto.announcementId ?? 0,
          user.id,
          partner.id,
        );
    const ref: ChatChannelRef = {
      subject: subject.type,
      subjectId: subject.id,
      userIds: [user.id, partner.id],
    };
    const id = channelId(ref);
    await this.ensureIndexed();
    // an existing dialogue stays readable, but a block cannot be avoided by starting another one
    if (await this.dialogs.existsBy({ id })) return { channelId: id };
    const state = await this.blockState(user.id, partner.id);
    if (state.blockedByMe || state.blockedByPartner)
      throw new AppException('CHAT_BLOCKED');
    await this.gateway.openChannel({
      id,
      users: [this.toChatUser(user), this.toChatUser(partner)],
      createdBy: chatUserId(user.id),
      subject,
    });
    await this.index([id]);
    return { channelId: id };
  }

  async list(
    user: AuthUser,
    query: ListChatsRequestDto,
  ): Promise<ChatListResponseDto> {
    await this.ensureIndexed();
    let ids: string[] | undefined;
    if (query.search) {
      ids = await this.search(user.id, query.search);
      if (ids.length === 0) return { ids: [], hasMore: false };
    }
    return this.gateway.listChannels(chatUserId(user.id), {
      ids,
      unread: query.unread === 'true',
      page: query.page ?? 1,
    });
  }

  /** The block covers every dialogue of the two users and works in both directions. */
  async setBlocked(
    user: AuthUser,
    id: string,
    blocked: boolean,
  ): Promise<ChatBlockResponseDto> {
    const partnerId = this.partnerId(user, id);
    await this.ensureIndexed();
    if (!(await this.dialogs.existsBy({ id })))
      throw new AppException('CHAT_NOT_ALLOWED');
    const [first, second] = [user.id, partnerId].sort((a, b) => a - b);
    return this.dataSource.transaction(async (manager) => {
      // two people who block each other at the same moment must not undo each other's change
      await manager.query('SELECT pg_advisory_xact_lock($1, $2)', [
        first,
        second,
      ]);
      const key = { blockerId: user.id, blockedId: partnerId };
      if (blocked) await manager.upsert(ChatBlock, key, Object.keys(key));
      else await manager.delete(ChatBlock, key);
      const state = await this.blockState(user.id, partnerId, manager);
      const dialogs = await manager.findBy(ChatDialog, {
        firstUserId: first,
        secondUserId: second,
      });
      // a failure here rolls the block back, so the database and Stream cannot disagree
      await this.gateway.setFrozen(
        dialogs.map((dialog) => dialog.id),
        state.blockedByMe || state.blockedByPartner,
      );
      return state;
    });
  }

  async context(user: AuthUser, id: string): Promise<ChatContextResponseDto> {
    const state = await this.blockState(user.id, this.partnerId(user, id));
    const ref = parseChannelId(id)!;
    if (ref.subject === 'gathering') {
      const gathering = await this.gatherings.findOneBy({ id: ref.subjectId });
      if (!gathering) throw new AppException('CHAT_NOT_ALLOWED');
      return {
        type: 'gathering',
        id: gathering.id,
        title: gathering.title,
        available: gathering.status !== GatheringStatus.Deleted,
        isOwner: gathering.userId === user.id,
        ...state,
        exactLocation: null,
      };
    }
    const announcement = await this.announcements.findOne({
      where: { id: ref.subjectId },
      relations: { volunteerWhoComplete: true },
    });
    if (!announcement) throw new AppException('CHAT_NOT_ALLOWED');
    const open =
      announcement.userId === user.id ||
      (announcement.status === AnnouncementStatus.InProgress &&
        announcement.volunteerWhoComplete?.userId === user.id);
    return {
      type: 'announcement',
      id: announcement.id,
      title: announcement.title ?? '',
      available: ![
        AnnouncementStatus.Deleted,
        AnnouncementStatus.Hidden,
      ].includes(announcement.status),
      isOwner: announcement.userId === user.id,
      ...state,
      exactLocation: open
        ? { latitude: announcement.latitude, longitude: announcement.longitude }
        : null,
    };
  }

  /** Anyone signed in can ask the author about a gathering. */
  private async gatheringSubject(id: number, authorId: number) {
    const gathering = await this.gatherings.findOneBy({ id });
    if (
      !gathering ||
      gathering.status === GatheringStatus.Deleted ||
      gathering.userId !== authorId
    )
      throw new AppException('CHAT_NOT_ALLOWED');
    return {
      type: 'gathering' as const,
      id: gathering.id,
      title: gathering.title,
    };
  }

  private async announcementSubject(
    id: number,
    userId: number,
    partnerId: number,
  ) {
    const announcement = await this.announcements.findOneBy({ id });
    if (!announcement || !(await this.haveResponse(id, userId, partnerId)))
      throw new AppException('CHAT_NOT_ALLOWED');
    return {
      type: 'announcement' as const,
      id: announcement.id,
      title: announcement.title ?? '',
    };
  }

  /** The two users are the requester and the volunteer of a response to this announcement. */
  private haveResponse(
    announcementId: number,
    first: number,
    second: number,
  ): Promise<boolean> {
    return this.responses
      .createQueryBuilder('response')
      .innerJoin('response.volunteer', 'volunteer')
      .where('(response.announcementId = :id OR response.offerId = :id)', {
        id: announcementId,
      })
      .andWhere(
        `((response.requesterId = :first AND volunteer.userId = :second)
          OR (response.requesterId = :second AND volunteer.userId = :first))`,
        { first, second },
      )
      .getExists();
  }

  private partnerId(user: AuthUser, id: string): number {
    const ref = parseChannelId(id);
    if (!ref || !ref.userIds.includes(user.id))
      throw new AppException('CHAT_NOT_ALLOWED');
    return ref.userIds[0] === user.id ? ref.userIds[1] : ref.userIds[0];
  }

  private async blockState(
    userId: number,
    partnerId: number,
    manager?: EntityManager,
  ): Promise<{ blockedByMe: boolean; blockedByPartner: boolean }> {
    const blocks = manager ? manager.getRepository(ChatBlock) : this.blocks;
    return {
      blockedByMe: await blocks.existsBy({
        blockerId: userId,
        blockedId: partnerId,
      }),
      blockedByPartner: await blocks.existsBy({
        blockerId: partnerId,
        blockedId: userId,
      }),
    };
  }

  /** Looks through what the list shows: the short name, "#id" and the current title of the subject. The collation makes Cyrillic case-insensitive in a database with the "C" locale. */
  private async search(userId: number, text: string): Promise<string[]> {
    const like = `%${text.replace(/[\\%_]/g, '\\$&')}%`;
    const rows: { id: string }[] = await this.dialogs.query(
      `SELECT "dialog"."id" FROM "chat_dialogs" "dialog"
       JOIN "users" "partner" ON "partner"."id" =
         CASE WHEN "dialog"."first_user_id" = $1 THEN "dialog"."second_user_id" ELSE "dialog"."first_user_id" END
       LEFT JOIN "announcements" "a" ON "dialog"."subject" = 'announcement' AND "a"."id" = "dialog"."subject_id"
       LEFT JOIN "gatherings" "g" ON "dialog"."subject" = 'gathering' AND "g"."id" = "dialog"."subject_id"
       WHERE $1 IN ("dialog"."first_user_id", "dialog"."second_user_id")
         AND (concat("partner"."first_name", ' ', left("partner"."last_name", 1), '.') COLLATE "und-x-icu" ILIKE $2
           OR concat('#', "dialog"."subject_id", ' · ', coalesce("a"."title", "g"."title")) COLLATE "und-x-icu" ILIKE $2)
       ORDER BY "dialog"."created_at" DESC
       LIMIT ${MAX_SEARCH_MATCHES}`,
      [userId, like],
    );
    return rows.map((row) => row.id);
  }

  /** Dialogues opened before the index appeared (or after a database restore) are added once per start. */
  private ensureIndexed(): Promise<void> {
    this.indexing ??= this.gateway
      .allChannelIds()
      .then((ids) => this.index(ids))
      .catch((error) => {
        this.indexing = null;
        throw error;
      });
    return this.indexing;
  }

  private async index(ids: string[]): Promise<void> {
    for (const id of ids) {
      const ref = parseChannelId(id);
      if (!ref) continue;
      await this.dialogs.query(
        `INSERT INTO "chat_dialogs" ("id", "subject", "subject_id", "first_user_id", "second_user_id")
         SELECT $1, $2, $3, $4, $5
         WHERE (SELECT count(*) FROM "users" WHERE "id" IN ($4, $5)) = 2
         ON CONFLICT ("id") DO NOTHING`,
        [id, ref.subject, ref.subjectId, ...ref.userIds],
      );
    }
  }

  private toChatUser(
    user: Pick<User, 'id' | 'firstName' | 'lastName' | 'role'>,
  ): ChatUser {
    return {
      id: chatUserId(user.id),
      name: `${user.firstName} ${user.lastName.charAt(0)}.`,
      help_role: user.role,
    };
  }
}
