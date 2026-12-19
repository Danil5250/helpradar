import { Inject, Injectable } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectDataSource } from '@nestjs/typeorm';
import bcrypt from 'bcryptjs';
import { randomBytes } from 'crypto';
import { DataSource, EntityManager, IsNull, Not } from 'typeorm';
import { MessageResponseDto } from '../../common/dto/message.response.dto';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import { Announcement } from '../announcement/entities/announcement.entity';
import { AnnouncementStatus } from '../announcement/enums/announcement-status.enum';
import { EmailVerificationToken } from '../auth/entities/email-verification-token.entity';
import { PasswordResetToken } from '../auth/entities/password-reset-token.entity';
import {
  ComplaintTargetType,
  OPEN_COMPLAINT_STATUSES,
} from '../complaints/complaint.types';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { FileStorage, STORAGE_KEY_REGEX } from '../storage/file-storage';
import { PersonInNeed } from '../users/entities/person-in-need.entity';
import { User } from '../users/entities/user.entity';
import { Volunteer } from '../users/entities/volunteer.entity';
import { Role } from '../users/enums/role.enum';
import {
  AccountDeletionHoldsDto,
  AccountDeletionStatusResponseDto,
  DeleteAccountResponseDto,
} from './dto/account-deletion.response.dto';

const DEFAULT_AVATAR = '/avatar-placeholder.svg';

/**
 * SRS 3.2.22.5 / 3.5.4 / 3.6: self-service account & personal-data erasure with password
 * re-authentication, retention holds for active InProgress assignments and open moderation
 * complaints, Last-Usable-Admin preservation, and automatic execution once holds clear.
 */
@Injectable()
export class AccountDeletionService {
  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly storage: FileStorage,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  async getStatus(userId: number): Promise<AccountDeletionStatusResponseDto> {
    const manager = this.dataSource.manager;
    const user = await manager.findOne(User, { where: { id: userId } });
    if (!user || user.deletedAt) throw new AppException('USER_NOT_FOUND');

    const [holds, blockedByLastAdmin] = await Promise.all([
      this.countHolds(manager, userId),
      user.role === Role.Administrator
        ? this.isLastActiveAdmin(manager)
        : Promise.resolve(false),
    ]);
    return {
      deletionRequestedAt: user.deletionRequestedAt?.toISOString() ?? null,
      holds,
      blockedByLastAdmin,
    };
  }

  /**
   * Verifies the user's password, enforces Last-Usable-Admin and retention holds, and either
   * anonymises the account immediately or places it on retention hold.
   */
  async requestDeletion(
    userId: number,
    password: string,
  ): Promise<DeleteAccountResponseDto> {
    let avatarToRemove: string | null = null;
    const result = await this.dataSource.transaction(
      async (manager): Promise<DeleteAccountResponseDto> => {
        const user = await manager
          .createQueryBuilder(User, 'u')
          .addSelect('u.password')
          .where('u.id = :id', { id: userId })
          .setLock('pessimistic_write')
          .getOne();
        if (!user || user.deletedAt) throw new AppException('USER_NOT_FOUND');

        const matches = await bcrypt.compare(password, user.password);
        if (!matches) throw new AppException('PASSWORD_INCORRECT');

        if (user.role === Role.Administrator) {
          await manager.query(
            `SELECT pg_advisory_xact_lock(hashtext('admin-roles'))`,
          );
          if (await this.isLastActiveAdmin(manager)) {
            throw new AppException('ADMIN_LAST_ADMIN');
          }
        }

        const holds = await this.countHolds(manager, userId);
        if (holds.activeAssignments > 0 || holds.openComplaints > 0) {
          const requestedAt = user.deletionRequestedAt ?? new Date();
          if (!user.deletionRequestedAt) {
            await manager.update(User, userId, {
              deletionRequestedAt: requestedAt,
            });
          }
          return {
            status: 'on_hold',
            code: 'ACCOUNT_DELETION_ON_HOLD',
            message:
              'Your deletion request is on hold until active assignments and open moderation complaints are resolved.',
            deletionRequestedAt: requestedAt.toISOString(),
            holds,
          };
        }

        avatarToRemove = await this.anonymizeUser(manager, user);
        return {
          status: 'deleted',
          code: 'ACCOUNT_DELETED',
          message: 'Your account and personal data have been deleted.',
          deletionRequestedAt: null,
          holds,
        };
      },
    );

    if (avatarToRemove) {
      await this.storage.delete(avatarToRemove).catch(() => undefined);
    }
    return result;
  }

