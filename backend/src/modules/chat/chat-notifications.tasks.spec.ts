import { loadAppConfig } from '../../config/app.config';
import { ChatDialog } from './entities/chat-dialog.entity';
import { ChatNotificationTasks } from './chat-notifications.tasks';

describe('ChatNotificationTasks (SRS 3.2.16.3 step 6)', () => {
  const config = loadAppConfig({ APP_URL: 'https://helpradar.test' });

  it('enqueues and delivers an offline email when recipient is eligible', async () => {
    const dialog = {
      id: 'announcement-1-2-3',
      lastNotifiedMessageId: null,
      lastNotifiedAt: null,
    } as ChatDialog;
    const manager: any = {
      findOne: jest.fn((_entity: unknown, options: any) => {
        if (options.where.id === dialog.id) return Promise.resolve(dialog);
        if (options.where.id === 2)
          return Promise.resolve({
            id: 2,
            firstName: 'Olena',
            lastName: 'Sender',
            email: 'olena@example.test',
          });
        return Promise.resolve({
          id: 3,
          firstName: 'Artem',
          lastName: 'Receiver',
          email: 'artem@example.test',
          isConfirmedEmail: true,
          emailNotificationsEnabled: true,
          preferredLanguage: 'en',
          blockedUntil: null,
          deletedAt: null,
        });
      }),
      update: jest.fn().mockResolvedValue({ affected: 1 }),
    };
    const dataSource: any = {
      transaction: jest.fn((fn: (m: any) => Promise<unknown>) => fn(manager)),
    };
    const gateway: any = {
      isConfigured: () => true,
      findOfflineUnreadCandidates: jest.fn().mockResolvedValue([
        {
          channelId: dialog.id,
          messageId: 'msg-1',
          senderStreamId: 'user-2',
          recipientStreamId: 'user-3',
          text: 'Hello there!',
          attachmentsCount: 0,
          createdAt: new Date(Date.now() - 20 * 60_000),
        },
      ]),
    };
    const mail: any = {
      enqueue: jest.fn().mockResolvedValue({ id: 'outbox-chat-1' }),
      deliver: jest.fn().mockResolvedValue(true),
    };

    const task = new ChatNotificationTasks(dataSource, gateway, mail, config);
    const sent = await task.sendOfflineNotifications();

    expect(sent).toBe(1);
    expect(manager.update).toHaveBeenCalledWith(
      ChatDialog,
      dialog.id,
      expect.objectContaining({ lastNotifiedMessageId: 'msg-1' }),
    );
    expect(mail.enqueue).toHaveBeenCalledWith(
      manager,
      expect.objectContaining({
        to: 'artem@example.test',
        subject: 'New message from Olena Sender',
      }),
      'chat-offline-message',
    );
    expect(mail.deliver).toHaveBeenCalledWith('outbox-chat-1');
  });

  it('skips silently when Stream is not configured', async () => {
    const gateway: any = {
      isConfigured: () => false,
      findOfflineUnreadCandidates: jest.fn(),
    };
    const task = new ChatNotificationTasks(
      {} as never,
      gateway,
      {} as never,
      config,
    );
    expect(await task.sendOfflineNotifications()).toBe(0);
    expect(gateway.findOfflineUnreadCandidates).not.toHaveBeenCalled();
  });
});
