import type { MigrationInterface, QueryRunner } from 'typeorm';

export class AddMonobankDonations1796300000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    // Replaces the table of the abandoned Stripe integration, if it was ever created.
    await queryRunner.query('DROP TABLE IF EXISTS gathering_donations');
    await queryRunner.query(`
      CREATE TABLE gathering_donations (
        id serial PRIMARY KEY,
        reference uuid NOT NULL,
        invoice_id varchar(64),
        gathering_id integer NOT NULL REFERENCES gatherings(id) ON DELETE RESTRICT,
        amount integer NOT NULL CHECK (amount > 0),
        ccy smallint NOT NULL DEFAULT 980,
        status varchar(16) NOT NULL DEFAULT 'created'
          CHECK (status IN ('created', 'processing', 'hold', 'success', 'failure', 'reversed', 'expired')),
        failure_reason varchar(255),
        last_modified_date timestamptz,
        created_at timestamptz NOT NULL DEFAULT now(),
        updated_at timestamptz NOT NULL DEFAULT now(),
        CONSTRAINT uq_gathering_donations_reference UNIQUE (reference),
        CONSTRAINT uq_gathering_donations_invoice UNIQUE (invoice_id)
      )
    `);
    await queryRunner.query(
      'CREATE INDEX idx_gathering_donations_gathering ON gathering_donations (gathering_id)',
    );
    await queryRunner.query(
      'ALTER TABLE gatherings ADD COLUMN card_collected integer NOT NULL DEFAULT 0 CONSTRAINT chk_gatherings_card_collected CHECK (card_collected >= 0)',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'ALTER TABLE gatherings DROP COLUMN card_collected',
    );
    await queryRunner.query('DROP TABLE gathering_donations');
  }
}
