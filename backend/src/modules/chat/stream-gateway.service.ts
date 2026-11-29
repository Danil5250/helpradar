import { Inject, Injectable, Logger } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { StreamChat } from 'stream-chat';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import {
  CHAT_CHANNEL_TYPE,
  CHAT_FILE_EXTENSIONS,
  CHAT_IMAGE_EXTENSIONS,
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
@Injectable()
export class StreamGateway {
  private readonly logger = new Logger(StreamGateway.name);
  private client: StreamChat | null = null;
  private setup: Promise<void> | null = null;

  constructor(
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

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
      // without grants on the type itself, outsiders can neither read nor create dialogues
      await client.updateChannelType(CHAT_CHANNEL_TYPE, {
        grants: { user: [] },
      });
    }
    await client.updateAppSettings({
      image_upload_config: {
        allowed_file_extensions: CHAT_IMAGE_EXTENSIONS,
        size_limit: MAX_CHAT_FILE_BYTES,
      },
      file_upload_config: {
        allowed_file_extensions: [
          ...CHAT_IMAGE_EXTENSIONS,
          ...CHAT_FILE_EXTENSIONS,
        ],
        size_limit: MAX_CHAT_FILE_BYTES,
      },
    });
  }
}
