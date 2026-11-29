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

export const GATHERING_PHOTO_KINDS = ['photo', 'report'] as const;
export type GatheringPhotoKind = (typeof GATHERING_PHOTO_KINDS)[number];

/** Photo of a gathering or of its report; the file itself lives in the file storage. */
@Entity('gathering_photos')
@Index('idx_gathering_photos_gathering', ['gatheringId'])
export class GatheringPhoto {
  @PrimaryGeneratedColumn()
  id: number;

  @Column({ type: 'int' })
  gatheringId: number;

  @Column({ type: 'varchar', length: 16 })
  kind: GatheringPhotoKind;

  @Column({ type: 'varchar', length: 100, unique: true })
  storageKey: string;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;

  @ManyToOne(() => Gathering, (gathering) => gathering.photos, {
    onDelete: 'CASCADE',
  })
  @JoinColumn({ name: 'gathering_id' })
  gathering: Gathering;
}
