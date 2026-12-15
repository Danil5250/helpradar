import { Injectable } from '@nestjs/common';
import { InjectDataSource } from '@nestjs/typeorm';
import { DataSource, EntityManager } from 'typeorm';
import { AppException } from '../../common/errors';
import type { AuthUser } from '../auth/auth-user';
import { Category } from '../categories/category.entity';
import { AuditService } from './audit.service';

export const ADMIN_CATEGORIES_PAGE_SIZE = 20;

/** Ukrainian and English names of a category. */
export interface CategoryNames {
  name: string;
  nameUk: string;
}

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

  async list(query: { q?: string; page?: number } = {}) {
    const page = query.page ?? 1;
    const params: unknown[] = [];
    let filter = '';
    if (query.q?.trim()) {
      params.push(`%${query.q.trim().replace(/[\\%_]/g, (m) => `\\${m}`)}%`);
      // the ICU collation folds the case of Cyrillic letters too
      filter = `WHERE "c"."name_uk" COLLATE "und-x-icu" ILIKE $1 OR "c"."name" COLLATE "und-x-icu" ILIKE $1`;
    }
    const [{ total }] = await this.dataSource.query<Array<{ total: string }>>(
      `SELECT count(*) AS "total" FROM "categories" "c" ${filter}`,
      params,
    );
    const rows = await this.dataSource.query<Array<Record<string, any>>>(
      `SELECT "c"."id", "c"."name", "c"."name_uk",
              (SELECT count(*) FROM "announcements" "a" WHERE "a"."category_id" = "c"."id") AS "announcements",
              (SELECT count(*) FROM "gatherings" "g" WHERE "g"."category_id" = "c"."id") AS "gatherings"
       FROM "categories" "c" ${filter}
       ORDER BY "c"."id"
       LIMIT ${ADMIN_CATEGORIES_PAGE_SIZE} OFFSET ${(page - 1) * ADMIN_CATEGORIES_PAGE_SIZE}`,
      params,
    );
    return {
      items: rows.map((row) => ({
        id: row.id as number,
        name: row.name as string,
        nameUk: row.name_uk as string,
        announcements: Number(row.announcements),
        gatherings: Number(row.gatherings),
      })),
      total: Number(total),
      page,
      pageSize: ADMIN_CATEGORIES_PAGE_SIZE,
    };
  }

  async create(admin: AuthUser, names: CategoryNames) {
    return this.dataSource.transaction(async (manager) => {
      await this.lockNames(manager);
      await this.assertUnique(manager, names);
      const saved = await manager.save(manager.create(Category, names));
      await this.audit.log(manager, admin, {
        action: 'category_create',
        targetType: 'Category',
        targetId: saved.id,
        targetLabel: names.nameUk,
      });
      return { id: saved.id, name: saved.name, nameUk: saved.nameUk };
    });
  }

  async update(admin: AuthUser, id: number, names: CategoryNames) {
    return this.dataSource.transaction(async (manager) => {
      await this.lockNames(manager);
      const category = await manager.findOneBy(Category, { id });
      if (!category) throw new AppException('CATEGORY_NOT_FOUND');
      if (category.name === names.name && category.nameUk === names.nameUk)
        return { id, name: names.name, nameUk: names.nameUk };
      await this.assertUnique(manager, names, id);
      await manager.update(Category, id, names);
      await this.audit.log(manager, admin, {
        action: 'category_update',
        targetType: 'Category',
        targetId: id,
        targetLabel: names.nameUk,
        details: {
          previousName: category.name,
          previousNameUk: category.nameUk,
        },
      });
      return { id, name: names.name, nameUk: names.nameUk };
    });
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
        targetLabel: category.nameUk,
      });
    });
    return { id };
  }

  /**
   * Each name is unique among the names in its language, regardless of the letter case ("Їжа" and
   * "їжа" are the same category). Compared in JavaScript: the database's own lower() does not fold
   * Cyrillic letters under every locale. The error names the field that is taken.
   */
  private async assertUnique(
    manager: EntityManager,
    names: CategoryNames,
    exceptId?: number,
  ): Promise<void> {
    const key = (value: string) => value.toLocaleLowerCase('uk');
    const others = (await manager.find(Category)).filter(
      (category) => category.id !== exceptId,
    );
    const taken = (field: keyof CategoryNames) =>
      others.some((category) => key(category[field]) === key(names[field]));
    const fields = (['nameUk', 'name'] as const).filter(taken);
    if (fields.length)
      throw new AppException('CATEGORY_NAME_TAKEN', {
        fields: Object.fromEntries(
          fields.map((field) => [
            field,
            {
              code: 'CATEGORY_NAME_TAKEN',
              message: 'A category with this name already exists.',
            },
          ]),
        ),
      });
  }

  /** Serialises changes, so two administrators cannot create the same name at once. */
  private async lockNames(manager: EntityManager): Promise<void> {
    await manager.query(`SELECT pg_advisory_xact_lock(hashtext('categories'))`);
  }
}
