import {
  Check,
  Column,
  CreateDateColumn,
  Entity,
  Index,
  JoinColumn,
  ManyToOne,
  PrimaryGeneratedColumn,
  UpdateDateColumn,
} from 'typeorm';
import { Gathering } from '../../gatherings/entities/gathering.entity';

/** Invoice statuses of Plata by mono, plus `created` for a donation whose invoice is not made yet. */
export type DonationStatus =
  | 'created'
  | 'processing'
  | 'hold'
  | 'success'
  | 'failure'
  | 'reversed'
  | 'expired';

export const DONATION_STATUSES: readonly DonationStatus[] = [
  'created',
  'processing',
  'hold',
  'success',
  'failure',
  'reversed',
  'expired',
];

/** A card donation to a gathering, paid through a monobank invoice. */
@Entity('gathering_donations')
@Index('idx_gathering_donations_gathering', ['gatheringId'])
@Index('uq_gathering_donations_reference', ['reference'], { unique: true })
@Index('uq_gathering_donations_invoice', ['invoiceId'], { unique: true })
@Check('chk_gathering_donations_amount', '"amount" > 0')
export class GatheringDonation {
  @PrimaryGeneratedColumn()
  id: number;

  /** Our own unique id, sent to monobank as merchantPaymInfo.reference. */
  @Column({ type: 'uuid' })
  reference: string;

  /** Null until monobank has created the invoice. */
  @Column({ type: 'varchar', length: 64, nullable: true })
  invoiceId: string | null;

  @Column({ type: 'int' })
  gatheringId: number;

  @ManyToOne(() => Gathering, { onDelete: 'RESTRICT' })
  @JoinColumn({ name: 'gathering_id' })
  gathering: Gathering;

  /** Whole hryvnias. */
  @Column({ type: 'int' })
  amount: number;

  @Column({ type: 'smallint', default: 980 })
  ccy: number;

  @Column({ type: 'varchar', length: 16, default: 'created' })
  status: DonationStatus;

  @Column({ type: 'varchar', length: 255, nullable: true })
  failureReason: string | null;

  /** `modifiedDate` of the newest monobank event that was applied. */
  @Column({ type: 'timestamptz', nullable: true })
  lastModifiedDate: Date | null;

  /** Time of the successful credit, unchanged by duplicate success events. */
  @Column({ type: 'timestamptz', nullable: true })
  paidAt: Date | null;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;

  @UpdateDateColumn({ type: 'timestamptz' })
  updatedAt: Date;
}
