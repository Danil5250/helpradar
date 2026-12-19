import {
  Check,
  Column,
  CreateDateColumn,
  Entity,
  Index,
  JoinColumn,
  ManyToOne,
  OneToMany,
  PrimaryGeneratedColumn,
} from 'typeorm';
import { Category } from '../../categories/category.entity';
import { User } from '../../users/entities/user.entity';
import { GatheringPhoto } from './gathering-photo.entity';

export enum GatheringStatus {
  Active = 'Active',
  Closed = 'Closed',
  /** Suspended by an administrator (SRS 3.2.21): not public, donations are off. */
  Hidden = 'Hidden',
  Deleted = 'Deleted',
}

/** SRS 3.4.4 Gathering class. */
@Entity('gatherings')
@Index('idx_gatherings_status_created', ['status', 'createdAt'])
@Index('idx_gatherings_status_expires', ['status', 'expiresAt'])
@Index('idx_gatherings_user', ['userId'])
@Check('chk_gatherings_goal', '"goal" > 0')
@Check('chk_gatherings_collected', '"collected" >= 0')
@Check('chk_gatherings_card_collected', '"card_collected" >= 0')
export class Gathering {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'varchar', length: 100 })
  title: string;

  @Column({ type: 'text' })
  description: string;

  @Column({ type: 'varchar', length: 225 })
  whoNeedsHelp: string;

  @Column({ type: 'varchar', length: 225 })
  whereSpent: string;

  /** Whole hryvnias. */
  @Column({ type: 'int' })
  goal: number;

  /** Entered by the author; may exceed the goal. */
  @Column({ type: 'int', default: 0 })
  collected: number;

  /** Confirmed card donations (monobank acquiring); changed only by the payments module. */
  @Column({ type: 'int', default: 0 })
  cardCollected: number;

  @Column({ type: 'varchar', length: 100 })
  jarUrl: string;

  @Column({ type: 'boolean', default: false })
  isUrgent: boolean;

  @Column({ type: 'varchar', length: 16, default: GatheringStatus.Active })
  status: GatheringStatus;

  @Column({ type: 'text', nullable: true })
  report: string | null;

  @Column({ type: 'timestamptz', nullable: true })
  closedAt: Date | null;

  /** SRS 3.2.25 - 3.2.26: the end of the gathering; it closes on its own then and can be extended before. */
  @Column({ type: 'timestamptz' })
  expiresAt: Date;

  /** Set once the 24-hour expiry reminder has been sent for the current deadline. */
  @Column({ type: 'timestamptz', nullable: true })
  expiryReminderSentAt: Date | null;

  @Column({ type: 'boolean', default: false })
  isFlaggedForModeration: boolean;

  /** Reason of the last moderation decision shown to the author (hidden, changes requested). */
  @Column({ type: 'varchar', length: 500, nullable: true })
  moderationNote: string | null;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;

  @Column({ type: 'int' })
  categoryId: number;

  @Column({ type: 'int' })
  userId: number;

  @ManyToOne(() => Category, { onDelete: 'RESTRICT' })
  @JoinColumn({ name: 'category_id' })
  category: Category;

  @ManyToOne(() => User, { onDelete: 'CASCADE' })
  @JoinColumn({ name: 'user_id' })
  user: User;

  @OneToMany(() => GatheringPhoto, (photo) => photo.gathering)
  photos?: GatheringPhoto[];
}
