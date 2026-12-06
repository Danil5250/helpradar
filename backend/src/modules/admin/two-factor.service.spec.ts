import { AuthUser } from '../auth/auth-user';
import { Role } from '../users/enums/role.enum';
import { encryptSecret, hotp, timeStep } from './two-factor';
import { TwoFactorService } from './two-factor.service';

const KEY = 'test-key';
const SECRET = Buffer.from('0123456789abcdefghij');

describe('TwoFactorService', () => {
  let user: Record<string, any>;
  let manager: { createQueryBuilder: jest.Mock; update: jest.Mock };
  let sessions: { markAdminVerified: jest.Mock };
  let audit: { log: jest.Mock };
  let service: TwoFactorService;
  const admin: AuthUser = {
    id: 5,
    email: 'admin',
    firstName: 'Admin',
    lastName: 'HelpRadar',
    role: Role.Administrator,
    isConfirmedEmail: true,
    sessionId: 'session',
    adminVerified: false,
  };

  beforeEach(() => {
    user = {
      id: 5,
      twoFactorSecret: encryptSecret(SECRET, KEY),
      twoFactorEnabledAt: null,
      twoFactorLastStep: null,
      twoFactorFailedCount: 0,
      twoFactorLockedUntil: null,
    };
    const query = {
      addSelect: jest.fn().mockReturnThis(),
      where: jest.fn().mockReturnThis(),
      setLock: jest.fn().mockReturnThis(),
      getOne: jest.fn(async () => ({ ...user })),
    };
    manager = {
      createQueryBuilder: jest.fn(() => query),
      update: jest.fn(
        async (_entity: unknown, _id: number, changes: object) => {
          Object.assign(user, changes);
        },
      ),
    };
    sessions = { markAdminVerified: jest.fn() };
    audit = { log: jest.fn() };
    service = new TwoFactorService(
      {
        manager,
        transaction: async (work: (m: typeof manager) => unknown) =>
          work(manager),
      } as never,
      sessions as never,
      audit as never,
      { adminTwoFactorKey: KEY } as never,
    );
  });

  it('enables the second factor with the first valid code and marks the session', async () => {
    const result = await service.verify(admin, hotp(SECRET, timeStep()));
    expect(result).toEqual({
      enabled: true,
      verified: true,
      lockedUntil: null,
    });
    expect(user.twoFactorEnabledAt).toBeInstanceOf(Date);
    expect(user.twoFactorLastStep).toBe(String(timeStep()));
    expect(sessions.markAdminVerified).toHaveBeenCalledWith('session');
    expect(audit.log).toHaveBeenCalledWith(
      manager,
      admin,
      expect.objectContaining({ action: 'two_factor_enabled' }),
    );
  });

  it('locks the second factor for 15 minutes after 5 wrong codes', async () => {
    for (let attempt = 1; attempt < 5; attempt += 1)
      await expect(service.verify(admin, '000000')).rejects.toMatchObject({
        code: 'ADMIN_2FA_INVALID',
      });
    expect(user.twoFactorFailedCount).toBe(4);
    await expect(service.verify(admin, '000000')).rejects.toMatchObject({
      code: 'ADMIN_2FA_LOCKED',
    });
    const lockedFor = user.twoFactorLockedUntil.getTime() - Date.now();
    expect(lockedFor).toBeGreaterThan(14 * 60 * 1000);
    expect(lockedFor).toBeLessThanOrEqual(15 * 60 * 1000);
    // even the right code waits for the end of the lock
    await expect(
      service.verify(admin, hotp(SECRET, timeStep())),
    ).rejects.toMatchObject({ code: 'ADMIN_2FA_LOCKED' });
    expect(sessions.markAdminVerified).not.toHaveBeenCalled();
  });

  it('asks for the setup when there is no secret yet', async () => {
    user.twoFactorSecret = null;
    await expect(service.verify(admin, '123456')).rejects.toMatchObject({
      code: 'ADMIN_2FA_NOT_SET_UP',
    });
  });

  it('does not replace an enabled secret', async () => {
    user.twoFactorEnabledAt = new Date();
    await expect(service.setup(admin)).rejects.toMatchObject({
      code: 'FORBIDDEN',
    });
  });
});
