import type { MigrationInterface, QueryRunner } from 'typeorm';
import { randomShift } from '../common/utils/geo';
import {
  APPROX_MAX_METERS,
  APPROX_MIN_METERS,
} from '../modules/announcement/announcement.constants';

/** Existing announcements need the same privacy radius as newly published ones. */
export class WidenPublicAnnouncementLocations1796800000000 implements MigrationInterface {
  async up(queryRunner: QueryRunner): Promise<void> {
    const rows = (await queryRunner.query(
      'SELECT "id", "latitude", "longitude" FROM "announcements"',
    )) as { id: number; latitude: string; longitude: string }[];
    for (const row of rows) {
      const point = randomShift(
        { latitude: Number(row.latitude), longitude: Number(row.longitude) },
        APPROX_MIN_METERS,
        APPROX_MAX_METERS,
      );
      await queryRunner.query(
        'UPDATE "announcements" SET "approx_latitude" = $1, "approx_longitude" = $2 WHERE "id" = $3',
        [point.latitude, point.longitude, row.id],
      );
    }
  }

  async down(): Promise<void> {
    // The previous random public points cannot be reconstructed.
  }
}
