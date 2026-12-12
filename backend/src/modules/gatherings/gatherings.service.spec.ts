import { plainToInstance } from 'class-transformer';
import { validate } from 'class-validator';
import { Role } from '../users/enums/role.enum';
import { CreateGatheringRequestDto } from './dto/create-gathering.request.dto';
import { GatheringStatus } from './entities/gathering.entity';
import { GatheringsService, isOpen } from './gatherings.service';

const DAY = 24 * 60 * 60 * 1000;

describe('GatheringsService', () => {
  let service: GatheringsService;
  let entity: any;
  let manager: any;
  let query: any;
  let storage: any;
  let sanitizer: any;
  let categories: any;
  let stopWord: boolean;
  const author: any = { id: 1, role: Role.Volunteer, isConfirmedEmail: true };
  const input = {
    title: 'A generator',
    description: 'A generator for the hospital.',
    whoNeedsHelp: 'The hospital',
    whereSpent: 'The generator',
    categoryId: 2,
    goal: 45000,
    jarUrl: 'https://send.monobank.ua/jar/3wR9tL5bYz',
  };
  beforeEach(() => {
    stopWord = false;
    entity = {
      ...input,
      id: 7,
      userId: 1,
      collected: 0,
      isUrgent: false,
      status: GatheringStatus.Active,
      report: null,
      closedAt: null,
      expiresAt: new Date(Date.now() + 3 * DAY),
      createdAt: new Date('2026-01-01'),
      category: { id: 2, name: 'Medicine' },
      user: { id: 1, firstName: 'Anna', lastName: 'Test', avatarUrl: '/a' },
      photos: [
        { id: 1, kind: 'photo', storageKey: 'p' },
        { id: 2, kind: 'report', storageKey: 'r' },
      ],
    };
    query = { getOne: jest.fn(async () => entity) };
    for (const name of [
      'innerJoin',
      'innerJoinAndSelect',
      'leftJoinAndSelect',
      'orderBy',
      'addOrderBy',
      'where',
      'andWhere',
      'select',
      'offset',
      'limit',
      'take',
    ])
      query[name] = jest.fn(() => query);
    query.getMany = jest.fn(async () => [entity]);
    query.getRawMany = jest.fn(async () => [{ id: 7 }]);
    query.getCount = jest.fn(async () => 1);
    manager = {
      query: jest.fn(),
      insert: jest.fn(),
      count: jest.fn(async () => 0),
      create: jest.fn((_type, value) => value),
      save: jest.fn(async (first, second) => second ?? { ...first, id: 7 }),
      findOne: jest.fn(async () => entity),
      findOneBy: jest.fn(async () => null),
      delete: jest.fn(),
    };
    storage = { put: jest.fn(), delete: jest.fn(async () => undefined) };
    sanitizer = {
      sanitize: jest.fn(async () => ({
        extension: 'jpg',
        data: Buffer.from('x'),
      })),
    };
    categories = { findById: jest.fn(async () => ({ id: 2 })) };
    service = new GatheringsService(
      {
        createQueryBuilder: () => query,
        findOneBy: async () => entity,
      } as never,
      { transaction: async (work: any) => work(manager) } as never,
      categories,
      { containsStopWord: () => stopWord } as never,
      storage,
      sanitizer,
      {
        sign: (key: string) => `/${key}`,
        resolve: (key: string) => key,
      } as never,
      { monobank: { token: '' } } as never,
    );
  });

  it('publishes a gathering', async () => {
    stopWord = true;
    const result = await service.create(author, input);
    expect(manager.save.mock.calls[0][0]).toMatchObject({
      ...input,
      userId: 1,
      isFlaggedForModeration: true,
    });
    expect(result).toMatchObject({
      author: { name: 'Anna T.', rating: null },
      photos: [{ id: 1, url: '/p' }],
      reportPhotos: [{ id: 2, url: '/r' }],
      isOwner: true,
    });
  });

  it('sets the period: 30 days by default or the chosen number of days', async () => {
    const before = Date.now();
    await service.create(author, input);
    await service.create(author, { ...input, durationDays: 5 });
    const [first, second] = manager.save.mock.calls.map(
      (call: any[]) => call[0].expiresAt.getTime() - before,
    );
    expect(Math.round(first / DAY)).toBe(30);
    expect(Math.round(second / DAY)).toBe(5);
  });

  it('extends an active gathering and refuses an ended one', async () => {
    const end = entity.expiresAt.getTime();
    const result = await service.extend(author, 7, 14);
    expect(entity.expiresAt.getTime()).toBe(end + 14 * DAY);
    expect(result.expiresAt).toBe(entity.expiresAt.toISOString());
    await expect(
      service.extend({ ...author, id: 2 }, 7, 1),
    ).rejects.toMatchObject({ code: 'GATHERING_NOT_AUTHOR' });
    entity.expiresAt = new Date(Date.now() - 1000);
    await expect(service.extend(author, 7, 1)).rejects.toMatchObject({
      code: 'GATHERING_ACTION_UNAVAILABLE',
    });
    entity.expiresAt = new Date(Date.now() + DAY);
    entity.status = GatheringStatus.Closed;
    await expect(service.extend(author, 7, 1)).rejects.toMatchObject({
      code: 'GATHERING_ACTION_UNAVAILABLE',
    });
  });

  it('takes support only until the end of the period', () => {
    const now = Date.now();
    const active = {
      status: GatheringStatus.Active,
      expiresAt: new Date(now + 1),
    };
    expect(isOpen(active, now)).toBe(true);
    expect(isOpen({ ...active, expiresAt: new Date(now) }, now)).toBe(false);
    expect(isOpen({ ...active, status: GatheringStatus.Closed }, now)).toBe(
      false,
    );
  });

  it('checks the role, the e-mail, the category and the limit', async () => {
    const create = (extra: object = {}) =>
      service.create({ ...author, ...extra }, input);
    await expect(create({ role: Role.Administrator })).rejects.toMatchObject({
      code: 'GATHERING_ROLE_NOT_ALLOWED',
    });
    await expect(create({ isConfirmedEmail: false })).rejects.toMatchObject({
      code: 'EMAIL_NOT_VERIFIED_PUBLISH',
    });
    categories.findById.mockResolvedValueOnce(null);
    await expect(create()).rejects.toMatchObject({ code: 'VALIDATION_FAILED' });
    manager.count.mockResolvedValueOnce(10);
    await expect(create()).rejects.toMatchObject({
      code: 'GATHERING_LIMIT_REACHED',
    });
  });

  it('lets only the author change an active gathering', async () => {
    await service.update(author, 7, { isUrgent: true, collected: 100 });
    expect(entity).toMatchObject({ isUrgent: true, collected: 100 });
    const stranger = { ...author, id: 2 };
    for (const action of [
      () => service.update(stranger, 7, { collected: 5 }),
      () => service.close(stranger, 7),
      () => service.remove(stranger, 7),
      () => service.saveReport(stranger, 7, 'A report'),
      () =>
        service.addPhoto(stranger, 7, 'photo', { buffer: Buffer.from('x') }),
      () => service.removePhoto(stranger, 7, 1),
    ])
      await expect(action()).rejects.toMatchObject({
        code: 'GATHERING_NOT_AUTHOR',
      });
    expect(storage.put).not.toHaveBeenCalled();
  });

  it('closes once and accepts a report only after that', async () => {
    const unavailable = { code: 'GATHERING_ACTION_UNAVAILABLE' };
    await expect(
      service.saveReport(author, 7, 'Everything was bought'),
    ).rejects.toMatchObject(unavailable);
    await service.close(author, 7);
    expect(entity.status).toBe(GatheringStatus.Closed);
    expect(entity.closedAt).toBeInstanceOf(Date);
    await expect(service.close(author, 7)).rejects.toMatchObject(unavailable);
    await expect(
      service.update(author, 7, { collected: 1 }),
    ).rejects.toMatchObject(unavailable);
    expect(
      (await service.saveReport(author, 7, 'Everything was bought')).report,
    ).toBe('Everything was bought');
  });

  it('hides deleted gatherings and those of blocked users', async () => {
    entity.user.blockedUntil = new Date('2100-01-01');
    await expect(service.getOne(7)).rejects.toMatchObject({
      code: 'GATHERING_UNAVAILABLE',
    });
    expect((await service.getOne(7, author)).isOwner).toBe(true);
    await service.remove(author, 7);
    await expect(service.getOne(7, author)).rejects.toMatchObject({
      code: 'GATHERING_UNAVAILABLE',
    });
  });

  it('limits photos and removes the stored file when saving fails', async () => {
    const file = { buffer: Buffer.from('x') };
    await service.addPhoto(author, 7, 'photo', file);
    expect(storage.put).toHaveBeenCalledTimes(1);
    manager.count.mockResolvedValueOnce(5);
    await expect(
      service.addPhoto(author, 7, 'photo', file),
    ).rejects.toMatchObject({ code: 'PHOTO_LIMIT' });
    expect(storage.delete).toHaveBeenCalledTimes(1);
    await expect(
      service.addPhoto(author, 7, 'report', file),
    ).rejects.toMatchObject({ code: 'GATHERING_ACTION_UNAVAILABLE' });
    await expect(
      service.addPhoto(author, 7, 'photo', undefined),
    ).rejects.toMatchObject({ code: 'PHOTO_INVALID' });
    await expect(service.removePhoto(author, 7, 9)).rejects.toMatchObject({
      code: 'PHOTO_NOT_FOUND',
    });
    manager.findOneBy.mockResolvedValueOnce({
      id: 1,
      kind: 'photo',
      storageKey: 'p',
    });
    await service.removePhoto(author, 7, 1);
    expect(storage.delete).toHaveBeenLastCalledWith('p');
  });

  it('lists gatherings', async () => {
    expect(await service.findAll({ sort: 'urgent' })).toMatchObject({
      items: [{ id: 7, isOwner: false }],
      hasMore: false,
      activeCount: 1,
    });
    expect(query.addOrderBy).toHaveBeenCalledWith('gathering.isUrgent', 'DESC');
    expect(await service.findMine(author)).toHaveLength(1);
  });

  it('accepts only links to monobank jars', async () => {
    const problems = async (jarUrl: string) =>
      (
        await validate(
          plainToInstance(CreateGatheringRequestDto, { ...input, jarUrl }),
        )
      ).length;
    expect(await problems(input.jarUrl)).toBe(0);
    for (const url of [
      'https://send.monobank.ua.evil.test/jar/3wR9tL5bYz',
      'http://send.monobank.ua/jar/3wR9tL5bYz',
      'javascript:alert(1)//https://send.monobank.ua/jar/3wR9tL5bYz',
      `${input.jarUrl}/../..`,
    ])
      expect(await problems(url)).toBe(1);
  });
});
