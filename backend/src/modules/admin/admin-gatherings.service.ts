import { Injectable } from '@nestjs/common';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource } from 'typeorm';
import { GatheringStatus } from '../gatherings/entities/gathering.entity';

export const ADMIN_GATHERINGS_PAGE_SIZE = 20;

/** SRS 3.2.21: list all gatherings for proactive moderation, with search and filters. */
@Injectable()
export class AdminGatheringsService {
  constructor(@InjectDataSource() private readonly dataSource: DataSource) {}

  async list(query: {
    q?: string;
    status?: GatheringStatus;
    sort?: 'date' | 'complaints';
    page?: number;
  }) {
    const page = query.page ?? 1;
    const where: string[] = [];
    const params: unknown[] = [];

    if (query.q?.trim()) {
      params.push(`%${query.q.trim().replace(/[\\%_]/g, (m) => `\\${m}`)}%`);
      where.push(
        `("g"."title" ILIKE $${params.length} OR concat("u"."first_name", ' ', "u"."last_name") COLLATE "und-x-icu" ILIKE $${params.length})`,
      );
    }

    if (query.status) {
      params.push(query.status);
      where.push(`"g"."status" = $${params.length}`);
    } else {
      where.push(`"g"."status" <> '${GatheringStatus.Deleted}'`);
    }

    const filter = where.length ? `WHERE ${where.join(' AND ')}` : '';
    const order =
      query.sort === 'complaints'
        ? '"complaints" DESC, "g"."created_at" DESC, "g"."id" DESC'
        : '"g"."created_at" DESC, "g"."id" DESC';

    const [{ total }] = await this.dataSource.query<Array<{ total: string }>>(
      `SELECT count(*) AS "total"
       FROM "gatherings" "g"
       JOIN "users" "u" ON "u"."id" = "g"."user_id"
       ${filter}`,
      params,
    );

    const rows = await this.dataSource.query<Array<Record<string, any>>>(
      `SELECT "g"."id", "g"."title", "g"."status", "g"."goal",
              ("g"."collected" + "g"."card_collected") AS "collected",
              "g"."is_urgent", "g"."is_flagged_for_moderation", "g"."moderation_note",
              "g"."created_at", "g"."expires_at", "g"."user_id",
              concat("u"."first_name", ' ', "u"."last_name") AS "author_name",
              (SELECT count(*) FROM "complaints" "c"
               WHERE "c"."target_type" = 'Gathering'
                 AND "c"."target_id" = "g"."id"
                 AND "c"."status" IN ('Pending', 'InReview'))::int AS "complaints"
       FROM "gatherings" "g"
       JOIN "users" "u" ON "u"."id" = "g"."user_id"
       ${filter}
       ORDER BY ${order}
       LIMIT ${ADMIN_GATHERINGS_PAGE_SIZE} OFFSET ${(page - 1) * ADMIN_GATHERINGS_PAGE_SIZE}`,
      params,
    );

    return {
      items: rows.map((row) => ({
        id: Number(row.id),
        title: row.title as string,
        status: row.status as GatheringStatus,
        goal: Number(row.goal),
        collected: Number(row.collected),
        isUrgent: Boolean(row.is_urgent),
        flagged: Boolean(row.is_flagged_for_moderation),
        moderationNote: (row.moderation_note as string | null) ?? null,
        createdAt: new Date(row.created_at).toISOString(),
        expiresAt: new Date(row.expires_at).toISOString(),
        authorId: Number(row.user_id),
        authorName: String(row.author_name ?? '').trim(),
        complaints: Number(row.complaints ?? 0),
      })),
      total: Number(total),
      page,
      pageSize: ADMIN_GATHERINGS_PAGE_SIZE,
    };
  }
}
