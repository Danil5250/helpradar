import { AuthUser } from '../auth/auth-user';
import { Role } from '../users/enums/role.enum';
import { ReportedMessage } from './entities/reported-message.entity';
import { ReportedMessagesService } from './reported-messages.service';

describe('ReportedMessagesService', () => {
  const reporter = { id: 2, role: Role.Volunteer } as AuthUser;
  const message = {
    id: 'm-1',
    channelId: 'gathering-5-2-9',
    userId: 'user-9',
    text: 'Send me your card number',
    type: 'regular',
    deleted: false,
    attachments: [{ type: 'image', name: 'a.png', url: 'https://cdn/a.png' }],
    createdAt: new Date('2026-12-01T10:00:00Z'),
  };
  let gateway: { getMessage: jest.Mock; deleteMessage: jest.Mock };
  let dialogs: { findOneBy: jest.Mock };
  let insert: { values: jest.Mock; orIgnore: jest.Mock; execute: jest.Mock };
  let messages: { createQueryBuilder: jest.Mock; findOneByOrFail: jest.Mock };
  let service: ReportedMessagesService;

  beforeEach(() => {
    gateway = {
      getMessage: jest.fn(async () => ({ ...message })),
      deleteMessage: jest.fn(async () => undefined),
    };
    dialogs = {
      findOneBy: jest.fn(async () => ({ firstUserId: 2, secondUserId: 9 })),
    };
    insert = {
      values: jest.fn(() => insert),
      orIgnore: jest.fn(() => insert),
      execute: jest.fn(),
    };
    messages = {
      createQueryBuilder: jest.fn(() => ({ insert: () => insert })),
      findOneByOrFail: jest.fn(async () => ({ id: 4 })),
    };
    service = new ReportedMessagesService(
      messages as never,
      dialogs as never,
      gateway as never,
    );
  });

  it('keeps a copy of the message of the other participant', async () => {
    await expect(service.capture(reporter, 'm-1')).resolves.toBe(4);
    expect(dialogs.findOneBy).toHaveBeenCalledWith({ id: 'gathering-5-2-9' });
    expect(insert.values).toHaveBeenCalledWith(
      expect.objectContaining({
        streamMessageId: 'm-1',
        authorId: 9,
        text: 'Send me your card number',
      }),
    );
    // a second report of the same message reuses the stored copy
    expect(insert.orIgnore).toHaveBeenCalled();
  });

  it('refuses outsiders, own, missing and deleted messages', async () => {
    const unavailable = { code: 'COMPLAINT_TARGET_UNAVAILABLE' };
    await expect(
      service.capture({ ...reporter, id: 3 }, 'm-1'),
    ).rejects.toMatchObject(unavailable);
    await expect(
      service.capture({ ...reporter, id: 9 }, 'm-1'),
    ).rejects.toMatchObject({ code: 'COMPLAINT_OWN_TARGET' });
    gateway.getMessage.mockResolvedValueOnce(null);
    await expect(service.capture(reporter, 'm-1')).rejects.toMatchObject(
      unavailable,
    );
    gateway.getMessage.mockResolvedValueOnce({ ...message, deleted: true });
    await expect(service.capture(reporter, 'm-1')).rejects.toMatchObject(
      unavailable,
    );
    gateway.getMessage.mockResolvedValueOnce({ ...message, type: 'system' });
    await expect(service.capture(reporter, 'm-1')).rejects.toMatchObject(
      unavailable,
    );
    dialogs.findOneBy.mockResolvedValueOnce(null);
    await expect(service.capture(reporter, 'm-1')).rejects.toMatchObject(
      unavailable,
    );
    expect(insert.execute).not.toHaveBeenCalled();
  });

  it('removes the message from the chat on a "delete" decision', async () => {
    const manager = {
      findOneByOrFail: jest.fn(async () => ({ id: 4, streamMessageId: 'm-1' })),
      update: jest.fn(),
    };
    await service.remove(manager as never, 4);
    expect(manager.update).toHaveBeenCalledWith(ReportedMessage, 4, {
      deletedAt: expect.any(Date),
    });
    expect(gateway.deleteMessage).toHaveBeenCalledWith('m-1');
  });
});
