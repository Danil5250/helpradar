import {
  Column,
  CreateDateColumn,
  Entity,
  Index,
  JoinColumn,
  ManyToOne,
  PrimaryGeneratedColumn,
} from 'typeorm';
import { Gathering } from './gathering.entity';

/** Changes to the manual balance after publication, excluding card payments. */
@Entity('gathering_balance_changes')
@Index('idx_balance_changes_gathering', ['gatheringId', 'changedAt'])
export class GatheringBalanceChange {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'int' })
  gatheringId: number;

  @ManyToOne(() => Gathering, { onDelete: 'CASCADE', nullable: false })
  @JoinColumn({ name: 'gathering_id' })
  gathering: Gathering;

  @Column({ type: 'int' })
  delta: number;

  @CreateDateColumn({ type: 'timestamptz' })
  changedAt: Date;
}