  /** Cancels a pending deletion request while the account is on retention hold. */
  async cancelDeletion(userId: number): Promise<MessageResponseDto> {
    const user = await this.dataSource.manager.findOne(User, {
      where: { id: userId },
    });
    if (!user || user.deletedAt) throw new AppException('USER_NOT_FOUND');
    if (user.deletionRequestedAt) {
      await this.dataSource.manager.update(User, userId, {
        deletionRequestedAt: null,
      });
    }
    return {
      code: 'ACCOUNT_DELETION_CANCELLED',
      message: 'Account deletion request has been cancelled.',
    };
  }

  /**
   * SRS 3.5.4: executes anonymisation within 24 hours after retention holds clear.
   * Returns the number of accounts anonymised in this sweep.
   */
  async processPendingDeletions(): Promise<number> {
    const pending = await this.dataSource.manager.find(User, {
      select: { id: true },
      where: {
        deletionRequestedAt: Not(IsNull()),
        deletedAt: IsNull(),
      },
    });
    let completed = 0;

    for (const candidate of pending) {
      let avatarToRemove: string | null = null;
      const executed = await this.dataSource.transaction(async (manager) => {
        const user = await manager.findOne(User, {
          where: { id: candidate.id },
          lock: { mode: 'pessimistic_write' },
        });
        if (!user || user.deletedAt || !user.deletionRequestedAt) return false;

        if (user.role === Role.Administrator) {
          await manager.query(
            `SELECT pg_advisory_xact_lock(hashtext('admin-roles'))`,
          );
          if (await this.isLastActiveAdmin(manager)) return false;
        }

        const holds = await this.countHolds(manager, user.id);
        if (holds.activeAssignments > 0 || holds.openComplaints > 0) {
          return false;
        }

        avatarToRemove = await this.anonymizeUser(manager, user);
        return true;
      });

      if (executed) {
        completed += 1;
        if (avatarToRemove) {
          await this.storage.delete(avatarToRemove).catch(() => undefined);
        }
      }
    }
    return completed;
  }

  private async isLastActiveAdmin(manager: EntityManager): Promise<boolean> {
    const count = await manager
      .createQueryBuilder(User, 'u')
      .where('u.role = :role', { role: Role.Administrator })
      .andWhere('u.deletedAt IS NULL')
      .andWhere('u.isConfirmedEmail = true')
      .andWhere('(u.blockedUntil IS NULL OR u.blockedUntil <= now())')
      .getCount();
    return count <= 1;
  }

  private async countHolds(
    manager: EntityManager,
    userId: number,
  ): Promise<AccountDeletionHoldsDto> {
    const [assignmentsRow, complaintsRow] = await Promise.all([
      manager.query<[{ count: string }]>(
        `SELECT (
           (SELECT COUNT(*) FROM "announcements" a
            LEFT JOIN "volunteers" v ON v."id" = a."volunteer_who_complete_id"
            WHERE a."status" = $1
              AND (a."user_id" = $3 OR v."user_id" = $3))
           +
           (SELECT COUNT(*) FROM "help_responses" hr
            LEFT JOIN "volunteers" v ON v."id" = hr."volunteer_id"
            WHERE hr."announcement_id" IS NULL
              AND hr."help_status" = $2
              AND (hr."requester_id" = $3 OR v."user_id" = $3))
         )::int AS count`,
        [AnnouncementStatus.InProgress, AnnouncementStatus.InProgress, userId],
      ),
      manager.query<[{ count: string }]>(
        `SELECT COUNT(*)::int AS count
         FROM "complaints" c
         WHERE c."status" = ANY($1::text[])
           AND (
             c."reporter_id" = $2
             OR (c."target_type" = $3 AND c."target_id" = $2)
             OR (c."target_type" = $4 AND EXISTS (
               SELECT 1 FROM "announcements" a WHERE a."id" = c."target_id" AND a."user_id" = $2
             ))
             OR (c."target_type" = $5 AND EXISTS (
               SELECT 1 FROM "gatherings" g WHERE g."id" = c."target_id" AND g."user_id" = $2
             ))
             OR (c."target_type" = $6 AND EXISTS (
               SELECT 1 FROM "comments" cm WHERE cm."id" = c."target_id" AND cm."author_id" = $2
             ))
             OR (c."target_type" = $7 AND EXISTS (
               SELECT 1 FROM "reported_messages" rm WHERE rm."id" = c."target_id" AND rm."author_id" = $2
             ))
           )`,
        [
          OPEN_COMPLAINT_STATUSES,
          userId,
          ComplaintTargetType.User,
          ComplaintTargetType.Announcement,
          ComplaintTargetType.Gathering,
          ComplaintTargetType.Comment,
          ComplaintTargetType.Message,
        ],
      ),
    ]);

    return {
      activeAssignments: Number(assignmentsRow[0]?.count ?? 0),
      openComplaints: Number(complaintsRow[0]?.count ?? 0),
    };
  }

