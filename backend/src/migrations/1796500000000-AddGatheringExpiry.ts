import type { MigrationInterface, QueryRunner } from 'typeorm';

/**
 * SRS 3.2.25 - 3.2.26: a gathering runs for a chosen period, closes on its own at the end and can be
 * extended before it. Gatherings that exist already get 30 days from now, so none of them closes at once.
 */
export class AddGatheringExpiry1796500000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'ALTER TABLE "gatherings" ADD COLUMN "expires_at" timestamptz',
    );
    await queryRunner.query(
      `UPDATE "gatherings" SET "expires_at" = CASE
         WHEN "status" = 'Active' THEN now() + interval '30 days'
         ELSE coalesce("closed_at", "created_at")
       END`,
    );
    await queryRunner.query(
      'ALTER TABLE "gatherings" ALTER COLUMN "expires_at" SET NOT NULL',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_gatherings_status_expires" ON "gatherings" ("status", "expires_at")',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP INDEX "idx_gatherings_status_expires"');
    await queryRunner.query(
      'ALTER TABLE "gatherings" DROP COLUMN "expires_at"',
    );
  }
}
