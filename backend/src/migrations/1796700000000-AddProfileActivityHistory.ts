import type { MigrationInterface, QueryRunner } from 'typeorm';

export class AddProfileActivityHistory1796700000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(`
      CREATE TABLE volunteer_response_events (
        id SERIAL PRIMARY KEY,
        announcement_id integer NOT NULL REFERENCES announcements(id) ON DELETE CASCADE,
        volunteer_id integer NOT NULL REFERENCES volunteers(id) ON DELETE CASCADE,
        sent_at timestamptz NOT NULL
      )
    `);
    // Rejected responses can be reused. Only the last send is available on upgrade.
    await queryRunner.query(`
      INSERT INTO volunteer_response_events (announcement_id, volunteer_id, sent_at)
      SELECT announcement_id, volunteer_id, date_created FROM help_responses
      WHERE initiated_by = 'volunteer' AND announcement_id IS NOT NULL
    `);
    await queryRunner.query(
      'CREATE INDEX idx_response_events_request ON volunteer_response_events (announcement_id, sent_at)',
    );
    await queryRunner.query(
      'CREATE INDEX idx_response_events_volunteer ON volunteer_response_events (volunteer_id, sent_at)',
    );

    await queryRunner.query(`
      CREATE TABLE gathering_balance_changes (
        id SERIAL PRIMARY KEY,
        gathering_id integer NOT NULL REFERENCES gatherings(id) ON DELETE CASCADE,
        delta integer NOT NULL,
        changed_at timestamptz NOT NULL DEFAULT now()
      )
    `);
    await queryRunner.query(
      'CREATE INDEX idx_balance_changes_gathering ON gathering_balance_changes (gathering_id, changed_at)',
    );
    await queryRunner.query(
      'ALTER TABLE gathering_donations ADD COLUMN paid_at timestamptz',
    );
    await queryRunner.query(`
      UPDATE gathering_donations SET paid_at = COALESCE(last_modified_date, updated_at, created_at)
      WHERE status = 'success'
    `);
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query(
      'ALTER TABLE gathering_donations DROP COLUMN paid_at',
    );
    await queryRunner.query('DROP TABLE gathering_balance_changes');
    await queryRunner.query('DROP TABLE volunteer_response_events');
  }
}
