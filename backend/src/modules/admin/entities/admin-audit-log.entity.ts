import {
  Column,
  CreateDateColumn,
  Entity,
  PrimaryGeneratedColumn,
} from 'typeorm';

/** Actions written to the audit log (SRS 3.2.21 - 3.2.23, 3.5.4). */
export type AdminAction =
  | 'two_factor_enabled'
  | 'moderation_approve'
  | 'moderation_hide'
  | 'moderation_delete'
  | 'moderation_request_changes'
  | 'moderation_restore'
  | 'user_block'
  | 'user_unblock'
  | 'user_grant_admin'
  | 'user_revoke_admin'
  | 'user_delete'
  | 'category_create'
  | 'category_update'
  | 'category_delete';

/** Small facts kept with an entry (previous status, block duration ...). */
export type AuditDetails = Record<string, string | number | boolean | null>;

/**
 * SRS 3.5.4: immutable audit log. A database trigger refuses UPDATE, DELETE and TRUNCATE, and the
 * application only ever inserts rows. The administrator's name is copied, so the entry stays readable.
 */
@Entity('admin_audit_log')
export class AdminAuditLog {
  @PrimaryGeneratedColumn({ type: 'bigint' })
  id: string;

  @Column({ type: 'int' })
  adminId: number;

  @Column({ type: 'varchar', length: 201 })
  adminName: string;

  @Column({ type: 'varchar', length: 48 })
  action: AdminAction;

  @Column({ type: 'varchar', length: 16 })
  targetType: string;

  @Column({ type: 'int', nullable: true })
  targetId: number | null;

  @Column({ type: 'varchar', length: 255, nullable: true })
  targetLabel: string | null;

  @Column({ type: 'varchar', length: 500, nullable: true })
  reason: string | null;

  @Column({ type: 'jsonb', default: {} })
  details: AuditDetails;

  @CreateDateColumn({ type: 'timestamptz' })
  createdAt: Date;
}
