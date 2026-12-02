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
  VirtualColumn,
} from 'typeorm';
import { Category } from '../../categories/category.entity';
import { User } from '../../users/entities/user.entity';
import { GatheringPhoto } from './gathering-photo.entity';

export enum GatheringStatus {
  Active = 'Active',
  Closed = 'Closed',
  Deleted = 'Deleted',
}

/** SRS 3.4.4 Gathering class. */
@Entity('gatherings')
@Index('idx_gatherings_status_created', ['status', 'createdAt'])
@Index('idx_gatherings_user', ['userId'])
@Check('chk_gatherings_goal', '"goal" > 0')
@Check('chk_gatherings_collected', '"collected" >= 0')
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

  @VirtualColumn({
    type: 'float8',
    query: (alias) =>
      `SELECT COALESCE(SUM(d.amount), 0)::float8 FROM gathering_donations d WHERE d.gathering_id = ${alias}.id AND d.status = 'paid'`,
  })
  stripeCollected: number;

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

  @Column({ type: 'boolean', default: false })
  isFlaggedForModeration: boolean;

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
