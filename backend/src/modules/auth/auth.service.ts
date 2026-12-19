import { Inject, Injectable } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectDataSource, InjectRepository } from '@nestjs/typeorm';
import * as bcrypt from 'bcryptjs';
import { DataSource, EntityManager, IsNull, Repository } from 'typeorm';
import { MessageResponseDto } from '../../common/dto/message.response.dto';
import { AppException } from '../../common/errors';
import { generateToken, hashToken } from '../../common/utils/tokens';
import appConfig from '../../config/app.config';
import { MailService } from '../email/mail.service';
import {
  activationEmail,
  MailLocale,
  passwordResetEmail,
} from '../email/mail.templates';
import { PersonInNeed } from '../users/entities/person-in-need.entity';
import { User } from '../users/entities/user.entity';
import { Volunteer } from '../users/entities/volunteer.entity';
import { Role } from '../users/enums/role.enum';
import { UserResponseDto } from '../users/dto/user.response.dto';
import {
  blockedException,
  isBlocked,
  normalizeEmail,
  UsersService,
} from '../users/users.service';
import {
  LOGIN_LOCK_MS,
  LOGIN_WINDOW_MS,
  MAX_FAILED_LOGINS,
  PASSWORD_RESET_COOLDOWN_MS,
  PASSWORD_RESET_TTL_MS,
  RESEND_COOLDOWN_MS,
  UNVERIFIED_ACCOUNT_TTL_MS,
  VERIFICATION_TTL_MS,
} from './auth.constants';
import { EmailSentResponseDto } from './dto/email-sent.response.dto';
import { LoginRequestDto } from './dto/login.request.dto';
import { RegisterRequestDto } from './dto/register.request.dto';
import { EmailVerificationToken } from './entities/email-verification-token.entity';
import { LoginAttempt } from './entities/login-attempt.entity';
import { PasswordResetToken } from './entities/password-reset-token.entity';
import { SessionMeta, SessionService } from './session.service';

export interface AuthResult {
  user: UserResponseDto;
  token: string;
  expiresAt: Date;
}

const CHECK_EMAIL_MESSAGE =
  'Check your email – we have sent you an activation link.';
const EMAIL_QUEUED_MESSAGE = 'The email will arrive within a few minutes.';

const isUniqueViolation = (error: unknown): boolean =>
  (error as { code?: string })?.code === '23505';

@Injectable()
export class AuthService {
  /** Used to spend the same time on unknown e-mail addresses, so response time does not reveal accounts. */
  private readonly dummyHash: string;

  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    @InjectRepository(LoginAttempt)
    private readonly loginAttempts: Repository<LoginAttempt>,
    @InjectRepository(EmailVerificationToken)
    private readonly verificationTokens: Repository<EmailVerificationToken>,
    @InjectRepository(PasswordResetToken)
    private readonly resetTokens: Repository<PasswordResetToken>,
    @InjectRepository(User) private readonly users: Repository<User>,
    private readonly usersService: UsersService,
    private readonly sessions: SessionService,
    private readonly mail: MailService,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {
    this.dummyHash = bcrypt.hashSync(
      'not-a-real-password-1',
      this.config.bcryptRounds,
    );
  }

  // ---------------------------------------------------------------------------------------------
  // 3.2.1 Registration with role selection
  // ---------------------------------------------------------------------------------------------

  async register(dto: RegisterRequestDto): Promise<EmailSentResponseDto> {
    const email = normalizeEmail(dto.email);
    const passwordHash = await bcrypt.hash(
      dto.password,
      this.config.bcryptRounds,
    );
    const locale: MailLocale = dto.locale ?? 'uk';

    let outboxId: string;
    try {
      outboxId = await this.dataSource.transaction(async (manager) => {
        if (await manager.exists(User, { where: { email } }))
          throw new AppException('EMAIL_TAKEN');

        const user = await manager.save(
          manager.create(User, {
            firstName: dto.firstName,
            lastName: dto.lastName,
            email,
            password: passwordHash,
            phoneNumber: dto.phoneNumber ?? null,
            role: dto.role,
            isConfirmedEmail: false,
            preferredLanguage: locale,
          }),
        );
        if (dto.role === Role.Volunteer) {
          await manager.save(
            manager.create(Volunteer, {
              userId: user.id,
              city: dto.city,
              region: dto.region ?? null,
            }),
          );
        } else {
          await manager.save(
            manager.create(PersonInNeed, {
              userId: user.id,
              city: dto.city,
              region: dto.region ?? null,
            }),
          );
        }

        const token = await this.issueVerificationToken(manager, user.id);
        const message = activationEmail(
          locale,
          user.firstName,
          this.activationUrl(token),
        );
        const row = await this.mail.enqueue(
          manager,
          { to: email, ...message },
          'activation',
        );
        return row.id;
      });
    } catch (error) {
      if (isUniqueViolation(error)) throw new AppException('EMAIL_TAKEN');
      throw error;
    }

    return this.emailResult(await this.mail.deliver(outboxId));
  }

