import type { MigrationInterface, QueryRunner } from 'typeorm';
import { feedVector } from '../common/feed-search';

export class AddFeedSearchIndexes1796900000000 implements MigrationInterface {
  async up(runner: QueryRunner): Promise<void> {
    for (const table of ['announcements', 'gatherings']) {
      await runner.query(
        `CREATE INDEX idx_${table}_search ON ${table} USING GIN ((${feedVector()}))`,
      );
    }
  }

  async down(runner: QueryRunner): Promise<void> {
    await runner.query('DROP INDEX idx_gatherings_search');
    await runner.query('DROP INDEX idx_announcements_search');
  }
}
