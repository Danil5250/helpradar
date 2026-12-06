import type { MigrationInterface, QueryRunner } from 'typeorm';

/**
 * Admin panel (SRS 3.2.21 - 3.2.23, 3.2.28): complaints (3.4.12), moderation locks, the immutable
 * audit log, two-factor authentication of administrators and the moderation state of content.
 */
export class AddAdminPanel1796400000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    // SRS 3.4.12 Complaint class
    await queryRunner.query(`
      CREATE TABLE "complaints" (
        "id" serial PRIMARY KEY,
        "reason" varchar(32) NOT NULL
          CHECK ("reason" IN ('Spam', 'Fraud', 'OffensiveContent', 'PersonalDataViolation', 'Other')),
        "comment" varchar(500) NOT NULL DEFAULT '',
        "target_type" varchar(16) NOT NULL
          CHECK ("target_type" IN ('Announcement', 'User', 'Message', 'Gathering', 'Comment')),
        "target_id" integer NOT NULL,
        "status" varchar(16) NOT NULL DEFAULT 'Pending'
          CHECK ("status" IN ('Pending', 'InReview', 'Resolved', 'Rejected')),
        "decision" varchar(500),
        "reporter_id" integer NOT NULL REFERENCES "users"("id") ON DELETE RESTRICT,
        "reviewer_id" integer REFERENCES "users"("id") ON DELETE RESTRICT,
        "created_at" timestamptz NOT NULL DEFAULT now(),
        "resolved_at" timestamptz
      )`);
    // one open complaint per reporter and object
    await queryRunner.query(
      `CREATE UNIQUE INDEX "uq_complaints_open_per_reporter" ON "complaints" ("reporter_id", "target_type", "target_id")
       WHERE "status" IN ('Pending', 'InReview')`,
    );
    await queryRunner.query(
      'CREATE INDEX "idx_complaints_target" ON "complaints" ("target_type", "target_id", "status")',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_complaints_status_created" ON "complaints" ("status", "created_at")',
    );

    // SRS 3.2.21.3 step 2: an opened item is locked for the other administrators
    await queryRunner.query(`
      CREATE TABLE "moderation_locks" (
        "target_type" varchar(16) NOT NULL,
        "target_id" integer NOT NULL,
        "admin_id" integer NOT NULL REFERENCES "users"("id") ON DELETE CASCADE,
        "locked_until" timestamptz NOT NULL,
        PRIMARY KEY ("target_type", "target_id")
      )`);

    // SRS 3.5.4: immutable audit log of administrator actions
    await queryRunner.query(`
      CREATE TABLE "admin_audit_log" (
        "id" bigserial PRIMARY KEY,
        "admin_id" integer NOT NULL REFERENCES "users"("id") ON DELETE RESTRICT,
        "admin_name" varchar(201) NOT NULL,
        "action" varchar(48) NOT NULL,
        "target_type" varchar(16) NOT NULL,
        "target_id" integer,
        "target_label" varchar(255),
        "reason" varchar(500),
        "details" jsonb NOT NULL DEFAULT '{}',
        "created_at" timestamptz NOT NULL DEFAULT now()
      )`);
    await queryRunner.query(
      'CREATE INDEX "idx_admin_audit_created" ON "admin_audit_log" ("created_at" DESC, "id" DESC)',
    );
    await queryRunner.query(
      'CREATE INDEX "idx_admin_audit_target" ON "admin_audit_log" ("target_type", "target_id")',
    );
    await queryRunner.query(`
      CREATE FUNCTION "forbid_admin_audit_change"() RETURNS trigger AS $$
      BEGIN
        RAISE EXCEPTION 'admin_audit_log is append-only';
      END
      $$ LANGUAGE plpgsql`);
    await queryRunner.query(
      `CREATE TRIGGER "trg_admin_audit_no_update" BEFORE UPDATE OR DELETE ON "admin_audit_log"
       FOR EACH ROW EXECUTE FUNCTION "forbid_admin_audit_change"()`,
    );
    await queryRunner.query(
      `CREATE TRIGGER "trg_admin_audit_no_truncate" BEFORE TRUNCATE ON "admin_audit_log"
       FOR EACH STATEMENT EXECUTE FUNCTION "forbid_admin_audit_change"()`,
    );

    // SRS 3.2.21.1: 6-digit second factor (TOTP) of administrators; 5 wrong codes lock it for 15 minutes
    await queryRunner.query(`
      ALTER TABLE "users"
        ADD COLUMN "two_factor_secret" varchar(255),
        ADD COLUMN "two_factor_enabled_at" timestamptz,
        ADD COLUMN "two_factor_last_step" bigint,
        ADD COLUMN "two_factor_failed_count" integer NOT NULL DEFAULT 0,
        ADD COLUMN "two_factor_locked_until" timestamptz,
        ADD COLUMN "deleted_at" timestamptz`);
    await queryRunner.query(
      'ALTER TABLE "user_sessions" ADD COLUMN "admin_verified_at" timestamptz',
    );

    // the reason an administrator gave to the author (hidden content, requested changes)
    await queryRunner.query(
      'ALTER TABLE "announcements" ADD COLUMN "moderation_note" varchar(500)',
    );
    await queryRunner.query(
      'ALTER TABLE "gatherings" ADD COLUMN "moderation_note" varchar(500)',
    );
    // a hidden review stays in the database (complaint history) but is not shown or rated
    await queryRunner.query(
      'ALTER TABLE "comments" ADD COLUMN "hidden_at" timestamptz',
    );
  }

  async down(queryRunner: QueryRunner): Promise<void> {
    await queryRunner.query('ALTER TABLE "comments" DROP COLUMN "hidden_at"');
    await queryRunner.query(
      'ALTER TABLE "gatherings" DROP COLUMN "moderation_note"',
    );
    await queryRunner.query(
      'ALTER TABLE "announcements" DROP COLUMN "moderation_note"',
    );
    await queryRunner.query(
      'ALTER TABLE "user_sessions" DROP COLUMN "admin_verified_at"',
    );
    await queryRunner.query(`
      ALTER TABLE "users"
        DROP COLUMN "deleted_at",
        DROP COLUMN "two_factor_locked_until",
        DROP COLUMN "two_factor_failed_count",
        DROP COLUMN "two_factor_last_step",
        DROP COLUMN "two_factor_enabled_at",
        DROP COLUMN "two_factor_secret"`);
    await queryRunner.query('DROP TABLE "admin_audit_log"');
    await queryRunner.query('DROP FUNCTION "forbid_admin_audit_change"()');
    await queryRunner.query('DROP TABLE "moderation_locks"');
    await queryRunner.query('DROP TABLE "complaints"');
  }
}