  /**
   * Anonymises personal identifiers (name, email, phone, address, exact coordinates), soft-deletes
   * content, rejects pending responses, and revokes all active sessions while preserving immutable
   * audit log reference IDs.
   */
  private async anonymizeUser(
    manager: EntityManager,
    user: User,
  ): Promise<string | null> {
    const now = new Date();
    const avatarToRemove = STORAGE_KEY_REGEX.test(user.avatarUrl)
      ? user.avatarUrl
      : null;

    await manager.update(User, user.id, {
      firstName: 'Видалений',
      lastName: 'користувач',
      email: `deleted-${user.id}@deleted.invalid`,
      password: await bcrypt.hash(
        randomBytes(24).toString('hex'),
        this.config.bcryptRounds,
      ),
      phoneNumber: null,
      showPhoneToConfirmedPartner: false,
      emailNotificationsEnabled: false,
      defaultSearchRadiusKm: 10,
      birthDate: null,
      age: null,
      rnokpp: null,
      gender: null,
      avatarUrl: DEFAULT_AVATAR,
      blockedUntil: null,
      blockReason: null,
      twoFactorSecret: null,
      twoFactorEnabledAt: null,
      twoFactorLastStep: null,
      twoFactorFailedCount: 0,
      twoFactorLockedUntil: null,
      deletionRequestedAt: user.deletionRequestedAt ?? now,
      deletedAt: now,
    });

    await manager.update(
      Volunteer,
      { userId: user.id },
      {
        region: null,
        city: null,
        description: '',
        supportDescription: '',
        isShowMyProfile: false,
      },
    );
    await manager.update(
      PersonInNeed,
      { userId: user.id },
      { region: null, city: null, street: null, aboutMe: '' },
    );

    // Soft-delete owned announcements and erase exact coordinates & address text (SRS 3.2.22.5)
    await manager.update(
      Announcement,
      { userId: user.id },
      {
        status: AnnouncementStatus.Deleted,
        currentLocation: null,
        latitude: 0,
        longitude: 0,
        approxLatitude: 0,
        approxLongitude: 0,
      },
    );

    await manager.update(
      Gathering,
      { userId: user.id, status: Not(GatheringStatus.Deleted) },
      { status: GatheringStatus.Deleted },
    );

    // Reject pending help responses initiated by or directed to the deleted user
    await manager.query(
      `UPDATE "help_responses" hr
       SET "status" = 'Rejected'
       WHERE hr."status" = 'Pending'
         AND (
           hr."requester_id" = $1
           OR hr."volunteer_id" IN (SELECT "id" FROM "volunteers" WHERE "user_id" = $1)
         )`,
      [user.id],
    );

    await manager.delete(EmailVerificationToken, { userId: user.id });
    await manager.delete(PasswordResetToken, { userId: user.id });
    await manager.query(
      'UPDATE "user_sessions" SET "revoked_at" = now() WHERE "user_id" = $1 AND "revoked_at" IS NULL',
      [user.id],
    );

    return avatarToRemove;
  }
}
