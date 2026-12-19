import { MigrationInterface, QueryRunner } from 'typeorm';

export class AddPhonePrivacyAndDefaultRadius1797300000000 implements MigrationInterface {
  name = 'AddPhonePrivacyAndDefaultRadius1797300000000';

  public async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(`
      ALTER TABLE "users"
        ADD COLUMN IF NOT EXISTS "show_phone_to_confirmed_partner" boolean NOT NULL DEFAULT false,
        ADD COLUMN IF NOT EXISTS "default_search_radius_km" smallint NOT NULL DEFAULT 10
    `);
    await queryRunner.query(`
      ALTER TABLE "users" DROP CONSTRAINT IF EXISTS "CHK_users_default_search_radius_km"
    `);
    await queryRunner.query(`
      ALTER TABLE "users"
        ADD CONSTRAINT "CHK_users_default_search_radius_km"
        CHECK ("default_search_radius_km" IN (1, 5, 10, 25, 50))
    `);
  }

  public async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(`
      ALTER TABLE "users" DROP CONSTRAINT IF EXISTS "CHK_users_default_search_radius_km"
    `);
    await queryRunner.query(`
      ALTER TABLE "users"
        DROP COLUMN IF EXISTS "default_search_radius_km",
        DROP COLUMN IF EXISTS "show_phone_to_confirmed_partner"
    `);
  }
}
