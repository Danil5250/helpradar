import { Injectable } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { EntityManager, Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import type { AuthUser } from '../auth/auth-user';
import { ChatDialog } from '../chat/entities/chat-dialog.entity';
import { StreamGateway } from '../chat/stream-gateway.service';
import { ReportedMessage } from './entities/reported-message.entity';

const STREAM_USER = /^user-(\d+)$/;

/** Chat messages that were reported: checks who reports, keeps a copy and removes them on decision. */
@Injectable()
export class ReportedMessagesService {
  constructor(
    @InjectRepository(ReportedMessage)
    private readonly messages: Repository<ReportedMessage>,
    @InjectRepository(ChatDialog)
    private readonly dialogs: Repository<ChatDialog>,
    private readonly gateway: StreamGateway,
  ) {}

  /**
   * Only a participant of the dialogue reports a message of the other participant. Returns the id of
   * the stored copy, which complaints point at.
   */
  async capture(reporter: AuthUser, streamMessageId: string): Promise<number> {
    const message = await this.gateway.getMessage(streamMessageId);
    const authorId = Number(STREAM_USER.exec(message?.userId ?? '')?.[1]);
    if (!message || message.deleted || message.type !== 'regular' || !authorId)
      throw new AppException('COMPLAINT_TARGET_UNAVAILABLE');
    const dialog = await this.dialogs.findOneBy({ id: message.channelId });
    const members = dialog ? [dialog.firstUserId, dialog.secondUserId] : [];
    if (!members.includes(reporter.id) || !members.includes(authorId))
      throw new AppException('COMPLAINT_TARGET_UNAVAILABLE');
    if (authorId === reporter.id)
      throw new AppException('COMPLAINT_OWN_TARGET');

    // the first report keeps the copy; later reports of the same message point at it
    await this.messages
      .createQueryBuilder()
      .insert()
      .values({
        streamMessageId: message.id,
        channelId: message.channelId,
        authorId,
        text: message.text.slice(0, 5000),
        attachments: message.attachments,
        sentAt: message.createdAt,
      })
      .orIgnore()
      .execute();
    const stored = await this.messages.findOneByOrFail({
      streamMessageId: message.id,
    });
    return stored.id;
  }

  /** Removes the message from the chat for both people (moderation decision "delete"). */
  async remove(manager: EntityManager, id: number): Promise<void> {
    const stored = await manager.findOneByOrFail(ReportedMessage, { id });
    await manager.update(ReportedMessage, id, { deletedAt: new Date() });
    // last: if Stream fails, the transaction is rolled back and the decision can be repeated
    await this.gateway.deleteMessage(stored.streamMessageId);
  }
}
