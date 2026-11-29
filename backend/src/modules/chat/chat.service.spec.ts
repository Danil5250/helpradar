import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import { Role } from '../users/enums/role.enum';
import { channelId, parseChannelId } from './chat.constants';
import { ChatService } from './chat.service';

describe('ChatService', () => {
  let service: ChatService;
  let gateway: any;
  let query: any;
  let announcement: any;
  let partner: any;
  let gathering: any;
  let dialogs: any;
  let manager: any;
  let blocks: string[];
  const hasBlock = async (key: any) =>
    blocks.includes(`${key.blockerId}-${key.blockedId}`);
  const user: any = {
    id: 9,
    firstName: 'Taras',
    lastName: 'Test',
    role: Role.Volunteer,
  };
  beforeEach(() => {
    announcement = {
      id: 7,
      userId: 2,
      title: 'Medicines',
      status: AnnouncementStatus.InProgress,
      latitude: 50,
      longitude: 36,
      volunteerWhoComplete: { userId: 9 },
    };
    partner = {
      id: 2,
      firstName: 'Maria',
      lastName: 'Test',
      role: Role.PersonInNeed,
      blockedUntil: null,
    };
    gathering = { id: 4, userId: 2, title: 'A car', status: 'Active' };
    query = {
      innerJoin: jest.fn().mockReturnThis(),
      where: jest.fn().mockReturnThis(),
      andWhere: jest.fn().mockReturnThis(),
      getExists: jest.fn().mockResolvedValue(true),
    };
    blocks = [];
    dialogs = {
      existsBy: jest.fn(async () => false),
      query: jest.fn(async () => []),
    };
    manager = {
      query: jest.fn(),
      getRepository: () => ({ existsBy: hasBlock }),
      upsert: async (_type: unknown, key: any) =>
        blocks.push(`${key.blockerId}-${key.blockedId}`),
      delete: async (_type: unknown, key: any) => {
        blocks = blocks.filter(
          (item) => item !== `${key.blockerId}-${key.blockedId}`,
        );
      },
      findBy: async () => [
        { id: 'announcement-7-2-9' },
        { id: 'gathering-4-2-9' },
      ],
    };
    gateway = {
      setFrozen: jest.fn(),
      listChannels: jest.fn(async () => ({ ids: ['x'], hasMore: false })),
      allChannelIds: jest.fn(async () => ['announcement-7-2-9', 'strange']),
      createSession: jest.fn().mockResolvedValue({ token: 'token' }),
      openChannel: jest.fn(),
    };
    service = new ChatService(
      {
        findOneBy: async () => announcement,
        findOne: async () => announcement,
      } as never,
      { createQueryBuilder: () => query } as never,
      { findOneBy: async () => partner } as never,
      { findOneBy: async () => gathering } as never,
      dialogs,
      { existsBy: hasBlock } as never,
      { transaction: async (work: any) => work(manager) } as never,
      gateway,
    );
  });

  it('never sends contacts or full last names to the chat service', async () => {
    await service.session(user);
    expect(gateway.createSession).toHaveBeenCalledWith({
      id: 'user-9',
      name: 'Taras T.',
      help_role: Role.Volunteer,
    });
  });

  it('opens one dialogue for both sides of a help response', async () => {
    expect(await service.open(user, { announcementId: 7, userId: 2 })).toEqual({
      channelId: 'announcement-7-2-9',
    });
    expect(gateway.openChannel.mock.calls[0][0]).toMatchObject({
      id: 'announcement-7-2-9',
      createdBy: 'user-9',
      subject: { type: 'announcement', id: 7, title: 'Medicines' },
    });
  });

  it('refuses strangers, oneself, blocked and missing users', async () => {
    const open = () => service.open(user, { announcementId: 7, userId: 2 });
    query.getExists.mockResolvedValueOnce(false);
    await expect(open()).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
    partner.blockedUntil = new Date('2100-01-01');
    await expect(open()).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
    partner = { ...partner, blockedUntil: null, id: user.id };
    await expect(open()).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
    partner = null;
    await expect(open()).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
    expect(gateway.openChannel).not.toHaveBeenCalled();
  });

  it('shows the exact place only to the author and the confirmed volunteer', async () => {
    const id = 'announcement-7-2-9';
    expect((await service.context(user, id)).exactLocation).toEqual({
      latitude: 50,
      longitude: 36,
    });
    announcement.volunteerWhoComplete = { userId: 5 };
    expect((await service.context(user, id)).exactLocation).toBeNull();
    expect((await service.context(partner, id)).exactLocation).not.toBeNull();
    await expect(service.context({ ...user, id: 3 }, id)).rejects.toMatchObject(
      { code: 'CHAT_NOT_ALLOWED' },
    );
  });

  it('lets anyone ask the author of a gathering, and only the author', async () => {
    query.getExists.mockResolvedValue(false);
    const ask = () => service.open(user, { gatheringId: 4, userId: 2 });
    expect(await ask()).toEqual({ channelId: 'gathering-4-2-9' });
    expect(await service.context(user, 'gathering-4-2-9')).toMatchObject({
      type: 'gathering',
      isOwner: false,
      exactLocation: null,
    });
    gathering.userId = 5;
    await expect(ask()).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
    gathering = { ...gathering, userId: 2, status: 'Deleted' };
    await expect(ask()).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
  });

  it('blocks every dialogue of the pair for both sides until both have unblocked', async () => {
    const id = 'announcement-7-2-9';
    dialogs.existsBy.mockResolvedValue(true);
    const ids = [id, 'gathering-4-2-9'];
    expect(await service.setBlocked(user, id, true)).toEqual({
      blockedByMe: true,
      blockedByPartner: false,
    });
    expect(gateway.setFrozen).toHaveBeenLastCalledWith(ids, true);
    expect(await service.context(partner, id)).toMatchObject({
      blockedByMe: false,
      blockedByPartner: true,
    });
    await service.setBlocked(partner, id, true);
    await service.setBlocked(user, id, false);
    expect(gateway.setFrozen).toHaveBeenLastCalledWith(ids, true);
    await service.setBlocked(partner, id, false);
    expect(gateway.setFrozen).toHaveBeenLastCalledWith(ids, false);
    await expect(
      service.setBlocked({ ...user, id: 3 }, id, true),
    ).rejects.toMatchObject({ code: 'CHAT_NOT_ALLOWED' });
  });

  it('does not let a block be avoided through a new dialogue', async () => {
    const open = () => service.open(user, { announcementId: 7, userId: 2 });
    blocks = ['2-9'];
    await expect(open()).rejects.toMatchObject({ code: 'CHAT_BLOCKED' });
    blocks = ['9-2'];
    await expect(open()).rejects.toMatchObject({ code: 'CHAT_BLOCKED' });
    dialogs.existsBy.mockResolvedValue(true);
    expect(await open()).toEqual({ channelId: 'announcement-7-2-9' });
    expect(gateway.openChannel).not.toHaveBeenCalled();
  });

  it('searches and filters on the server', async () => {
    expect(await service.list(user, {})).toEqual({
      ids: ['x'],
      hasMore: false,
    });
    expect(gateway.listChannels).toHaveBeenLastCalledWith('user-9', {
      ids: undefined,
      unread: false,
      page: 1,
    });
    expect(await service.list(user, { search: '50%_' })).toEqual({
      ids: [],
      hasMore: false,
    });
    expect(dialogs.query.mock.calls.at(-1)[1]).toEqual([9, '%50\\%\\_%']);
    dialogs.query.mockResolvedValueOnce([{ id: 'a' }]);
    await service.list(user, { search: 'a', unread: 'true', page: 2 });
    expect(gateway.listChannels).toHaveBeenLastCalledWith('user-9', {
      ids: ['a'],
      unread: true,
      page: 2,
    });
    expect(gateway.allChannelIds).toHaveBeenCalledTimes(1);
  });

  it('builds and parses channel ids', () => {
    const ref = { subject: 'announcement', subjectId: 7 } as const;
    expect(channelId({ ...ref, userIds: [9, 2] })).toBe('announcement-7-2-9');
    expect(parseChannelId('announcement-7-2-9')).toEqual({
      ...ref,
      userIds: [2, 9],
    });
    for (const id of ['', 'announcement-7-2', 'other-7-2-9', 'x'])
      expect(parseChannelId(id)).toBeNull();
  });
});
