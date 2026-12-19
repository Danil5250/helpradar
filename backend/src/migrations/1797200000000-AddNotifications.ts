import type { MigrationInterface, QueryRunner } from 'typeorm';

/**
 * In-app & e-mail notification system (SRS 3.2.5, 3.2.10, 3.2.11, 3.2.12.3, 3.2.14, 3.2.16, 3.2.21, 3.2.22).
 */
export class AddNotifications1797200000000 implements MigrationInterface {
  name = 'AddNotifications1797200000000';

  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'ALTER TABLE "users" ADD COLUMN "email_notifications_enabled" boolean NOT NULL DEFAULT true',
    );
    await queryRunner.query(
      `ALTER TABLE "users" ADD COLUMN "preferred_language" varchar(2) NOT NULL DEFAULT 'uk' CHECK ("preferred_language" IN ('uk', 'en'))`,
    );
    await queryRunner.query(
      'ALTER TABLE "gatherings" ADD COLUMN "expiry_reminder_sent_at" timestamptz',
    );
    await queryRunner.query(
      'ALTER TABLE "chat_dialogs" ADD COLUMN "last_notified_message_id" varchar(64), ADD COLUMN "last_notified_at" timestamptz',
    );
    await queryRunner.query(`
      CREATE TABLE "notifications" (
        "id" serial PRIMARY KEY,
        "user_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
        "type" varchar(48) NOT NULL,
        "title_uk" varchar(200) NOT NULL,
        "title_en" varchar(200) NOT NULL,
        "body_uk" varchar(1000) NOT NULL,
        "body_en" varchar(1000) NOT NULL,
        "link" varchar(255),
        "read_at" timestamptz,
        "created_at" timestamptz NOT NULL DEFAULT now()
      )`);
    await queryRunner.query(
      'CREATE INDEX "idx_notifications_user_created" ON "notifications" ("user_id", "created_at" DESC, "id" DESC)',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_notifications_user_unread" ON "notifications" ("user_id") WHERE "read_at" IS NULL',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP INDEX "idx_notifications_user_unread"');
    await queryRunner.query('DROP INDEX "idx_notifications_user_created"');
    await queryRunner.query('DROP TABLE "notifications"');
    await queryRunner.query(
      'ALTER TABLE "chat_dialogs" DROP COLUMN "last_notified_at", DROP COLUMN "last_notified_message_id"',
    );
    await queryRunner.query(
      'ALTER TABLE "gatherings" DROP COLUMN "expiry_reminder_sent_at"',
    );
    await queryRunner.query(
      'ALTER TABLE "users" DROP COLUMN "preferred_language"',
    );
    await queryRunner.query(
      'ALTER TABLE "users" DROP COLUMN "email_notifications_enabled"',
    );
  }
}