  /** Opens the activation link: marks the account as Active and signs the user in (SRS 3.2.1.3 step 8). */
  async verifyEmail(token: string, meta: SessionMeta): Promise<AuthResult> {
    const user = await this.dataSource.transaction(async (manager) => {
      const row = await manager.findOne(EmailVerificationToken, {
        // e-mail change tokens are confirmed by the profile flow, not here
        where: { tokenHash: hashToken(token), newEmail: IsNull() },
        lock: { mode: 'pessimistic_write' },
      });
      if (!row || row.usedAt || row.expiresAt.getTime() <= Date.now())
        throw new AppException('LINK_INVALID');
      row.usedAt = new Date();
      await manager.save(row);
      await manager.update(
        User,
        { id: row.userId },
        { isConfirmedEmail: true },
      );
      return manager.findOneByOrFail(User, { id: row.userId });
    });
    if (isBlocked(user)) throw blockedException(user);
    return this.startSession(user, meta);
  }

  /**
   * "Resend email". The answer is always the same, so the endpoint cannot be used to find out which
   * addresses are registered; messages are only sent for existing unverified accounts and not more
   * often than once per minute.
   */
  async resendVerification(
    rawEmail: string,
    locale: MailLocale = 'uk',
  ): Promise<EmailSentResponseDto> {
    const email = normalizeEmail(rawEmail);
    const user = await this.users.findOneBy({ email });
    if (!user || user.isConfirmedEmail) return this.emailResult(true);

    const recent = await this.verificationTokens
      .createQueryBuilder('token')
      .where('token.userId = :userId AND token.createdAt > :since', {
        userId: user.id,
        since: new Date(Date.now() - RESEND_COOLDOWN_MS),
      })
      .getExists();
    if (recent) return this.emailResult(true);

    const outboxId = await this.dataSource.transaction(async (manager) => {
      const token = await this.issueVerificationToken(manager, user.id);
      const message = activationEmail(
        locale,
        user.firstName,
        this.activationUrl(token),
      );
      return (
        await this.mail.enqueue(
          manager,
          { to: email, ...message },
          'activation',
        )
      ).id;
    });
    return this.emailResult(await this.mail.deliver(outboxId));
  }

  // ---------------------------------------------------------------------------------------------
  // 3.2.2 Login and logout
  // ---------------------------------------------------------------------------------------------

  async login(
    dto: LoginRequestDto,
    meta: SessionMeta,
  ): Promise<AuthResult & { message: string }> {
    const email = normalizeEmail(dto.email);
    // very long passwords cannot be valid (max 64) and would only waste CPU time in bcrypt
    const password = dto.password.length <= 64 ? dto.password : '';

    const user = await this.usersService.findByEmailWithPassword(email);
    if (!user) {
      await bcrypt.compare(password, this.dummyHash);
      throw new AppException('INVALID_CREDENTIALS');
    }

    const lockedUntil = await this.currentLock(user.id);
    if (lockedUntil) throw this.tooManyAttempts(lockedUntil);

    if (!password || !(await bcrypt.compare(password, user.password))) {
      const newLock = await this.registerFailedAttempt(user.id);
      if (newLock) throw this.tooManyAttempts(newLock);
      throw new AppException('INVALID_CREDENTIALS');
    }
    await this.resetFailedAttempts(user.id);

    if (!user.isConfirmedEmail)
      throw new AppException('EMAIL_NOT_VERIFIED', { email: user.email });
    if (isBlocked(user)) throw blockedException(user);

    const result = await this.startSession(user, meta);
    return { ...result, message: `Welcome back, ${user.firstName}!` };
  }

  async logout(sessionId: string): Promise<void> {
    await this.sessions.revoke(sessionId);
  }

