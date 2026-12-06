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

export interface ReportedAttachment {
  type: string;
  name: string;
  url: string;
}

/**
 * A chat message somebody reported (SRS 3.4.12, target type Message). Messages live in Stream, so the
 * server keeps a copy of the reported one: the administrator sees what was reported even if it changes,
 * and complaints keep pointing at an integer id like every other object.
 */
@Entity('reported_messages')
export class ReportedMessage {
  @PrimaryGeneratedColumn()
  id: number;

  @Index('uq_reported_messages_stream_id', { unique: true })
  @Column({ type: 'varchar', length: 64 })
  streamMessageId: string;

  /** Stream channel id (the chat_dialogs id). */
  @Column({ type: 'varchar', length: 64 })
  channelId: string;

  @Column({ type: 'int' })
  authorId: number;

  @ManyToOne(() => User, { onDelete: 'CASCADE' })
  @JoinColumn({ name: 'author_id' })
  author?: User;

  @Column({ type: 'text', default: '' })
  text: string;

  @Column({ type: 'jsonb', default: () => "'[]'" })
  attachments: ReportedAttachment[];

  @Column({ type: 'timestamptz' })
  sentAt: Date;

  /** Removed from the chat by an administrator. */
  @Column({ type: 'timestamptz', nullable: true })
  deletedAt: Date | null;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;
}
