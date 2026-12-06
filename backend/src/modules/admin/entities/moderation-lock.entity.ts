import { Column, Entity, PrimaryColumn } from 'typeorm';

/** SRS 3.2.21.3 step 2: an opened moderation item is locked for the other administrators. */
@Entity('moderation_locks')
export class ModerationLock {
  @PrimaryColumn({ type: 'varchar', length: 16 })
  targetType: string;

  @PrimaryColumn({ type: 'int' })
  targetId: number;

  @Column({ type: 'int' })
  adminId: number;

  @Column({ type: 'timestamptz' })
  lockedUntil: Date;
}
