import { Inject, Injectable, Logger } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { StreamChat } from 'stream-chat';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import {
  CHAT_CHANNEL_TYPE,
  CHAT_MEMBER_GRANTS,
  CHATS_PAGE_SIZE,
  CHAT_FILE_EXTENSIONS,
  CHAT_FILE_TYPES,
  CHAT_IMAGE_EXTENSIONS,
  CHAT_IMAGE_TYPES,
  CHAT_TOKEN_TTL_SECONDS,
  MAX_CHAT_FILE_BYTES,
  MAX_MESSAGE_LENGTH,
} from './chat.constants';

export interface ChatUser {
  id: string;
  name: string;
  help_role: string;
}

export interface ChatChannel {
  id: string;
  users: [ChatUser, ChatUser];
  createdBy: string;
  subject: { type: string; id: number; title: string };
}

/** Everything that talks to Stream. The secret never leaves the server: browsers only get user tokens. */
export interface StoredMessage {
  id: string;
  channelId: string;
  /** Stream user id (user-N). */
  userId: string;
  text: string;
  type: string;
  deleted: boolean;
  attachments: Array<{ type: string; name: string; url: string }>;
  createdAt: Date;
}

const isNotFound = (error: unknown): boolean => {
  const failure = error as { status?: number; response?: { status?: number } };
  return failure?.status === 404 || failure?.response?.status === 404;
};

export interface OfflineUnreadCandidate {
  channelId: string;
  messageId: string;
  senderStreamId: string;
  recipientStreamId: string;
  text: string;
  attachmentsCount: number;
  createdAt: Date;
}

@Injectable()
export class StreamGateway {
  private readonly logger = new Logger(StreamGateway.name);
  private client: StreamChat | null = null;
  private setup: Promise<void> | null = null;

