import { AuthUser } from '../auth/auth-user';
import { ComplaintTargetType } from '../complaints/complaint.types';
import { Role } from '../users/enums/role.enum';
import { allowedDecisions, ModerationService } from './moderation.service';

describe('allowedDecisions', () => {
  const of = (type: ComplaintTargetType, status: string, available = true) =>
    allowedDecisions({ type, status, available });

  it('offers hide, delete and changes for visible content and restore for hidden content', () => {
    expect(of(ComplaintTargetType.Announcement, 'Active')).toEqual([
      'approve',
      'hide',
      'delete',
      'request_changes',
    ]);
    expect(of(ComplaintTargetType.Gathering, 'Hidden')).toEqual([
      'approve',
      'restore',
      'delete',
    ]);
  });

  it('only hides or restores reviews and only dismisses complaints about users', () => {
    expect(of(ComplaintTargetType.Comment, 'Visible')).toEqual([
      'approve',
      'hide',
    ]);
    expect(of(ComplaintTargetType.Comment, 'Hidden')).toEqual([
      'approve',
      'restore',
    ]);
    expect(of(ComplaintTargetType.User, 'Active')).toEqual(['approve']);
  });

  it('dismisses a complaint about a chat message or deletes the message', () => {
    expect(of(ComplaintTargetType.Message, 'Visible')).toEqual([
      'approve',
      'delete',
    ]);
    expect(of(ComplaintTargetType.Message, 'Deleted', false)).toEqual([]);
  });

  it('offers nothing for deleted objects', () => {
    expect(of(ComplaintTargetType.Announcement, 'Deleted', false)).toEqual([]);
  });
});

describe('ModerationService.decide', () => {
  const admin: AuthUser = {
    id: 1,
    email: 'admin',
    firstName: 'Admin',
    lastName: 'One',
    role: Role.Administrator,
    isConfirmedEmail: true,
    sessionId: 's',
    adminVerified: true,
  };

  it('refuses a decision while another administrator holds the item', async () => {
    const manager = {
      query: jest
        .fn()
        // the lock is not taken: another administrator holds it
        .mockResolvedValueOnce([])
        .mockResolvedValueOnce([
          {
            target_type: 'Announcement',
            target_id: 7,
            admin_id: 2,
            admin_name: 'Admin Two',
            locked_until: new Date(Date.now() + 600_000),
          },
        ]),
      update: jest.fn(),
    };
    const targets = { summary: jest.fn() };
    const audit = { log: jest.fn() };
    const service = new ModerationService(
      {
        manager,
        transaction: async (work: (m: typeof manager) => unknown) =>
          work(manager),
      } as never,
      targets as never,
      audit as never,
      {} as never,
      {} as never,
    );
    await expect(
      service.decide(
        admin,
        ComplaintTargetType.Announcement,
        7,
        'hide',
        'Offensive text',
      ),
    ).rejects.toMatchObject({ code: 'MODERATION_LOCKED' });
    expect(targets.summary).not.toHaveBeenCalled();
    expect(manager.update).not.toHaveBeenCalled();
    expect(audit.log).not.toHaveBeenCalled();
  });

  it('refuses a decision that does not fit the current state', async () => {
    const manager = {
      query: jest.fn().mockResolvedValueOnce([{ admin_id: 1 }]),
      update: jest.fn(),
    };
    const targets = {
      summary: jest.fn().mockResolvedValue({
        type: ComplaintTargetType.Announcement,
        id: 7,
        status: 'Active',
        available: true,
      }),
    };
    const service = new ModerationService(
      {
        manager,
        transaction: async (work: (m: typeof manager) => unknown) =>
          work(manager),
      } as never,
      targets as never,
      { log: jest.fn() } as never,
      {} as never,
      {} as never,
    );
    await expect(
      service.decide(
        admin,
        ComplaintTargetType.Announcement,
        7,
        'restore',
        null,
      ),
    ).rejects.toMatchObject({ code: 'MODERATION_ACTION_UNAVAILABLE' });
    expect(manager.update).not.toHaveBeenCalled();
  });
});
