import { CreateDateColumn, Entity, PrimaryColumn } from 'typeorm';

/** SRS 3.2.16: a user has blocked another one; neither of them can write to the other. */
@Entity('chat_blocks')
export class ChatBlock {
  @PrimaryColumn({ type: 'int' })
  blockerId: number;

  @PrimaryColumn({ type: 'int' })
  blockedId: number;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;
}
