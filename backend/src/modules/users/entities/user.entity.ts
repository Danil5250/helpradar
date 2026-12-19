import {
  Column,
  CreateDateColumn,
  Entity,
  OneToMany,
  OneToOne,
  PrimaryGeneratedColumn,
} from 'typeorm';
import { Announcement } from '../../announcement/entities/announcement.entity';
import { GenderType } from '../enums/gender.enum';
import { Role } from '../enums/role.enum';
import { PersonInNeed } from './person-in-need.entity';
import { Volunteer } from './volunteer.entity';

export const DEFAULT_SEARCH_RADII_KM = [1, 5, 10, 25, 50] as const;
export type DefaultSearchRadiusKm = (typeof DEFAULT_SEARCH_RADII_KM)[number];

/** SRS 3.4.8 User class (data store D1). `createdAt` is added to support 3.2.1.3 step 9. */
@Entity('users')
export class User {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'varchar', length: 100 })
  firstName: string;

  @Column({ type: 'varchar', length: 100 })
  lastName: string;

  /** Salted bcrypt hash (SRS 3.5.4); never selected unless explicitly requested. */
  @Column({ type: 'varchar', length: 255, select: false })
  password: string;

  @Column({ type: 'varchar', length: 254, unique: true })
  email: string;

  @Column({ type: 'varchar', length: 16, nullable: true })
  phoneNumber: string | null;

  @Column({ type: 'date', nullable: true })
  birthDate: string | null;

  @Column({ type: 'int', nullable: true })
  age: number | null;

  @Column({
    type: 'enum',
    enum: Role,
    enumName: 'user_role',
    default: Role.Guest,
  })
  role: Role;

  @Column({
    type: 'enum',
    enum: GenderType,
    enumName: 'gender_type',
    nullable: true,
  })
  gender: GenderType | null;

  @Column({ type: 'bigint', unique: true, nullable: true })
  rnokpp: string | null;

  @Column({ type: 'varchar', length: 255, default: '/avatar-placeholder.svg' })
  avatarUrl: string;

  @Column({ type: 'boolean', default: false })
  isPhoneVerified: boolean;

  @Column({ type: 'boolean', default: false })
  isConfirmedEmail: boolean;

  /** SRS 3.2.12.3(b): opt-in for non-mandatory notification e-mails (default true). */
  @Column({ type: 'boolean', default: true })
  emailNotificationsEnabled: boolean;

  /** SRS 3.2.12.3(d): preferred language for UI and automated e-mails (default UK). */
  @Column({ type: 'varchar', length: 2, default: 'uk' })
  preferredLanguage: 'uk' | 'en';

  /** SRS 3.2.12.3(a): allow active InProgress help partner to see phoneNumber (default false). */
  @Column({ type: 'boolean', default: false })
  showPhoneToConfirmedPartner: boolean;

  /** SRS 3.2.12.3(c): default search radius in km (1, 5, 10, 25, 50; default 10). */
  @Column({ type: 'smallint', default: 10 })
  defaultSearchRadiusKm: DefaultSearchRadiusKm;

  @Column({ type: 'timestamptz', nullable: true })
  blockedUntil: Date | null;

  @Column({ type: 'varchar', length: 500, nullable: true })
  blockReason: string | null;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;

  /** Administrators only (SRS 3.2.21.1): AES-256-GCM encrypted TOTP secret; enabled once a code was confirmed. */
  @Column({ type: 'varchar', length: 255, nullable: true, select: false })
  twoFactorSecret: string | null;

  @Column({ type: 'timestamptz', nullable: true })
  twoFactorEnabledAt: Date | null;

  /** Last accepted 30-second time step: a code cannot be used twice. */
  @Column({ type: 'bigint', nullable: true, select: false })
  twoFactorLastStep: string | null;

  @Column({ type: 'int', default: 0, select: false })
  twoFactorFailedCount: number;

  @Column({ type: 'timestamptz', nullable: true, select: false })
  twoFactorLockedUntil: Date | null;

  /** Set when the user requested self-service deletion while on a retention hold (SRS 3.2.22.5). */
  @Column({ type: 'timestamptz', nullable: true })
  deletionRequestedAt: Date | null;

  /** Set when an account was deleted: personal data is anonymised, the row is kept for the audit trail. */
  @Column({ type: 'timestamptz', nullable: true })
  deletedAt: Date | null;

  @OneToOne(() => PersonInNeed, (profile) => profile.user)
  personInNeed?: PersonInNeed;

  @OneToOne(() => Volunteer, (profile) => profile.user)
  volunteer?: Volunteer;

  @OneToMany(() => Announcement, (announcement) => announcement.user)
  announcements?: Announcement[];
}
