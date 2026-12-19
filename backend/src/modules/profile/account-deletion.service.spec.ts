import bcrypt from 'bcryptjs';
import { AppException } from '../../common/errors';
import { loadAppConfig } from '../../config/app.config';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import { EmailVerificationToken } from '../auth/entities/email-verification-token.entity';
import { PasswordResetToken } from '../auth/entities/password-reset-token.entity';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { PersonInNeed } from '../users/entities/person-in-need.entity';
import { User } from '../users/entities/user.entity';
import { Volunteer } from '../users/entities/volunteer.entity';
import { Role } from '../users/enums/role.enum';
import { AccountDeletionService } from './account-deletion.service';

describe('AccountDeletionService (SRS 3.2.22.5)', () => {
  const passwordPlain = 'Secret123';
  let passwordHash: string;
  let storage: { delete: jest.Mock };
  let config: ReturnType<typeof loadAppConfig>;

  beforeAll(async () => {
    passwordHash = await bcrypt.hash(passwordPlain, 4);
    config = loadAppConfig({ BCRYPT_ROUNDS: '4' });
  });

  function makeManager(options: {
    user?: Partial<User> | null;
    activeAssignments?: number;
    openComplaints?: number;
    activeAdmins?: number;
    pendingUsers?: Array<{ id: number }>;
  }) {
    const userObj =
      options.user === null
        ? null
        : ({
            id: 7,
            firstName: 'Olena',
            lastName: 'Koval',
            email: 'olena@example.test',
            password: passwordHash,
            phoneNumber: '+380501234567',
            avatarUrl: '123e4567-e89b-12d3-a456-426614174000.png',
            role: Role.PersonInNeed,
            isConfirmedEmail: true,
            blockedUntil: null,
            deletedAt: null,
            deletionRequestedAt: null,
            ...options.user,
          } as User);

    let holdQueryCall = 0;
    const qb: any = {
      addSelect: jest.fn().mockReturnThis(),
      where: jest.fn().mockReturnThis(),
      andWhere: jest.fn().mockReturnThis(),
      setLock: jest.fn().mockReturnThis(),
      getOne: jest.fn().mockResolvedValue(userObj),
      getCount: jest.fn().mockResolvedValue(options.activeAdmins ?? 2),
    };

    const manager: any = {
      createQueryBuilder: jest.fn().mockReturnValue(qb),
      findOne: jest.fn().mockResolvedValue(userObj),
      find: jest.fn().mockResolvedValue(options.pendingUsers ?? []),
      update: jest.fn().mockResolvedValue({ affected: 1 }),
      delete: jest.fn().mockResolvedValue({ affected: 1 }),
      query: jest.fn().mockImplementation((sql: string) => {
        if (sql.includes('pg_advisory_xact_lock')) return Promise.resolve([]);
        if (sql.includes('FROM "complaints" c')) {
          holdQueryCall += 1;
          return Promise.resolve([
            { count: String(options.openComplaints ?? 0) },
          ]);
        }
        if (sql.includes('FROM "announcements" a')) {
          holdQueryCall += 1;
          return Promise.resolve([
            { count: String(options.activeAssignments ?? 0) },
          ]);
        }
        return Promise.resolve([]);
      }),
    };

    const dataSource: any = {
      manager,
      transaction: jest.fn((fn: (m: any) => Promise<unknown>) => fn(manager)),
    };

    storage = { delete: jest.fn().mockResolvedValue(undefined) };
    const service = new AccountDeletionService(
      dataSource,
      storage as never,
      config,
    );
    return { service, manager, qb, getHoldCalls: () => holdQueryCall };
  }

  it('rejects deletion with PASSWORD_INCORRECT when password does not match', async () => {
    const { service, manager } = makeManager({});

    await expect(
      service.requestDeletion(7, 'WrongPass1'),
    ).rejects.toMatchObject({ code: 'PASSWORD_INCORRECT' });
    expect(manager.update).not.toHaveBeenCalled();
  });

  it('rejects deletion with ADMIN_LAST_ADMIN for the last active administrator', async () => {
    const { service, manager } = makeManager({
      user: { role: Role.Administrator },
      activeAdmins: 1,
    });

    await expect(
      service.requestDeletion(7, passwordPlain),
    ).rejects.toBeInstanceOf(AppException);
    await expect(
      service.requestDeletion(7, passwordPlain),
    ).rejects.toMatchObject({ code: 'ADMIN_LAST_ADMIN' });
    expect(manager.update).not.toHaveBeenCalled();
  });

  it('places deletion on retention hold when active InProgress assignments exist', async () => {
    const { service, manager } = makeManager({
      activeAssignments: 2,
      openComplaints: 0,
    });

    const result = await service.requestDeletion(7, passwordPlain);

    expect(result.status).toBe('on_hold');
    expect(result.code).toBe('ACCOUNT_DELETION_ON_HOLD');
    expect(result.holds).toEqual({ activeAssignments: 2, openComplaints: 0 });
    expect(result.deletionRequestedAt).toEqual(expect.any(String));
    expect(manager.update).toHaveBeenCalledTimes(1);
    expect(manager.update).toHaveBeenCalledWith(User, 7, {
      deletionRequestedAt: expect.any(Date),
    });
    expect(storage.delete).not.toHaveBeenCalled();
  });

  it('places deletion on retention hold when open moderation complaints exist', async () => {
    const { service, manager } = makeManager({
      activeAssignments: 0,
      openComplaints: 1,
    });

    const result = await service.requestDeletion(7, passwordPlain);

    expect(result.status).toBe('on_hold');
    expect(result.holds).toEqual({ activeAssignments: 0, openComplaints: 1 });
    expect(manager.update).toHaveBeenCalledTimes(1);
  });

  it('anonymizes user, scrubs exact coordinates, revokes sessions, and deletes avatar immediately when no holds exist', async () => {
    const { service, manager } = makeManager({
      activeAssignments: 0,
      openComplaints: 0,
    });

    const result = await service.requestDeletion(7, passwordPlain);

    expect(result.status).toBe('deleted');
    expect(result.code).toBe('ACCOUNT_DELETED');
    expect(manager.update).toHaveBeenCalledWith(
      User,
      7,
      expect.objectContaining({
        firstName: 'Видалений',
        lastName: 'користувач',
        email: 'deleted-7@deleted.invalid',
        phoneNumber: null,
        avatarUrl: '/avatar-placeholder.svg',
        deletedAt: expect.any(Date),
      }),
    );
    expect(manager.update).toHaveBeenCalledWith(
      Volunteer,
      { userId: 7 },
      expect.objectContaining({
        region: null,
        city: null,
        isShowMyProfile: false,
      }),
    );
    expect(manager.update).toHaveBeenCalledWith(
      PersonInNeed,
      { userId: 7 },
      expect.objectContaining({ region: null, city: null, street: null }),
    );
    expect(manager.update).toHaveBeenCalledWith(
      Announcement,
      { userId: 7 },
      {
        status: AnnouncementStatus.Deleted,
        currentLocation: null,
        latitude: 0,
        longitude: 0,
        approxLatitude: 0,
        approxLongitude: 0,
      },
    );
    expect(manager.update).toHaveBeenCalledWith(
      Gathering,
      expect.objectContaining({ userId: 7 }),
      { status: GatheringStatus.Deleted },
    );
    expect(manager.delete).toHaveBeenCalledWith(EmailVerificationToken, {
      userId: 7,
    });
    expect(manager.delete).toHaveBeenCalledWith(PasswordResetToken, {
      userId: 7,
    });
    expect(manager.query).toHaveBeenCalledWith(
      expect.stringContaining('UPDATE "user_sessions"'),
      [7],
    );
    expect(storage.delete).toHaveBeenCalledWith(
      '123e4567-e89b-12d3-a456-426614174000.png',
    );
  });

  it('cancels a pending deletion request on hold', async () => {
    const { service, manager } = makeManager({
      user: { deletionRequestedAt: new Date('2026-12-18T10:00:00Z') },
    });

    const result = await service.cancelDeletion(7);

    expect(result.code).toBe('ACCOUNT_DELETION_CANCELLED');
    expect(manager.update).toHaveBeenCalledWith(User, 7, {
      deletionRequestedAt: null,
    });
  });

  it('executes pending deletions in background sweep once holds are cleared', async () => {
    const { service, manager } = makeManager({
      user: { deletionRequestedAt: new Date('2026-12-18T10:00:00Z') },
      pendingUsers: [{ id: 7 }],
      activeAssignments: 0,
      openComplaints: 0,
    });

    const count = await service.processPendingDeletions();

    expect(count).toBe(1);
    expect(manager.update).toHaveBeenCalledWith(
      User,
      7,
      expect.objectContaining({
        email: 'deleted-7@deleted.invalid',
        deletedAt: expect.any(Date),
      }),
    );
  });

  it('skips pending deletion in background sweep while holds remain active', async () => {
    const { service, manager } = makeManager({
      user: { deletionRequestedAt: new Date('2026-12-18T10:00:00Z') },
      pendingUsers: [{ id: 7 }],
      activeAssignments: 1,
      openComplaints: 0,
    });

    const count = await service.processPendingDeletions();

    expect(count).toBe(0);
    expect(manager.update).not.toHaveBeenCalled();
  });
});
