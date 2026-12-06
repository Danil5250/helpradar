import { Inject, Injectable } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource } from 'typeorm';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import type { AuthUser } from '../auth/auth-user';
import { SessionService } from '../auth/session.service';
import { User } from '../users/entities/user.entity';
import { AuditService } from './audit.service';
import {
  base32Encode,
  decryptSecret,
  encryptSecret,
  generateTotpSecret,
  otpauthUrl,
  verifyTotp,
} from './two-factor';

/** SRS 3.2.21.1: 5 wrong codes lock the second factor for 15 minutes. */
export const TWO_FACTOR_MAX_FAILURES = 5;
export const TWO_FACTOR_LOCK_MS = 15 * 60 * 1000;

export interface TwoFactorStatus {
  enabled: boolean;
  verified: boolean;
  lockedUntil: string | null;
}

/** Second factor of administrators: one-time setup, then a 6-digit code once per session. */
@Injectable()
export class TwoFactorService {
  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly sessions: SessionService,
    private readonly audit: AuditService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  async status(admin: AuthUser): Promise<TwoFactorStatus> {
    const user = await this.load(this.dataSource.manager, admin.id, false);
    return {
      enabled: !!user.twoFactorEnabledAt,
      verified: !!admin.adminVerified,
      lockedUntil: this.lockedUntil(user)?.toISOString() ?? null,
    };
  }

  /**
   * Creates a new secret while the second factor is not enabled yet. The secret becomes active once
   * the first code from it is confirmed by {@link verify}.
   */
  async setup(
    admin: AuthUser,
  ): Promise<{ secret: string; otpauthUrl: string }> {
    return this.dataSource.transaction(async (manager) => {
      const user = await this.load(manager, admin.id, true);
      if (user.twoFactorEnabledAt) throw new AppException('FORBIDDEN');
      const secret = generateTotpSecret();
      await manager.update(User, admin.id, {
        twoFactorSecret: encryptSecret(secret, this.config.adminTwoFactorKey),
        twoFactorLastStep: null,
      });
      return {
        secret: base32Encode(secret),
        otpauthUrl: otpauthUrl(secret, admin.email),
      };
    });
  }

  async verify(admin: AuthUser, code: string): Promise<TwoFactorStatus> {
    const outcome = await this.dataSource.transaction(async (manager) => {
      const user = await this.load(manager, admin.id, true);
      const locked = this.lockedUntil(user);
      if (locked) return { locked };
      if (!user.twoFactorSecret) throw new AppException('ADMIN_2FA_NOT_SET_UP');

      const step = verifyTotp(
        decryptSecret(user.twoFactorSecret, this.config.adminTwoFactorKey),
        code.trim(),
        {
          lastStep:
            user.twoFactorLastStep === null
              ? null
              : Number(user.twoFactorLastStep),
        },
      );
      if (step === null) {
        const failures = user.twoFactorFailedCount + 1;
        const lockNow = failures >= TWO_FACTOR_MAX_FAILURES;
        await manager.update(User, admin.id, {
          twoFactorFailedCount: lockNow ? 0 : failures,
          twoFactorLockedUntil: lockNow
            ? new Date(Date.now() + TWO_FACTOR_LOCK_MS)
            : null,
        });
        return lockNow
          ? { locked: new Date(Date.now() + TWO_FACTOR_LOCK_MS) }
          : { invalid: TWO_FACTOR_MAX_FAILURES - failures };
      }

      const firstTime = !user.twoFactorEnabledAt;
      await manager.update(User, admin.id, {
        twoFactorFailedCount: 0,
        twoFactorLockedUntil: null,
        twoFactorLastStep: String(step),
        ...(firstTime ? { twoFactorEnabledAt: new Date() } : {}),
      });
      if (firstTime)
        await this.audit.log(manager, admin, {
          action: 'two_factor_enabled',
          targetType: 'User',
          targetId: admin.id,
          targetLabel: `${admin.firstName} ${admin.lastName}`,
        });
      return { ok: true };
    });

    if ('locked' in outcome && outcome.locked)
      throw new AppException('ADMIN_2FA_LOCKED', {
        retryAfterSeconds: Math.max(
          1,
          Math.ceil((outcome.locked.getTime() - Date.now()) / 1000),
        ),
      });
    if ('invalid' in outcome) throw new AppException('ADMIN_2FA_INVALID');

    await this.sessions.markAdminVerified(admin.sessionId);
    return { enabled: true, verified: true, lockedUntil: null };
  }

  private lockedUntil(
    user: Pick<User, 'twoFactorLockedUntil'>,
    now = Date.now(),
  ): Date | null {
    return user.twoFactorLockedUntil &&
      user.twoFactorLockedUntil.getTime() > now
      ? user.twoFactorLockedUntil
      : null;
  }

  private async load(
    manager: DataSource['manager'],
    id: number,
    forUpdate: boolean,
  ): Promise<User> {
    const qb = manager
      .createQueryBuilder(User, 'u')
      .addSelect([
        'u.twoFactorSecret',
        'u.twoFactorLastStep',
        'u.twoFactorFailedCount',
        'u.twoFactorLockedUntil',
      ])
      .where('u.id = :id', { id });
    if (forUpdate) qb.setLock('pessimistic_write');
    const user = await qb.getOne();
    if (!user) throw new AppException('UNAUTHORIZED');
    return user;
  }
}