  async me(userId: number): Promise<UserResponseDto> {
    const user = await this.users.findOneByOrFail({ id: userId });
    return this.usersService.toView(user);
  }

  // ---------------------------------------------------------------------------------------------
  // 3.2.3 Password recovery
  // ---------------------------------------------------------------------------------------------

  /**
   * SRS 3.2.3.3 steps 2-3. The answer is the same whether or not the address is registered and whether or not
   * the e-mail could be delivered right away (SRS 3.2.3.4 / 3.2.3.5), so it does not reveal accounts.
   */
  async forgotPassword(
    rawEmail: string,
    locale: MailLocale = 'uk',
  ): Promise<MessageResponseDto> {
    const neutral = {
      code: 'RESET_LINK_SENT',
      message: 'If this email is registered, we have sent a reset link.',
    };
    const user = await this.users.findOneBy({
      email: normalizeEmail(rawEmail),
    });
    if (!user) return neutral;

    const outboxId = await this.dataSource.transaction(async (manager) => {
      const recent = await manager
        .createQueryBuilder(PasswordResetToken, 'token')
        .where('token.userId = :userId AND token.createdAt > :since', {
          userId: user.id,
          since: new Date(Date.now() - PASSWORD_RESET_COOLDOWN_MS),
        })
        .getExists();
      if (recent) return null;

      // only the newest link works
      await manager
        .createQueryBuilder()
        .update(PasswordResetToken)
        .set({ usedAt: new Date() })
        .where('"user_id" = :userId AND "used_at" IS NULL', { userId: user.id })
        .execute();
      const token = generateToken();
      await manager.save(
        manager.create(PasswordResetToken, {
          userId: user.id,
          tokenHash: hashToken(token),
          expiresAt: new Date(Date.now() + PASSWORD_RESET_TTL_MS),
        }),
      );
      const message = passwordResetEmail(
        locale,
        user.firstName,
        `${this.config.appUrl}/reset-password?token=${encodeURIComponent(token)}`,
      );
      return (
        await this.mail.enqueue(
          manager,
          { to: user.email, ...message },
          'password-reset',
        )
      ).id;
    });
    // a failed delivery stays in the outbox and is retried by the scheduler
    if (outboxId) await this.mail.deliver(outboxId);
    return neutral;
  }

  /** SRS 3.2.3.3 step 4: lets the page tell an invalid link before the user types a new password. */
  async checkResetToken(token: string): Promise<MessageResponseDto> {
    const row = await this.resetTokens.findOneBy({
      tokenHash: hashToken(token),
    });
    if (!this.isUsableResetToken(row))
      throw new AppException('RESET_LINK_INVALID');
    return { code: 'RESET_LINK_VALID', message: 'The link is valid.' };
  }

  /** SRS 3.2.3.3 step 6: saves the new hash, marks the token as used and ends all sessions of the user. */
  async resetPassword(
    token: string,
    password: string,
  ): Promise<MessageResponseDto> {
    const passwordHash = await bcrypt.hash(password, this.config.bcryptRounds);
    const userId = await this.dataSource.transaction(async (manager) => {
      const row = await manager.findOne(PasswordResetToken, {
        where: { tokenHash: hashToken(token) },
        lock: { mode: 'pessimistic_write' },
      });
      if (!this.isUsableResetToken(row))
        throw new AppException('RESET_LINK_INVALID');
      row.usedAt = new Date();
      await manager.save(row);
      await manager.update(
        User,
        { id: row.userId },
        { password: passwordHash },
      );
      return row.userId;
    });
    await this.sessions.revokeAllForUser(userId);
    // the owner has just proven access to the mailbox: a login lock from failed attempts no longer applies
    await this.resetFailedAttempts(userId);
    return {
      code: 'PASSWORD_CHANGED',
      message: 'Your password has been changed.',
    };
  }

  private isUsableResetToken(
    row: PasswordResetToken | null,
  ): row is PasswordResetToken {
    return !!row && !row.usedAt && row.expiresAt.getTime() > Date.now();
  }

  // ---------------------------------------------------------------------------------------------
  // Scheduled clean-up
  // ---------------------------------------------------------------------------------------------

