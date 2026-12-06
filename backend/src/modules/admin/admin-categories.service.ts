import { Injectable } from '@nestjs/common';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource, EntityManager } from 'typeorm';
import { AppException } from '../../common/errors';
import type { AuthUser } from '../auth/auth-user';
import { Category } from '../categories/category.entity';
import { AuditService } from './audit.service';

/**
 * SRS 3.2.23 Category management. Changes are available in the forms and filters at once (the
 * categories are read from the database on every request).
 */
@Injectable()
export class AdminCategoriesService {
  constructor(
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly audit: AuditService,
  ) {}

  async list() {
    const rows = await this.dataSource.query<Array<Record<string, any>>>(
      `SELECT "c"."id", "c"."name",
              (SELECT count(*) FROM "announcements" "a" WHERE "a"."category_id" = "c"."id") AS "announcements",
              (SELECT count(*) FROM "gatherings" "g" WHERE "g"."category_id" = "c"."id") AS "gatherings"
       FROM "categories" "c" ORDER BY "c"."id"`,
    );
    return rows.map((row) => ({
      id: row.id as number,
      name: row.name as string,
      announcements: Number(row.announcements),
      gatherings: Number(row.gatherings),
    }));
  }

  async create(admin: AuthUser, name: string) {
    await this.dataSource.transaction(async (manager) => {
      await this.lockNames(manager);
      await this.assertUnique(manager, name);
      const saved = await manager.save(manager.create(Category, { name }));
      await this.audit.log(manager, admin, {
        action: 'category_create',
        targetType: 'Category',
        targetId: saved.id,
        targetLabel: name,
      });
    });
    return this.list();
  }

  async update(admin: AuthUser, id: number, name: string) {
    await this.dataSource.transaction(async (manager) => {
      await this.lockNames(manager);
      const category = await manager.findOneBy(Category, { id });
      if (!category) throw new AppException('CATEGORY_NOT_FOUND');
      if (category.name === name) return;
      await this.assertUnique(manager, name, id);
      await manager.update(Category, id, { name });
      await this.audit.log(manager, admin, {
        action: 'category_update',
        targetType: 'Category',
        targetId: id,
        targetLabel: name,
        details: { previousName: category.name },
      });
    });
    return this.list();
  }

  /** SRS 3.2.23.3: a category used by announcements (or gatherings) cannot be deleted. */
  async remove(admin: AuthUser, id: number) {
    await this.dataSource.transaction(async (manager) => {
      await this.lockNames(manager);
      const category = await manager.findOneBy(Category, { id });
      if (!category) throw new AppException('CATEGORY_NOT_FOUND');
      const [{ used }] = await manager.query<Array<{ used: boolean }>>(
        `SELECT EXISTS (SELECT 1 FROM "announcements" WHERE "category_id" = $1)
             OR EXISTS (SELECT 1 FROM "gatherings" WHERE "category_id" = $1) AS "used"`,
        [id],
      );
      if (used) throw new AppException('CATEGORY_IN_USE');
      await manager.delete(Category, id);
      await this.audit.log(manager, admin, {
        action: 'category_delete',
        targetType: 'Category',
        targetId: id,
        targetLabel: category.name,
      });
    });
    return this.list();
  }

  /**
   * Names are unique regardless of the letter case ("Їжа" and "їжа" are the same category). Compared in
   * JavaScript: the database's own lower() does not fold Cyrillic letters under every locale.
   */
  private async assertUnique(
    manager: EntityManager,
    name: string,
    exceptId?: number,
  ): Promise<void> {
    const key = name.toLocaleLowerCase('uk');
    const taken = (await manager.find(Category)).some(
      (category) =>
        category.id !== exceptId &&
        category.name.toLocaleLowerCase('uk') === key,
    );
    if (taken) throw new AppException('CATEGORY_NAME_TAKEN');
  }

  /** Serialises changes, so two administrators cannot create the same name at once. */
  private async lockNames(manager: EntityManager): Promise<void> {
    await manager.query(`SELECT pg_advisory_xact_lock(hashtext('categories'))`);
  }
}
