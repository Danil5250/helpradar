import type { MigrationInterface, QueryRunner } from 'typeorm';

export class AddGatheringDonations1796200000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(`
      CREATE TABLE gathering_donations (
        session_id varchar PRIMARY KEY,
        gathering_id integer NOT NULL REFERENCES gatherings(id) ON DELETE RESTRICT,
        account_id varchar NOT NULL,
        amount integer NOT NULL CHECK (amount > 0),
        status varchar NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'paid', 'failed')),
        created_at timestamptz NOT NULL DEFAULT now()
      )
    `);
    await queryRunner.query(
      "CREATE INDEX idx_gathering_donations_paid ON gathering_donations (gathering_id) WHERE status = 'paid'",
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('DROP TABLE gathering_donations');
  }
}
