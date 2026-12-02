import {
  Column,
  CreateDateColumn,
  Entity,
  Index,
  JoinColumn,
  ManyToOne,
  PrimaryColumn,
} from 'typeorm';
import { Gathering } from './gathering.entity';

export type DonationStatus = 'pending' | 'paid' | 'failed';

@Entity('gathering_donations')
@Index('idx_gathering_donations_paid', ['gatheringId'], {
  where: "status = 'paid'",
})
export class GatheringDonation {
  @PrimaryColumn({ type: 'varchar' })
  sessionId: string;

  @Column({ type: 'int' })
  gatheringId: number;

  @ManyToOne(() => Gathering, { onDelete: 'RESTRICT' })
  @JoinColumn({ name: 'gathering_id' })
  gathering: Gathering;

  @Column({ type: 'varchar' })
  accountId: string;

  /** Whole hryvnias, before processing fees. */
  @Column({ type: 'int' })
  amount: number;

  @Column({ type: 'varchar', default: 'pending' })
  status: DonationStatus;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;
}
