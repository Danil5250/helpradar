import type { MigrationInterface, QueryRunner } from 'typeorm';

/** The default categories as this migration found them (SRS Appendix A.2); kept here so it never changes. */
const DEFAULTS: ReadonlyArray<readonly [number, string, string]> = [
  [1, 'Food & Water', 'Їжа та вода'],
  [2, 'Medicine & Healthcare', 'Ліки та медична допомога'],
  [3, 'Transportation & Evacuation', 'Транспорт та евакуація'],
  [4, 'Temporary Shelter & Housing', 'Тимчасове житло та прихисток'],
  [5, 'Clothing & Basic Needs', 'Одяг та речі першої потреби'],
  [6, 'Psychological Support', 'Психологічна підтримка'],
  [7, 'Animal & Pet Care', 'Догляд за тваринами'],
  [8, 'Household & Repair Help', 'Побутова та ремонтна допомога'],
  [9, 'Legal & Bureaucratic Aid', 'Юридична та бюрократична допомога'],
  [10, 'Child Care & Education', 'Догляд за дітьми та освіта'],
  [11, 'Other Mutual Aid', 'Інша взаємодопомога'],
];

/**
 * SRS 3.2.23: a category has a Ukrainian and an English name, both edited by the administrator.
 * Before, only the English name was stored and the clients translated the default categories, which
 * stopped working once a category was renamed. A default category that still has its default English
 * name gets its default Ukrainian one; any other category keeps its current name in both languages.
 */
export class AddCategoryUkrainianName1797000000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'ALTER TABLE "categories" ADD COLUMN "name_uk" varchar(50)',
    );
    for (const [id, name, nameUk] of DEFAULTS) {
      await queryRunner.query(
        'UPDATE "categories" SET "name_uk" = $1 WHERE "id" = $2 AND "name" = $3',
        [nameUk, id, name],
      );
    }
    await queryRunner.query(
      'UPDATE "categories" SET "name_uk" = "name" WHERE "name_uk" IS NULL',
    );
    await queryRunner.query(
      'ALTER TABLE "categories" ALTER COLUMN "name_uk" SET NOT NULL',
    );
    await queryRunner.query(
      'ALTER TABLE "categories" ADD CONSTRAINT "UQ_categories_name_uk" UNIQUE ("name_uk")',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('ALTER TABLE "categories" DROP COLUMN "name_uk"');
  }
}
