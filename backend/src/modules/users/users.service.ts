import { Injectable } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import { SignedUrlService } from '../storage/signed-url.service';
import { Role } from './enums/role.enum';
import { PersonInNeed } from './entities/person-in-need.entity';
import {
  DEFAULT_SEARCH_RADII_KM,
  DefaultSearchRadiusKm,
  User,
} from './entities/user.entity';
import { Volunteer } from './entities/volunteer.entity';
import { UserResponseDto } from './dto/user.response.dto';

export const normalizeEmail = (email: string): string =>
  email.trim().toLowerCase();

@Injectable()
export class UsersService {
  constructor(
    @InjectRepository(User) private readonly users: Repository<User>,
    @InjectRepository(PersonInNeed)
    private readonly personsInNeed: Repository<PersonInNeed>,
    @InjectRepository(Volunteer)
    private readonly volunteers: Repository<Volunteer>,
    private readonly signer: SignedUrlService,
  ) {}

  findById(id: number): Promise<User | null> {
    return this.users.findOneBy({ id });
  }

  findByEmail(email: string): Promise<User | null> {
    return this.users.findOneBy({ email: normalizeEmail(email) });
  }

  /** The password hash is excluded from normal queries and must be requested explicitly. */
  findByEmailWithPassword(email: string): Promise<User | null> {
    return this.users
      .createQueryBuilder('user')
      .addSelect('user.password')
      .where('user.email = :email', { email: normalizeEmail(email) })
      .getOne();
  }

  async getCity(user: Pick<User, 'id' | 'role'>): Promise<string | null> {
    if (user.role === Role.Volunteer) {
      return (
        (await this.volunteers.findOneBy({ userId: user.id }))?.city ?? null
      );
    }
    if (user.role === Role.PersonInNeed) {
      return (
        (await this.personsInNeed.findOneBy({ userId: user.id }))?.city ?? null
      );
    }
    return null;
  }

  async toView(user: User): Promise<UserResponseDto> {
    return {
      id: user.id,
      firstName: user.firstName,
      lastName: user.lastName,
      email: user.email,
      role: user.role,
      phoneNumber: user.phoneNumber,
      city: await this.getCity(user),
      avatarUrl: this.signer.resolve(user.avatarUrl),
      defaultSearchRadiusKm: DEFAULT_SEARCH_RADII_KM.includes(
        user.defaultSearchRadiusKm as DefaultSearchRadiusKm,
      )
        ? (user.defaultSearchRadiusKm as DefaultSearchRadiusKm)
        : 10,
    };
  }
}

export function isBlocked(
  user: Pick<User, 'blockedUntil'>,
  now = new Date(),
): boolean {
  return !!user.blockedUntil && user.blockedUntil.getTime() > now.getTime();
}

/** "Permanent" is stored as a date far in the future, so the existing block checks keep working. */
export const PERMANENT_BLOCK = new Date('9999-12-31T00:00:00.000Z');

/**
 * SRS 3.2.2.5: "Your account is blocked until [date]. Reason: [reason]." A permanent block says so
 * instead of showing its technical end date.
 */
export function blockedException(
  user: Pick<User, 'blockedUntil' | 'blockReason'>,
): AppException {
  const until = user.blockedUntil as Date;
  const reason = user.blockReason?.trim() || 'not specified';
  const permanent = until.getTime() >= PERMANENT_BLOCK.getTime();
  return new AppException(
    'ACCOUNT_BLOCKED',
    {
      blockedUntil: until.toISOString(),
      blockedPermanently: permanent,
      reason: user.blockReason ?? null,
    },
    permanent
      ? `Your account is blocked permanently. Reason: ${reason}.`
      : `Your account is blocked until ${until.toISOString().slice(0, 10)}. Reason: ${reason}.`,
  );
}
