import type { DataSource } from 'typeorm';
import { AuthUser } from '../auth/auth-user';
import { Role } from '../users/enums/role.enum';
import {
  ADMIN_CATEGORIES_PAGE_SIZE,
  AdminCategoriesService,
} from './admin-categories.service';
import type { AuditService } from './audit.service';

describe('AdminCategoriesService', () => {
  const admin: AuthUser = {
    id: 1,
    email: 'admin',
    firstName: 'Admin',
    lastName: 'One',
    role: Role.Administrator,
    isConfirmedEmail: true,
    sessionId: 's',
    adminVerified: true,
  };
  const existing = [
    { id: 1, name: 'Food & Water', nameUk: 'Їжа та вода' },
    {
      id: 2,
      name: 'Medicine & Healthcare',
      nameUk: 'Ліки та медична допомога',
    },
  ];
  let manager: Record<string, jest.Mock>;
  let query: jest.Mock;
  let audit: { log: jest.Mock };
  let service: AdminCategoriesService;

  beforeEach(() => {
    manager = {
      query: jest.fn(),
      find: jest.fn().mockResolvedValue(existing),
      findOneBy: jest.fn((_entity: unknown, { id }: { id: number }) =>
        existing.find((category) => category.id === id),
      ),
      create: jest.fn((_entity: unknown, value: object) => value),
      save: jest.fn((value: object) => ({ id: 12, ...value })),
      update: jest.fn(),
    };
    query = jest
      .fn()
      .mockResolvedValueOnce([{ total: '1' }])
      .mockResolvedValueOnce([
        {
          id: 1,
          name: 'Food & Water',
          name_uk: 'Їжа та вода',
          announcements: '3',
          gatherings: '2',
        },
      ]);
    audit = { log: jest.fn() };
    service = new AdminCategoriesService(
      {
        query,
        transaction: (work: (m: unknown) => unknown) => work(manager),
      } as unknown as DataSource,
      audit as unknown as AuditService,
    );
  });

  it('searches both names case-insensitively, escaping wildcards, and pages the result', async () => {
    const result = await service.list({ q: 'їжа_%', page: 2 });
    const [countSql, countParams] = query.mock.calls[0];
    expect(countSql).toContain('"c"."name_uk" COLLATE "und-x-icu" ILIKE $1');
    expect(countSql).toContain('"c"."name" COLLATE "und-x-icu" ILIKE $1');
    expect(countParams).toEqual(['%їжа\\_\\%%']);
    expect(query.mock.calls[1][0]).toContain(
      `LIMIT ${ADMIN_CATEGORIES_PAGE_SIZE} OFFSET ${ADMIN_CATEGORIES_PAGE_SIZE}`,
    );
    expect(result).toEqual({
      items: [
        {
          id: 1,
          name: 'Food & Water',
          nameUk: 'Їжа та вода',
          announcements: 3,
          gatherings: 2,
        },
      ],
      total: 1,
      page: 2,
      pageSize: ADMIN_CATEGORIES_PAGE_SIZE,
    });
  });

  it('creates a category with both names and logs the Ukrainian one', async () => {
    const created = await service.create(admin, {
      name: 'Repairs',
      nameUk: 'Ремонт',
    });
    expect(created).toEqual({ id: 12, name: 'Repairs', nameUk: 'Ремонт' });
    expect(audit.log).toHaveBeenCalledWith(
      manager,
      admin,
      expect.objectContaining({
        action: 'category_create',
        targetLabel: 'Ремонт',
      }),
    );
  });

  it('names every field whose name is taken, regardless of the letter case', async () => {
    await expect(
      service.create(admin, { name: 'FOOD & WATER', nameUk: 'їжа та вода' }),
    ).rejects.toMatchObject({
      response: {
        code: 'CATEGORY_NAME_TAKEN',
        fields: { name: expect.any(Object), nameUk: expect.any(Object) },
      },
    });
    await expect(
      service.create(admin, {
        name: 'Food',
        nameUk: 'ЛІКИ ТА МЕДИЧНА ДОПОМОГА',
      }),
    ).rejects.toMatchObject({
      response: { fields: { nameUk: expect.any(Object) } },
    });
    expect(manager.save).not.toHaveBeenCalled();
  });

  it('lets a category keep its own names when only one of them changes', async () => {
    await service.update(admin, 1, { name: 'Food & Water', nameUk: 'Їжа' });
    expect(manager.update).toHaveBeenCalledWith(expect.anything(), 1, {
      name: 'Food & Water',
      nameUk: 'Їжа',
    });
    expect(audit.log).toHaveBeenCalledWith(
      manager,
      admin,
      expect.objectContaining({
        details: {
          previousName: 'Food & Water',
          previousNameUk: 'Їжа та вода',
        },
      }),
    );
  });
});
