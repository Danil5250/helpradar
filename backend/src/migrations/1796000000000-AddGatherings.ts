import { MigrationInterface, QueryRunner } from 'typeorm';

export class AddGatherings1796000000000 implements MigrationInterface {
  name = 'AddGatherings1796000000000';

  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(`CREATE TABLE "gatherings" (
      "id" SERIAL PRIMARY KEY,
      "title" varchar(100) NOT NULL,
      "description" text NOT NULL,
      "who_needs_help" varchar(225) NOT NULL,
      "where_spent" varchar(225) NOT NULL,
      "goal" integer NOT NULL,
      "collected" integer NOT NULL DEFAULT 0,
      "jar_url" varchar(100) NOT NULL,
      "is_urgent" boolean NOT NULL DEFAULT false,
      "status" varchar(16) NOT NULL DEFAULT 'Active',
      "report" text,
      "closed_at" timestamptz,
      "is_flagged_for_moderation" boolean NOT NULL DEFAULT false,
      "created_at" timestamptz NOT NULL DEFAULT now(),
      "category_id" integer NOT NULL REFERENCES "categories"("id") ON DELETE RESTRICT,
      "user_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
      CONSTRAINT "chk_gatherings_goal" CHECK ("goal" > 0),
      CONSTRAINT "chk_gatherings_collected" CHECK ("collected" >= 0)
    )`);
    await queryRunner.query(
      'CREATE INDEX "idx_gatherings_status_created" ON "gatherings" ("status", "created_at")',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_gatherings_user" ON "gatherings" ("user_id")',
    );
    await queryRunner.query(`CREATE TABLE "gathering_photos" (
      "id" SERIAL PRIMARY KEY,
      "gathering_id" integer NOT NULL REFERENCES "gatherings"("id") ON DELETE CASCADE,
      "kind" varchar(16) NOT NULL,
      "storage_key" varchar(100) NOT NULL UNIQUE,
      "created_at" timestamptz NOT NULL DEFAULT now()
    )`);
    await queryRunner.query(
      'CREATE INDEX "idx_gathering_photos_gathering" ON "gathering_photos" ("gathering_id")',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP TABLE "gathering_photos"');
    await queryRunner.query('DROP TABLE "gatherings"');
  }
}
