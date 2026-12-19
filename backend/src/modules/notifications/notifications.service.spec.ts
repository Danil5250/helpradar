import { loadAppConfig } from '../../config/app.config';
import { User } from '../users/entities/user.entity';
import { Notification } from './entities/notification.entity';
import { NotificationsService } from './notifications.service';
import { newResponseTemplate } from './notifications.templates';

describe('NotificationsService', () => {
  const config = loadAppConfig({ APP_URL: 'https://helpradar.test' });

  function setup(user: Partial<User> | null = {}) {
    const savedNotifications: any[] = [];
    const repo: any = {
      find: jest.fn().mockResolvedValue([]),
      count: jest.fn().mockResolvedValue(2),
      update: jest.fn().mockResolvedValue({ affected: 1 }),
      delete: jest.fn().mockResolvedValue({ affected: 3 }),
    };
    const mail: any = {
      enqueue: jest.fn().mockResolvedValue({ id: 'outbox-1' }),
      deliver: jest.fn().mockResolvedValue(true),
    };
    const manager: any = {
      findOne: jest.fn().mockResolvedValue(
        user === null
          ? null
          : {
              id: 5,
              firstName: 'Olena',
              email: 'olena@example.test',
              isConfirmedEmail: true,
              emailNotificationsEnabled: true,
              preferredLanguage: 'uk',
              deletedAt: null,
              ...user,
            },
      ),
      create: jest.fn((_entity: unknown, data: unknown) => data),
      save: jest.fn((_entity: unknown, data: unknown) => {
        savedNotifications.push(data);
        return Promise.resolve({ id: 1, ...(data as object) });
      }),
    };
    const service = new NotificationsService(repo, mail, config);
    return { service, repo, mail, manager, savedNotifications };
  }

  it('creates an in-app notification and enqueues an email in the user preferred language', async () => {
    const { service, mail, manager, savedNotifications } = setup({
      preferredLanguage: 'en',
      emailNotificationsEnabled: true,
    });
    const tpl = newResponseTemplate({
      actorName: 'Ivan Petrenko',
      title: 'Water delivery',
      kind: 'request_response',
      link: '/main/announcement/12',
    });

    const outboxId = await service.notify(manager, {
      userId: 5,
      type: 'new_response',
      ...tpl,
    });

    expect(outboxId).toBe('outbox-1');
    expect(savedNotifications).toHaveLength(1);
    expect(savedNotifications[0]).toMatchObject({
      userId: 5,
      type: 'new_response',
      titleUk: 'Новий відгук на вашу заявку',
      titleEn: 'New response to your help request',
      link: '/main/announcement/12',
    });
    expect(mail.enqueue).toHaveBeenCalledWith(
      manager,
      expect.objectContaining({
        to: 'olena@example.test',
        subject: 'New response to your help request',
      }),
      'new_response',
    );
  });

  it('skips email when emailNotificationsEnabled is false unless mandatoryEmail is true', async () => {
    const { service, mail, manager, savedNotifications } = setup({
      emailNotificationsEnabled: false,
    });
    const tpl = newResponseTemplate({
      actorName: 'Ivan',
      title: 'Help',
      kind: 'request_response',
      link: '/main/announcement/1',
    });

    const first = await service.notify(manager, {
      userId: 5,
      type: 'new_response',
      ...tpl,
    });
    expect(first).toBeNull();
    expect(savedNotifications).toHaveLength(1);
    expect(mail.enqueue).not.toHaveBeenCalled();

    const second = await service.notify(manager, {
      userId: 5,
      type: 'new_response',
      mandatoryEmail: true,
      ...tpl,
    });
    expect(second).toBe('outbox-1');
    expect(mail.enqueue).toHaveBeenCalledTimes(1);
  });

  it('does nothing for deleted or missing users', async () => {
    const { service, mail, manager, savedNotifications } = setup({
      deletedAt: new Date(),
    });
    const tpl = newResponseTemplate({
      actorName: 'Ivan',
      title: 'Help',
      kind: 'request_response',
      link: '/main/announcement/1',
    });
    expect(
      await service.notify(manager, {
        userId: 5,
        type: 'new_response',
        ...tpl,
      }),
    ).toBeNull();
    expect(savedNotifications).toHaveLength(0);
    expect(mail.enqueue).not.toHaveBeenCalled();
  });

  it('marks one or all notifications as read and returns updated count', async () => {
    const { service, repo } = setup();
    expect(await service.markRead(5, 10)).toEqual({ unreadCount: 2 });
    expect(repo.update).toHaveBeenCalled();
    expect(await service.markAllRead(5)).toEqual({ unreadCount: 0 });
  });

  it('paginates notifications with hasMore flag', async () => {
    const { service, repo } = setup();
    const rows = Array.from({ length: 21 }, (_, idx) => ({
      id: idx + 1,
      type: 'new_response',
      titleUk: 'T',
      titleEn: 'T',
      bodyUk: 'B',
      bodyEn: 'B',
      link: '/main',
      readAt: null,
      createdAt: new Date('2026-12-19T00:00:00Z'),
    })) as Notification[];
    repo.find.mockResolvedValue(rows);

    const page = await service.listForUser(5, { page: 1, unreadOnly: true });
    expect(page.items).toHaveLength(20);
    expect(page.hasMore).toBe(true);
    expect(page.unreadCount).toBe(2);
  });

  it('delivers queued outbox IDs safely even when one fails', async () => {
    const { service, mail } = setup();
    mail.deliver
      .mockRejectedValueOnce(new Error('smtp down'))
      .mockResolvedValueOnce(true);

    await expect(
      service.deliverAll(['id-1', null, undefined, 'id-2']),
    ).resolves.toBeUndefined();
    expect(mail.deliver).toHaveBeenCalledTimes(2);
  });
});