  constructor(
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  isConfigured(): boolean {
    return Boolean(this.config.stream.apiKey && this.config.stream.apiSecret);
  }

  async createSession(user: ChatUser) {
    return this.run(async (client) => {
      await client.upsertUser(user as never);
      const now = Math.floor(Date.now() / 1000);
      return {
        apiKey: this.config.stream.apiKey,
        baseUrl: this.config.stream.baseUrl || null,
        userId: user.id,
        token: client.createToken(
          user.id,
          now + CHAT_TOKEN_TTL_SECONDS,
          // tolerate a small difference between the clocks of the servers
          now - 60,
        ),
      };
    });
  }

  async openChannel(channel: ChatChannel): Promise<void> {
    await this.run(async (client) => {
      await client.upsertUsers(channel.users as never);
      const subject = {
        subject_type: channel.subject.type,
        subject_id: channel.subject.id,
        subject_title: channel.subject.title,
      };
      const remote = client.channel(CHAT_CHANNEL_TYPE, channel.id, {
        ...subject,
        members: channel.users.map((user) => user.id),
        created_by_id: channel.createdBy,
      } as never);
      await remote.create();
      await remote.updatePartial({ set: subject as never });
    });
  }

  /** A message as stored in Stream, or null when there is no such message. */
  async getMessage(id: string): Promise<StoredMessage | null> {
    return this.run(async (client) => {
      try {
        const { message } = await client.getMessage(id);
        const [type, channelId] = (message.cid ?? '').split(':');
        if (type !== CHAT_CHANNEL_TYPE || !channelId) return null;
        return {
          id: message.id,
          channelId,
          userId: message.user?.id ?? '',
          text: message.text ?? '',
          type: message.type ?? 'regular',
          deleted: !!message.deleted_at || message.type === 'deleted',
          attachments: (message.attachments ?? []).map((item) => ({
            type: item.type ?? 'file',
            name: item.title ?? item.fallback ?? '',
            url: item.image_url ?? item.asset_url ?? item.thumb_url ?? '',
          })),
          createdAt: message.created_at
            ? new Date(message.created_at as string)
            : new Date(),
        };
      } catch (error) {
        if (isNotFound(error)) return null;
        throw error;
      }
    });
  }

  /** Removes a message for everybody (an administrator's decision); a missing message counts as removed. */
  async deleteMessage(id: string): Promise<void> {
    await this.run(async (client) => {
      try {
        await client.deleteMessage(id);
      } catch (error) {
        if (!isNotFound(error)) throw error;
      }
    });
  }

  /** Nobody can write, react or call in a frozen dialogue; only the API can freeze and unfreeze it. */
  async setFrozen(ids: string[], frozen: boolean): Promise<void> {
    await this.run(async (client) => {
      for (const id of ids)
        await client.channel(CHAT_CHANNEL_TYPE, id).updatePartial({
          set: {
            frozen,
            // a frozen channel still lets people edit old messages, which would carry new text past a block
            config_overrides: frozen
              ? { grants: { channel_member: ['!update-message-owner'] } }
              : {},
          },
        } as never);
    });
  }

  /** Ids of the dialogues of the user, the latest message first; `ids` narrows them down. */
  async listChannels(
    userId: string,
    options: { ids?: string[]; unread: boolean; page: number },
  ): Promise<{ ids: string[]; hasMore: boolean }> {
    return this.run(async (client) => {
      const channels = await client.queryChannelsRequest(
        {
          type: CHAT_CHANNEL_TYPE,
          members: { $in: [userId] },
          ...(options.ids ? { id: { $in: options.ids } } : {}),
          ...(options.unread ? { has_unread: true } : {}),
        } as never,
        [{ last_message_at: -1 }, { created_at: -1 }],
        {
          user_id: userId,
          state: false,
          watch: false,
          presence: false,
          limit: CHATS_PAGE_SIZE,
          offset: (options.page - 1) * CHATS_PAGE_SIZE,
        },
      );
      return {
        ids: channels.map(({ channel }) => channel.id),
        hasMore: channels.length === CHATS_PAGE_SIZE,
      };
    });
  }

  /** Every dialogue of the application, for rebuilding the index in the database. */
  async allChannelIds(): Promise<string[]> {
    return this.run(async (client) => {
      const ids: string[] = [];
      for (;;) {
        const channels = await client.queryChannelsRequest(
          { type: CHAT_CHANNEL_TYPE },
          [{ created_at: 1 }],
          {
            state: false,
            watch: false,
            presence: false,
            limit: CHATS_PAGE_SIZE,
            offset: ids.length,
          },
        );
        ids.push(...channels.map(({ channel }) => channel.id));
        if (channels.length < CHATS_PAGE_SIZE) return ids;
      }
    });
  }

  /**
   * SRS 3.2.16.3 step 6: returns recent dialogues whose latest unread message belongs to a
   * recipient who has been offline for at least `offlineThresholdMs`.
   */
  async findOfflineUnreadCandidates(
    offlineThresholdMs = 15 * 60_000,
    now = Date.now(),
  ): Promise<OfflineUnreadCandidate[]> {
    if (!this.isConfigured()) return [];
    const lookbackIso = new Date(now - 24 * 60 * 60_000).toISOString();
    return this.run(async (client) => {
      const response = await client.queryChannelsRequest(
        {
          type: CHAT_CHANNEL_TYPE,
          last_message_at: { $gte: lookbackIso },
        } as never,
        [{ last_message_at: -1 }],
        {
          state: true,
          message_limit: 1,
          watch: false,
          presence: false,
          limit: 30,
        },
      );
      const candidates: OfflineUnreadCandidate[] = [];
      for (const entry of response) {
        const channelId = entry.channel?.id;
        const latest = entry.messages?.[entry.messages.length - 1];
        if (
          !channelId ||
          !latest ||
          latest.deleted_at ||
          latest.type === 'deleted'
        )
          continue;
        const senderStreamId = latest.user?.id;
        const createdAt = latest.created_at
          ? new Date(String(latest.created_at))
          : null;
        if (!senderStreamId || !createdAt) continue;

        const members = entry.members ?? [];
        const recipient = members.find((m) => m.user_id !== senderStreamId);
        if (!recipient?.user_id) continue;

        const readState = (entry.read ?? []).find(
          (r) => r.user?.id === recipient.user_id,
        );
        const lastRead = readState?.last_read
          ? new Date(String(readState.last_read))
          : null;
        if (lastRead && lastRead.getTime() >= createdAt.getTime()) continue;

        const online = Boolean(recipient.user?.online);
        const lastActiveMs = recipient.user?.last_active
          ? Date.parse(String(recipient.user.last_active))
          : 0;
        if (online) continue;
        if (
          Number.isFinite(lastActiveMs) &&
          lastActiveMs > 0 &&
          now - lastActiveMs < offlineThresholdMs
        ) {
          continue;
        }
        // also wait for message age itself >= 15 min when recipient has never been active
        if (
          (!lastActiveMs || !Number.isFinite(lastActiveMs)) &&
          now - createdAt.getTime() < offlineThresholdMs
        ) {
          continue;
        }

        candidates.push({
          channelId,
          messageId: latest.id,
          senderStreamId,
          recipientStreamId: recipient.user_id,
          text: latest.text ?? '',
          attachmentsCount: (latest.attachments ?? []).length,
          createdAt,
        });
      }
      return candidates;
    });
  }

  private async run<T>(work: (client: StreamChat) => Promise<T>): Promise<T> {
    const { apiKey, apiSecret, baseUrl } = this.config.stream;
    if (!apiKey || !apiSecret) throw new AppException('CHAT_UNAVAILABLE');
    try {
      if (!this.client) {
        this.client = new StreamChat(apiKey, apiSecret, { timeout: 10_000 });
        if (baseUrl) this.client.setBaseURL(baseUrl);
      }
      this.setup ??= this.configure(this.client);
      await this.setup;
      return await work(this.client);
    } catch (error) {
      // a failed set-up is tried again with the next request
      this.setup = null;
      this.logger.error(`Stream: ${(error as Error).message}`);
      throw new AppException('CHAT_UNAVAILABLE');
    }
  }

  private async configure(client: StreamChat): Promise<void> {
    const types = await client.listChannelTypes();
    if (!(CHAT_CHANNEL_TYPE in types.channel_types)) {
      await client.createChannelType({
        name: CHAT_CHANNEL_TYPE,
        max_message_length: MAX_MESSAGE_LENGTH,
        typing_events: true,
        read_events: true,
        connect_events: true,
        reactions: true,
        quotes: true,
        replies: true,
        search: true,
        uploads: true,
        commands: [],
      });
    }
    // outsiders can neither read nor create dialogues; participants get an explicit list of rights
    await client.updateChannelType(CHAT_CHANNEL_TYPE, {
      grants: { user: [], channel_member: CHAT_MEMBER_GRANTS },
    });
    await client.updateAppSettings({
      image_upload_config: {
        allowed_file_extensions: CHAT_IMAGE_EXTENSIONS,
        allowed_mime_types: CHAT_IMAGE_TYPES,
        size_limit: MAX_CHAT_FILE_BYTES,
      },
      file_upload_config: {
        allowed_file_extensions: [
          ...CHAT_IMAGE_EXTENSIONS,
          ...CHAT_FILE_EXTENSIONS,
        ],
        allowed_mime_types: [...CHAT_IMAGE_TYPES, ...CHAT_FILE_TYPES],
        size_limit: MAX_CHAT_FILE_BYTES,
      },
    });
  }
}
