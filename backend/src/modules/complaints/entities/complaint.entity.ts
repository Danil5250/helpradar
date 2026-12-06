import {
  Column,
  CreateDateColumn,
  Entity,
  JoinColumn,
  ManyToOne,
  PrimaryGeneratedColumn,
} from 'typeorm';
import { User } from '../../users/entities/user.entity';
import {
  ComplaintReason,
  ComplaintStatus,
  ComplaintTargetType,
} from '../complaint.types';

/** SRS 3.4.12 Complaint class: a user's report about content or another user (data store of 3.2.21). */
@Entity('complaints')
export class Complaint {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'varchar', length: 32 })
  reason: ComplaintReason;

  @Column({ type: 'varchar', length: 500, default: '' })
  comment: string;

  @Column({ type: 'varchar', length: 16 })
  targetType: ComplaintTargetType;

  @Column({ type: 'int' })
  targetId: number;

  @Column({ type: 'varchar', length: 16, default: ComplaintStatus.Pending })
  status: ComplaintStatus;

  /** The administrator's decision and reason (SRS 3.2.21.3 step 4). */
  @Column({ type: 'varchar', length: 500, nullable: true })
  decision: string | null;

  @Column({ type: 'int' })
  reporterId: number;

  @Column({ type: 'int', nullable: true })
  reviewerId: number | null;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;

  @Column({ type: 'timestamptz', nullable: true })
  resolvedAt: Date | null;

  @ManyToOne(() => User, { onDelete: 'RESTRICT' })
  @JoinColumn({ name: 'reporter_id' })
  reporter?: User;

  @ManyToOne(() => User, { onDelete: 'RESTRICT', nullable: true })
  @JoinColumn({ name: 'reviewer_id' })
  reviewer?: User | null;
}
