import type { MigrationInterface, QueryRunner } from 'typeorm';

/** SRS 3.2.21 / 3.4.12: complaints about chat messages keep a copy of the reported message. */
export class AddReportedMessages1796600000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      `CREATE TABLE "reported_messages" (
         "id" SERIAL PRIMARY KEY,
         "stream_message_id" varchar(64) NOT NULL,
         "channel_id" varchar(64) NOT NULL,
         "author_id" integer NOT NULL REFERENCES "users" ("id") ON DELETE CASCADE,
         "text" text NOT NULL DEFAULT '',
         "attachments" jsonb NOT NULL DEFAULT '[]',
         "sent_at" timestamptz NOT NULL,
         "deleted_at" timestamptz,
         "created_at" timestamptz NOT NULL DEFAULT now()
       )`,
    );
    await queryRunner.query(
      'CREATE UNIQUE INDEX "uq_reported_messages_stream_id" ON "reported_messages" ("stream_message_id")',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP TABLE "reported_messages"');
  }
}
