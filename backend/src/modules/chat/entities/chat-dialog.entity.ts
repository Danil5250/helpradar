import {
  Column,
  CreateDateColumn,
  Entity,
  Index,
  PrimaryColumn,
} from 'typeorm';

/** Which dialogues exist and between whom; the messages themselves are stored in Stream. */
@Entity('chat_dialogs')
@Index('idx_chat_dialogs_first', ['firstUserId'])
@Index('idx_chat_dialogs_second', ['secondUserId'])
export class ChatDialog {
  /** Stream channel id. */
  @PrimaryColumn({ type: 'varchar', length: 64 })
  id: string;

  @Column({ type: 'varchar', length: 16 })
  subject: 'announcement' | 'gathering';

  @Column({ type: 'int' })
  subjectId: number;

  /** The smaller of the two user ids. */
  @Column({ type: 'int' })
  firstUserId: number;

  @Column({ type: 'int' })
  secondUserId: number;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;
}