  /** SRS 3.2.1.3 step 9: accounts that are not verified within 7 days are deleted automatically. */
  async purgeUnverifiedAccounts(now = new Date()): Promise<number> {
    const result = await this.users
      .createQueryBuilder()
      .delete()
      .from(User)
      .where('"is_confirmed_email" = false AND "created_at" < :limit', {
        limit: new Date(now.getTime() - UNVERIFIED_ACCOUNT_TTL_MS),
      })
      .execute();
    return result.affected ?? 0;
  }

  async purgeExpiredTokens(): Promise<void> {
    await this.verificationTokens
      .createQueryBuilder()
      .delete()
      .where('"expires_at" < :limit', {
        limit: new Date(Date.now() - 7 * 24 * 60 * 60 * 1000),
      })
      .execute();
    await this.sessions.purgeExpired();
  }

  // ---------------------------------------------------------------------------------------------
  // helpers
  // ---------------------------------------------------------------------------------------------

  private async startSession(
    user: User,
    meta: SessionMeta,
  ): Promise<AuthResult> {
    const session = await this.sessions.create(user.id, meta);
    return {
      user: await this.usersService.toView(user),
      token: session.token,
      expiresAt: session.expiresAt,
    };
  }

  private activationUrl(token: string): string {
    return `${this.config.appUrl}/verify-email?token=${encodeURIComponent(token)}`;
  }

  private emailResult(delivered: boolean): EmailSentResponseDto {
    return delivered
      ? {
          code: 'CHECK_EMAIL',
          message: CHECK_EMAIL_MESSAGE,
          emailQueued: false,
        }
      : {
          code: 'EMAIL_QUEUED',
          message: EMAIL_QUEUED_MESSAGE,
          emailQueued: true,
        };
  }

  /** Creates a new 24 hour token and invalidates older unused ones, so only the latest link works. */
  private async issueVerificationToken(
    manager: EntityManager,
    userId: number,
  ): Promise<string> {
    await manager
      .createQueryBuilder()
      .update(EmailVerificationToken)
      .set({ usedAt: new Date() })
      .where('"user_id" = :userId AND "used_at" IS NULL', { userId })
      .execute();
    const token = generateToken();
    await manager.save(
      manager.create(EmailVerificationToken, {
        userId,
        tokenHash: hashToken(token),
        expiresAt: new Date(Date.now() + VERIFICATION_TTL_MS),
      }),
    );
    return token;
  }

  private async currentLock(userId: number): Promise<Date | null> {
    const state = await this.loginAttempts.findOneBy({ userId });
    return state?.lockedUntil && state.lockedUntil.getTime() > Date.now()
      ? state.lockedUntil
      : null;
  }

  /** Counts a failed attempt; returns the lock end when this attempt locked the account. */
  private async registerFailedAttempt(userId: number): Promise<Date | null> {
    return this.dataSource.transaction(async (manager) => {
      await manager.query(
        `INSERT INTO "login_attempts" ("user_id", "failed_count") VALUES ($1, 0) ON CONFLICT ("user_id") DO NOTHING`,
        [userId],
      );
      const state = await manager.findOneOrFail(LoginAttempt, {
        where: { userId },
        lock: { mode: 'pessimistic_write' },
      });
      const now = Date.now();
      if (state.lockedUntil && state.lockedUntil.getTime() > now)
        return state.lockedUntil;

      if (
        !state.windowStartedAt ||
        now - state.windowStartedAt.getTime() > LOGIN_WINDOW_MS
      ) {
        state.windowStartedAt = new Date(now);
        state.failedCount = 0;
      }
      state.failedCount += 1;

      let lockedUntil: Date | null = null;
      if (state.failedCount >= MAX_FAILED_LOGINS) {
        lockedUntil = new Date(now + LOGIN_LOCK_MS);
        state.lockedUntil = lockedUntil;
        state.failedCount = 0;
        state.windowStartedAt = null;
      }
      await manager.save(state);
      return lockedUntil;
    });
  }

  private async resetFailedAttempts(userId: number): Promise<void> {
    await this.loginAttempts.update(
      { userId },
      { failedCount: 0, windowStartedAt: null, lockedUntil: null },
    );
  }

  private tooManyAttempts(lockedUntil: Date): AppException {
    return new AppException('TOO_MANY_ATTEMPTS', {
      retryAfterSeconds: Math.max(
        1,
        Math.ceil((lockedUntil.getTime() - Date.now()) / 1000),
      ),
    });
  }
}
