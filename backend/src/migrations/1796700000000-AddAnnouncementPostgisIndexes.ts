import type { MigrationInterface, QueryRunner } from 'typeorm';

/** Index the public geography expression used by radius searches. */
export class AddAnnouncementPostgisIndexes1796700000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    const [{ available }] = (await queryRunner.query(
      "SELECT EXISTS (SELECT 1 FROM pg_available_extensions WHERE name = 'postgis') AS available",
    )) as [{ available: boolean }];
    if (!available) return;
    await queryRunner.query('CREATE EXTENSION IF NOT EXISTS postgis');
    await queryRunner.query(`CREATE INDEX "idx_announcements_approx_geography" ON "announcements" USING GIST
      ((ST_SetSRID(ST_MakePoint("approx_longitude"::double precision, "approx_latitude"::double precision), 4326)::geography))`);
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'DROP INDEX IF EXISTS "idx_announcements_approx_geography"',
    );
  }
}
