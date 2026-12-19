import {
  Column,
  CreateDateColumn,
  Entity,
  Index,
  JoinColumn,
  ManyToOne,
  PrimaryGeneratedColumn,
} from 'typeorm';
import { User } from '../../users/entities/user.entity';
import type { NotificationType } from '../notification.types';

/** Persistent in-app notification delivered alongside transactional e-mails (SRS 3.2.5, 3.2.10-11, 3.2.14, 3.2.21-22). */
@Entity('notifications')
@Index('idx_notifications_user_created', ['userId', 'createdAt', 'id'])
@Index('idx_notifications_user_unread', ['userId'], {
  where: '"read_at" IS NULL',
})
export class Notification {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'int' })
  userId: number;

  @Column({ type: 'varchar', length: 48 })
  type: NotificationType;

  @Column({ type: 'varchar', length: 200 })
  titleUk: string;

  @Column({ type: 'varchar', length: 200 })
  titleEn: string;

  @Column({ type: 'varchar', length: 1000 })
  bodyUk: string;

  @Column({ type: 'varchar', length: 1000 })
  bodyEn: string;

  @Column({ type: 'varchar', length: 255, nullable: true })
  link: string | null;

  @Column({ type: 'timestamptz', nullable: true })
  readAt: Date | null;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;

  @ManyToOne(() => User, { onDelete: 'CASCADE' })
  @JoinColumn({ name: 'user_id' })
  user?: User;
}
