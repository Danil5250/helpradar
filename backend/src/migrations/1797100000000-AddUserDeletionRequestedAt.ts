import type { MigrationInterface, QueryRunner } from 'typeorm';

/**
 * SRS 3.2.22.5 / 3.5.4: track self-service account deletion requests placed on a retention hold
 * until active InProgress assignments and open moderation complaints are resolved.
 */
export class AddUserDeletionRequestedAt1797100000000 implements MigrationInterface {
  name = 'AddUserDeletionRequestedAt1797100000000';

  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'ALTER TABLE "users" ADD COLUMN "deletion_requested_at" timestamptz',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_users_deletion_pending" ON "users" ("deletion_requested_at") WHERE "deletion_requested_at" IS NOT NULL AND "deleted_at" IS NULL',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP INDEX "idx_users_deletion_pending"');
    await queryRunner.query(
      'ALTER TABLE "users" DROP COLUMN "deletion_requested_at"',
    );
  }
}
