import { Injectable } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import type { AuthUser } from '../auth/auth-user';
import { HelpResponse } from '../help/entities/help-response.entity';
import { User } from '../users/entities/user.entity';
import { isBlocked } from '../users/users.service';
import { channelId, chatUserId, parseChannelId } from './chat.constants';
import {
  ChatContextResponseDto,
  ChatSessionResponseDto,
  OpenChatResponseDto,
} from './dto/chat.response.dto';
import { OpenChatRequestDto } from './dto/open-chat.request.dto';
import { ChatUser, StreamGateway } from './stream-gateway.service';

/** SRS 3.2.16: dialogues between the two sides of a help response. */
@Injectable()
export class ChatService {
  constructor(
    @InjectRepository(Announcement)
    private readonly announcements: Repository<Announcement>,
    @InjectRepository(HelpResponse)
    private readonly responses: Repository<HelpResponse>,
    @InjectRepository(User) private readonly users: Repository<User>,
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
    const announcement = await this.announcements.findOneBy({
      id: dto.announcementId,
    });
    if (
      !announcement ||
      !(await this.haveResponse(announcement.id, user.id, partner.id))
    )
      throw new AppException('CHAT_NOT_ALLOWED');

    const id = channelId({
      subject: 'announcement',
      subjectId: announcement.id,
      userIds: [user.id, partner.id],
    });
    await this.gateway.openChannel({
      id,
      users: [this.toChatUser(user), this.toChatUser(partner)],
      createdBy: chatUserId(user.id),
      subject: {
        type: 'announcement',
        id: announcement.id,
        title: announcement.title ?? '',
      },
    });
    return { channelId: id };
  }

  async context(user: AuthUser, id: string): Promise<ChatContextResponseDto> {
    const ref = parseChannelId(id);
    if (!ref || !ref.userIds.includes(user.id))
      throw new AppException('CHAT_NOT_ALLOWED');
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
      exactLocation: open
        ? { latitude: announcement.latitude, longitude: announcement.longitude }
        : null,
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
