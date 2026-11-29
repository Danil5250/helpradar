import { MigrationInterface, QueryRunner } from 'typeorm';

export class AddChatDialogsAndBlocks1796100000000 implements MigrationInterface {
  name = 'AddChatDialogsAndBlocks1796100000000';

  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(`CREATE TABLE "chat_dialogs" (
      "id" varchar(64) PRIMARY KEY,
      "subject" varchar(16) NOT NULL,
      "subject_id" integer NOT NULL,
      "first_user_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
      "second_user_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
      "created_at" timestamptz NOT NULL DEFAULT now()
    )`);
    await queryRunner.query(
      'CREATE INDEX "idx_chat_dialogs_first" ON "chat_dialogs" ("first_user_id")',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_chat_dialogs_second" ON "chat_dialogs" ("second_user_id")',
    );
    await queryRunner.query(`CREATE TABLE "chat_blocks" (
      "blocker_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
      "blocked_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
      "created_at" timestamptz NOT NULL DEFAULT now(),
      PRIMARY KEY ("blocker_id", "blocked_id")
    )`);
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP TABLE "chat_blocks"');
    await queryRunner.query('DROP TABLE "chat_dialogs"');
  }
}
