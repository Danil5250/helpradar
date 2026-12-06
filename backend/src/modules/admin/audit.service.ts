import { Injectable } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { EntityManager, Repository } from 'typeorm';
import type { AuthUser } from '../auth/auth-user';
import {
  AdminAction,
  AdminAuditLog,
  type AuditDetails,
} from './entities/admin-audit-log.entity';

export interface AuditEntry {
  action: AdminAction;
  targetType: string;
  targetId?: number | null;
  targetLabel?: string | null;
  reason?: string | null;
  details?: AuditDetails;
}

export const AUDIT_PAGE_SIZE = 30;

/** Append-only audit log of administrator actions (SRS 3.5.4). */
@Injectable()
export class AuditService {
  constructor(
    @InjectRepository(AdminAuditLog)
    private readonly entries: Repository<AdminAuditLog>,
  ) {}

  /** Written inside the transaction of the action itself: either both are saved or neither. */
  async log(
    manager: EntityManager,
    admin: AuthUser,
    entry: AuditEntry,
  ): Promise<void> {
    await manager.insert(AdminAuditLog, {
      adminId: admin.id,
      adminName: `${admin.firstName} ${admin.lastName}`.trim().slice(0, 201),
      action: entry.action,
      targetType: entry.targetType,
      targetId: entry.targetId ?? null,
      targetLabel: entry.targetLabel?.slice(0, 255) ?? null,
      reason: entry.reason?.slice(0, 500) ?? null,
      details: entry.details ?? {},
    });
  }

  async list(query: {
    action?: string;
    targetType?: string;
    targetId?: number;
    page?: number;
  }) {
    const page = query.page ?? 1;
    const qb = this.entries.createQueryBuilder('e');
    if (query.action)
      qb.andWhere('e.action = :action', { action: query.action });
    if (query.targetType)
      qb.andWhere('e.targetType = :targetType', {
        targetType: query.targetType,
      });
    if (query.targetId)
      qb.andWhere('e.targetId = :targetId', { targetId: query.targetId });
    const rows = await qb
      .orderBy('e.createdAt', 'DESC')
      .addOrderBy('e.id', 'DESC')
      .offset((page - 1) * AUDIT_PAGE_SIZE)
      .limit(AUDIT_PAGE_SIZE + 1)
      .getMany();
    return {
      items: rows.slice(0, AUDIT_PAGE_SIZE).map((row) => ({
        id: Number(row.id),
        adminId: row.adminId,
        adminName: row.adminName,
        action: row.action,
        targetType: row.targetType,
        targetId: row.targetId,
        targetLabel: row.targetLabel,
        reason: row.reason,
        details: row.details,
        createdAt: row.createdAt.toISOString(),
      })),
      page,
      pageSize: AUDIT_PAGE_SIZE,
      hasMore: rows.length > AUDIT_PAGE_SIZE,
    };
  }
}
