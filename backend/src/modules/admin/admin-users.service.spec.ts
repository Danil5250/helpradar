import { AuthUser } from '../auth/auth-user';
import { Role } from '../users/enums/role.enum';
import { AdminUsersService, PERMANENT_BLOCK } from './admin-users.service';

describe('AdminUsersService', () => {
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
  let users: Record<number, Record<string, any>>;
  let manager: Record<string, jest.Mock>;
  let sessions: { revokeAllForUser: jest.Mock };
  let audit: { log: jest.Mock };
  let service: AdminUsersService;

  beforeEach(() => {
    users = {
      1: {
        id: 1,
        firstName: 'Admin',
        lastName: 'One',
        email: 'admin',
        role: Role.Administrator,
        isConfirmedEmail: true,
        blockedUntil: null,
        deletedAt: null,
      },
      2: {
        id: 2,
        firstName: 'Olena',
        lastName: 'K',
        email: 'olena@example.test',
        role: Role.Volunteer,
        isConfirmedEmail: true,
        blockedUntil: null,
        deletedAt: null,
      },
      3: {
        id: 3,
        firstName: 'Admin',
        lastName: 'Two',
        email: 'two@example.test',
        role: Role.Administrator,
        isConfirmedEmail: true,
        blockedUntil: null,
        deletedAt: null,
      },
    };
    manager = {
      findOne: jest.fn(
        async (_entity: unknown, options: { where: { id: number } }) =>
          users[options.where.id] ? { ...users[options.where.id] } : null,
      ),
      update: jest.fn(
        async (_entity: unknown, where: unknown, changes: object) => {
          if (typeof where === 'number') Object.assign(users[where], changes);
        },
      ),
      count: jest.fn(
        async () =>
          Object.values(users).filter((u) => u.role === Role.Administrator)
            .length,
      ),
      exists: jest.fn(async () => false),
      query: jest.fn(async () => []),
      find: jest.fn(async () => []),
    };
    sessions = { revokeAllForUser: jest.fn() };
    audit = { log: jest.fn() };
    const mail = {
      enqueue: jest.fn(async () => ({ id: 'mail-1' })),
      deliver: jest.fn(async () => true),
    };
    service = new AdminUsersService(
      {
        manager,
        transaction: async (work: (m: typeof manager) => unknown) =>
          work(manager),
      } as never,
      sessions as never,
      audit as never,
      mail as never,
      { appUrl: 'http://app.test', bcryptRounds: 4 } as never,
    );
    // the card is a read model; its own queries are not the subject here
    jest.spyOn(service, 'card').mockResolvedValue({} as never);
  });

  it('blocks a user with a reason, ends the sessions and logs it', async () => {
    await service.block(admin, 2, 7, 'Spam in announcements');
    expect(users[2].blockedUntil.getTime()).toBeGreaterThan(
      Date.now() + 6.9 * 86_400_000,
    );
    expect(users[2].blockReason).toBe('Spam in announcements');
    expect(sessions.revokeAllForUser).toHaveBeenCalledWith(2);
    expect(audit.log).toHaveBeenCalledWith(
      manager,
      admin,
      expect.objectContaining({
        action: 'user_block',
        targetId: 2,
        reason: 'Spam in announcements',
      }),
    );
  });

  it('stores a permanent block as a far-future date', async () => {
    await service.block(admin, 2, null, 'Fraud');
    expect(users[2].blockedUntil).toEqual(PERMANENT_BLOCK);
  });

  it('never blocks or deletes the own account', async () => {
    await expect(service.block(admin, 1, 1, 'test')).rejects.toMatchObject({
      code: 'ADMIN_SELF_ACTION',
    });
    await expect(service.remove(admin, 1, 'test')).rejects.toMatchObject({
      code: 'ADMIN_SELF_ACTION',
    });
    expect(sessions.revokeAllForUser).not.toHaveBeenCalled();
  });

  it('asks to revoke the role before blocking or deleting another administrator', async () => {
    await expect(service.block(admin, 3, 1, 'test')).rejects.toMatchObject({
      code: 'ADMIN_TARGET_IS_ADMIN',
    });
    await expect(service.remove(admin, 3, 'test')).rejects.toMatchObject({
      code: 'ADMIN_TARGET_IS_ADMIN',
    });
  });

  it('keeps the last administrator', async () => {
    delete users[3];
    await expect(service.setAdmin(admin, 1, false)).rejects.toMatchObject({
      code: 'ADMIN_LAST_ADMIN',
    });
    expect(users[1].role).toBe(Role.Administrator);
  });

  it('returns a revoked administrator to the role of the profile and resets the second factor', async () => {
    manager.exists.mockResolvedValueOnce(true).mockResolvedValueOnce(false);
    await service.setAdmin(admin, 3, false);
    expect(users[3].role).toBe(Role.Volunteer);
    expect(users[3].twoFactorSecret).toBeNull();
    expect(manager.query).toHaveBeenCalledWith(
      expect.stringContaining('admin_verified_at'),
      [3],
    );
  });

  it('grants the role only to an active, verified account', async () => {
    users[2].blockedUntil = new Date(Date.now() + 60_000);
    await expect(service.setAdmin(admin, 2, true)).rejects.toMatchObject({
      code: 'USER_NOT_ACTIVE',
    });
    users[2].blockedUntil = null;
    await service.setAdmin(admin, 2, true);
    expect(users[2].role).toBe(Role.Administrator);
  });

  it('anonymises a deleted account instead of destroying the row', async () => {
    await service.remove(admin, 2, 'Requested by the user');
    expect(users[2]).toMatchObject({
      firstName: 'Видалений',
      email: 'deleted-2@deleted.invalid',
      phoneNumber: null,
      deletedAt: expect.any(Date),
    });
    expect(users[2].password).not.toBe('');
    expect(sessions.revokeAllForUser).toHaveBeenCalledWith(2);
  });
});
