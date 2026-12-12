import {
  AnnouncementSort,
  AnnouncementTypeFilter,
} from './dto/list-announcements.request.dto';
import { AnnouncementService } from './announcement.service';
import { AnnouncementStatus } from './enums/announcement-status.enum';
import { AnnouncementType } from './enums/announcement-type.enum';
import { Role } from '../users/enums/role.enum';
import { loadAppConfig } from '../../config/app.config';
import { distanceMeters } from '../../common/utils/geo';

describe('AnnouncementService', () => {
  let service: AnnouncementService;
  let repo: any;
  let photos: any;
  let query: any;
  let manager: any;
  let dataSource: any;
  let ongoingHelpQuery: any;
  let lockedAnnouncements: any;
  let categories: any;
  let geocoding: any;
  let moderation: any;
  let storage: any;
  let sanitizer: any;
  const actor: any = { id: 1, role: Role.PersonInNeed, isConfirmedEmail: true };
  const input = {
    title: 'Please help',
    description: 'Help is needed here.',
    categoryId: 1,
    latitude: 50.45,
    longitude: 30.52,
  };
  const entity = (overrides: object = {}): any => ({
    id: 7,
    userId: 1,
    title: input.title,
    description: input.description,
    type: AnnouncementType.HelpRequest,
    status: AnnouncementStatus.Active,
    latitude: 50.45,
    longitude: 30.52,
    approxLatitude: 50.451,
    approxLongitude: 30.521,
    currentLocation: 'Private address',
    expiresAt: new Date('2100-01-01'),
    datePosted: new Date('2026-01-01'),
    createdAt: new Date('2026-01-01'),
    closedAt: null,
    category: { id: 1, name: 'Food' },
    user: { id: 1, firstName: 'Anna', lastName: 'Test', avatarUrl: '/avatar' },
    photos: [],
    viewsCount: 0,
    responsesCount: 0,
    isUrgent: false,
    ...overrides,
  });
  beforeEach(() => {
    query = {
      update: jest.fn().mockReturnThis(),
      set: jest.fn().mockReturnThis(),
      where: jest.fn().mockReturnThis(),
      execute: jest.fn().mockResolvedValue({ affected: 1 }),
    };
    repo = {
      count: jest.fn().mockResolvedValue(0),
      findOne: jest.fn().mockResolvedValue(entity()),
      findOneBy: jest.fn().mockResolvedValue(entity()),
      increment: jest.fn(),
      update: jest.fn(),
      createQueryBuilder: jest.fn(() => query),
    };
    photos = {
      findOneBy: jest.fn().mockResolvedValue(null),
      delete: jest.fn(),
    };
    lockedAnnouncements = {
      findOne: jest.fn().mockResolvedValue(entity()),
      update: jest.fn(),
    };
    ongoingHelpQuery = {
      where: jest.fn().mockReturnThis(),
      select: jest.fn().mockReturnThis(),
      andWhere: jest.fn().mockReturnThis(),
      getQuery: jest.fn().mockReturnValue('SELECT 1 FROM help_responses'),
      getParameters: jest.fn().mockReturnValue({}),
      getExists: jest.fn().mockResolvedValue(false),
    };
    manager = {
      query: jest.fn(),
      count: jest.fn().mockResolvedValue(0),
      create: jest.fn((_type, value) => value),
      save: jest.fn(async (value) => ({ id: 7, ...value })),
      getRepository: jest.fn(() => lockedAnnouncements),
      createQueryBuilder: jest.fn(() => ongoingHelpQuery),
    };
    categories = {
      findById: jest.fn().mockResolvedValue({ id: 1, name: 'Food' }),
    };
    geocoding = {
      geocodeAddress: jest
        .fn()
        .mockResolvedValue({ latitude: 50.45, longitude: 30.52 }),
    };
    moderation = { containsStopWord: jest.fn().mockReturnValue(false) };
    storage = {
      put: jest.fn().mockResolvedValue(undefined),
      delete: jest.fn().mockResolvedValue(undefined),
    };
    sanitizer = {
      sanitize: jest.fn().mockResolvedValue({
        data: Buffer.from('image'),
        extension: 'png',
        contentType: 'image/png',
      }),
    };
    dataSource = {
      manager,
      query: jest.fn().mockResolvedValue([{ enabled: true }]),
      transaction: async (work: (manager: any) => Promise<any>) =>
        work(manager),
    };
    service = new AnnouncementService(
      repo,
      photos,
      dataSource,
      categories,
      geocoding,
      moderation,
      {
        resolve: (key: string) => key,
        sign: (key: string) => `/signed/${key}`,
      } as never,
      storage,
      sanitizer,
      {} as never,
      { canReview: jest.fn().mockResolvedValue(false) } as never,
      loadAppConfig({}),
    );
  });
  it('publishes with a protected public position and flags moderated text', async () => {
    moderation.containsStopWord.mockReturnValue(true);
    const result = await service.create(actor, input);
    expect(result.id).toBe(7);
    const saved = manager.save.mock.calls[0][0];
    expect(saved).toMatchObject({
      type: AnnouncementType.HelpRequest,
      userId: 1,
      status: AnnouncementStatus.Active,
      isFlaggedForModeration: true,
      latitude: 50.45,
      longitude: 30.52,
    });
    const shift = distanceMeters(input, {
      latitude: saved.approxLatitude,
      longitude: saved.approxLongitude,
    });
    expect(shift).toBeGreaterThan(499.8);
    expect(shift).toBeLessThan(700.2);
    expect(manager.query).toHaveBeenCalledWith(
      'SELECT pg_advisory_xact_lock($1)',
      [1],
    );
  });
  it('geocodes an address when coordinates are absent', async () => {
    await service.create(
      { ...actor, role: Role.Volunteer },
      {
        title: input.title,
        description: input.description,
        categoryId: 1,
        address: ' Kyiv ',
      },
    );
    expect(geocoding.geocodeAddress).toHaveBeenCalledWith('Kyiv');
    expect(manager.save).toHaveBeenCalledWith(
      expect.objectContaining({
        type: AnnouncementType.HelpOffer,
        currentLocation: 'Kyiv',
      }),
    );
  });
  it('rejects unauthorized roles, unverified users and publication limits', async () => {
    await expect(
      service.create({ ...actor, role: Role.Administrator }, input),
    ).rejects.toMatchObject({ code: 'ROLE_NOT_ALLOWED' });
    await expect(
      service.create({ ...actor, isConfirmedEmail: false }, input),
    ).rejects.toMatchObject({ code: 'EMAIL_NOT_VERIFIED_PUBLISH' });
    repo.count.mockResolvedValue(10);
    await expect(service.create(actor, input)).rejects.toMatchObject({
      code: 'ACTIVE_LIMIT_REACHED',
    });
    expect(manager.save).not.toHaveBeenCalled();
  });
  it('rechecks publication limits while holding the transaction lock', async () => {
    manager.count.mockResolvedValue(10);
    await expect(service.create(actor, input)).rejects.toMatchObject({
      code: 'ACTIVE_LIMIT_REACHED',
    });
    expect(manager.save).not.toHaveBeenCalled();
  });
  it('rejects invalid categories, offer urgency and incomplete locations', async () => {
    categories.findById.mockResolvedValueOnce(null);
    await expect(service.create(actor, input)).rejects.toMatchObject({
      code: 'VALIDATION_FAILED',
    });
    await expect(
      service.create(
        { ...actor, role: Role.Volunteer },
        { ...input, isUrgent: true },
      ),
    ).rejects.toMatchObject({ code: 'VALIDATION_FAILED' });
    await expect(
      service.create(actor, { ...input, longitude: undefined }),
    ).rejects.toMatchObject({ code: 'VALIDATION_FAILED' });
    await expect(
      service.create(actor, {
        ...input,
        longitude: undefined,
        latitude: undefined,
      }),
    ).rejects.toMatchObject({ code: 'VALIDATION_FAILED' });
    geocoding.geocodeAddress.mockResolvedValue(null);
    await expect(
      service.create(actor, {
        ...input,
        longitude: undefined,
        latitude: undefined,
        address: 'unknown',
      }),
    ).rejects.toMatchObject({ code: 'ADDRESS_NOT_FOUND' });
  });
  it('exposes exact coordinates only to the author and counts only outside views', async () => {
    const own = await service.getDetails(7, actor);
    expect(own.exactLocation).toEqual({
      latitude: 50.45,
      longitude: 30.52,
      address: 'Private address',
    });
    expect(own.allowedActions).toEqual(['edit', 'close', 'delete', 'extend']);
    expect(repo.increment).not.toHaveBeenCalled();
    const publicView = await service.getDetails(7);
    expect(publicView.exactLocation).toBeNull();
    expect(publicView.allowedActions).toEqual([]);
    expect(publicView.author.name).toBe('Anna T.');
    expect(repo.increment).toHaveBeenCalledWith({ id: 7 }, 'viewsCount', 1);
  });
  it('opens the exact place and the route to the confirmed volunteer while help is in progress', async () => {
    const confirmed = {
      volunteerWhoCompleteId: 3,
      volunteerWhoComplete: { id: 3, userId: 2 },
    };
    const volunteer: any = { id: 2, role: Role.Volunteer };
    const view = async (status: AnnouncementStatus, viewer?: any) => {
      repo.findOne.mockResolvedValueOnce(entity({ ...confirmed, status }));
      const details = await service.getDetails(7, viewer);
      return [details.exactLocation !== null, details.canBuildRoute];
    };
    const { InProgress, Completed } = AnnouncementStatus;
    expect(await view(InProgress, volunteer)).toEqual([true, true]);
    expect(await view(InProgress, { id: 5 })).toEqual([false, true]);
    expect(await view(InProgress)).toEqual([false, true]);
    expect(await view(InProgress, actor)).toEqual([true, true]);
    expect(await view(Completed, volunteer)).toEqual([false, false]);
  });
  it('opens an accepted volunteer offer to its recipient while keeping it private from others', async () => {
    const offer = entity({
      type: AnnouncementType.HelpOffer,
      status: AnnouncementStatus.Active,
    });
    repo.findOne.mockResolvedValue(offer);
    const recipient = { id: 4, role: Role.PersonInNeed } as any;
    ongoingHelpQuery.getExists.mockResolvedValueOnce(true);
    expect(
      (await service.getDetails(7, recipient)).exactLocation,
    ).toMatchObject({ latitude: 50.45, longitude: 30.52 });
    expect(ongoingHelpQuery.andWhere).toHaveBeenCalledWith(
      'response.requesterId = :requesterId',
      { requesterId: 4 },
    );
    expect(
      (await service.getDetails(7, { id: 5 } as any)).exactLocation,
    ).toBeNull();
    repo.findOne.mockResolvedValue(
      entity({
        type: AnnouncementType.HelpOffer,
        status: AnnouncementStatus.Closed,
      }),
    );
    ongoingHelpQuery.getExists.mockResolvedValueOnce(true);
    const ongoing = await service.getDetails(7, recipient);
    expect(ongoing.exactLocation).not.toBeNull();
    expect(ongoing.canBuildRoute).toBe(true);
  });
  it('hides deleted and moderated announcements from other users', async () => {
    repo.findOne
      .mockResolvedValueOnce(null)
      .mockResolvedValueOnce(entity({ status: AnnouncementStatus.Deleted }))
      .mockResolvedValueOnce(entity({ status: AnnouncementStatus.Hidden }));
    for (let i = 0; i < 3; i++)
      await expect(service.getDetails(7)).rejects.toMatchObject({
        code: 'ANNOUNCEMENT_UNAVAILABLE',
      });
    repo.findOne.mockResolvedValue(
      entity({ status: AnnouncementStatus.Hidden }),
    );
    expect((await service.getDetails(7, actor)).status).toBe(
      AnnouncementStatus.Hidden,
    );
  });
  it('keeps the public location stable when the exact location has barely moved', async () => {
    await service.update(actor, 7, {
      latitude: 50.45,
      longitude: 30.52,
      title: 'Changed title',
      description: 'Updated description',
      categoryId: 1,
      isUrgent: true,
      expiryDays: 7,
    });
    expect(query.set).toHaveBeenCalledWith(
      expect.objectContaining({
        title: 'Changed title',
        isUrgent: true,
        latitude: 50.45,
        longitude: 30.52,
      }),
    );
    expect(query.set.mock.calls[0][0]).not.toHaveProperty('approxLatitude');
    await service.update(actor, 7, { latitude: 51, longitude: 31 });
    expect(query.set.mock.calls[1][0]).toHaveProperty('approxLatitude');
  });
  it('rejects another author and edits of in-progress or closed announcements', async () => {
    await expect(
      service.update({ ...actor, id: 2 }, 7, {}),
    ).rejects.toMatchObject({ code: 'NOT_AUTHOR' });
    repo.findOneBy
      .mockResolvedValueOnce(entity({ status: AnnouncementStatus.InProgress }))
      .mockResolvedValueOnce(entity({ status: AnnouncementStatus.Closed }));
    await expect(service.update(actor, 7, {})).rejects.toMatchObject({
      code: 'EDIT_IN_PROGRESS',
    });
    await expect(service.update(actor, 7, {})).rejects.toMatchObject({
      code: 'NOT_EDITABLE',
    });
  });
  it('closes expired announcements when reading their details', async () => {
    const expiresAt = new Date('2000-01-01');
    repo.findOne.mockResolvedValue(entity({ expiresAt }));
    expect((await service.getDetails(7, actor)).status).toBe(
      AnnouncementStatus.Closed,
    );
    expect(repo.update).toHaveBeenCalledWith(
      { id: 7, status: AnnouncementStatus.Active },
      { status: AnnouncementStatus.Closed, closedAt: expiresAt },
    );
  });
  it('rejects missing photos and cleans storage when the photo limit is reached', async () => {
    await expect(service.addPhoto(actor, 7, undefined)).rejects.toMatchObject({
      code: 'PHOTO_INVALID',
    });
    manager.count.mockResolvedValue(5);
    await expect(
      service.addPhoto(actor, 7, { buffer: Buffer.from('upload'), size: 6 }),
    ).rejects.toMatchObject({ code: 'PHOTO_LIMIT' });
    expect(storage.delete).toHaveBeenCalledWith(storage.put.mock.calls[0][0]);
    await expect(service.removePhoto(actor, 7, 999)).rejects.toMatchObject({
      code: 'PHOTO_NOT_FOUND',
    });
  });
  it('stores a sanitized photo and removes its row and file on deletion', async () => {
    const photo = await service.addPhoto(actor, 7, {
      buffer: Buffer.from('upload'),
      size: 6,
    });
    const key = storage.put.mock.calls[0][0];
    expect(photo).toEqual({ id: 7, url: `/signed/${key}` });
    photos.findOneBy.mockResolvedValue({ id: 7, storageKey: key });
    await service.removePhoto(actor, 7, 7);
    expect(photos.delete).toHaveBeenCalledWith({ id: 7 });
    expect(storage.delete).toHaveBeenCalledWith(key);
  });
  it('applies guarded closing, extension and soft deletion', async () => {
    await service.close(actor, 7);
    expect(query.set).toHaveBeenCalledWith({
      status: AnnouncementStatus.Resolved,
      closedAt: expect.any(Date),
    });
    await service.extend(actor, 7, 3);
    expect(query.set).toHaveBeenCalledWith({
      expiresAt: new Date(new Date('2100-01-01').getTime() + 3 * 86400000),
      expiryReminderSentAt: null,
    });
    await service.remove(actor, 7);
    expect(lockedAnnouncements.update).toHaveBeenCalledWith(7, {
      status: AnnouncementStatus.Deleted,
    });
    query.execute.mockResolvedValue({ affected: 0 });
    await expect(service.close(actor, 7)).rejects.toMatchObject({
      code: 'CLOSE_NOT_ALLOWED',
    });
  });
  describe('discovery and lifecycle', () => {
    let mail: any;
    beforeEach(() => {
      jest.useFakeTimers().setSystemTime(new Date('2026-11-09T12:00:00Z'));
      for (const method of [
        'innerJoinAndSelect',
        'leftJoinAndSelect',
        'andWhere',
        'orderBy',
        'addOrderBy',
        'offset',
        'limit',
        'addSelect',
        'setParameters',
      ])
        query[method] = jest.fn().mockReturnThis();
      query.clone = jest.fn(() => ({
        getCount: jest.fn().mockResolvedValue(501),
      }));
      query.getRawAndEntities = jest
        .fn()
        .mockResolvedValue({ entities: [], raw: [] });
      query.getMany = jest.fn().mockResolvedValue([]);
      photos.createQueryBuilder = jest.fn(() => query);
      manager.update = jest.fn().mockResolvedValue({ affected: 1 });
      mail = {
        enqueue: jest.fn().mockResolvedValue({ id: 'outbox' }),
        deliver: jest.fn().mockResolvedValue(true),
      };
      // Replace only the external mail adapter, retaining the real service logic.
      Object.assign(service, { mail });
    });
    afterEach(() => jest.useRealTimers());
    it('returns an empty first page without fetching photos', async () => {
      expect(await service.findAll({})).toEqual({
        items: [],
        page: 1,
        total: 501,
        pageSize: 20,
        hasMore: false,
      });
      expect(photos.createQueryBuilder).not.toHaveBeenCalled();
      expect(query.andWhere).toHaveBeenCalledWith('a.expiresAt > now()');
      expect(query.orderBy).toHaveBeenCalledWith('a.datePosted', 'DESC');
    });
    it('paginates, maps distances and thumbnails, and protects exact locations', async () => {
      const rows = Array.from({ length: 21 }, (_, i) =>
        entity({ id: i + 1, description: 'x'.repeat(170) }),
      );
      query.getRawAndEntities.mockResolvedValue({
        entities: rows,
        raw: [
          { a_id: 1, distance_km: '1.26' },
          { a_id: 2, distance_km: null },
        ],
      });
      query.getMany.mockResolvedValue([
        { announcementId: 1, storageKey: 'first' },
        { announcementId: 1, storageKey: 'second' },
      ]);
      const result = await service.findAll(
        {
          page: 2,
          sort: AnnouncementSort.Nearest,
          lat: 0,
          lng: 0,
          radius: 5,
          type: AnnouncementTypeFilter.HelpOffer,
        },
        actor,
      );
      expect(result).toMatchObject({ page: 2, hasMore: true });
      expect(result.items).toHaveLength(20);
      expect(result.items[0]).toMatchObject({
        distanceKm: 1.3,
        thumbnailUrl: '/signed/first',
        excerpt: 'x'.repeat(157) + '...',
      });
      expect(result.items[1]).toMatchObject({
        distanceKm: null,
        thumbnailUrl: null,
      });
      expect(result.items[0]).not.toHaveProperty('latitude');
      expect(result.items[0]).not.toHaveProperty('exactLocation');
      expect(query.offset).toHaveBeenCalledWith(20);
      expect(query.limit).toHaveBeenCalledWith(21);
      expect(query.andWhere).toHaveBeenCalledWith('a.userId != :viewerId', {
        viewerId: 1,
      });
      expect(query.andWhere).toHaveBeenCalledWith('a.type = :type', {
        type: AnnouncementType.HelpOffer,
      });
      expect(query.orderBy).toHaveBeenCalledWith('distance_km', 'ASC');
      expect(query.setParameters).toHaveBeenCalledWith({ lat: 0, lng: 0 });
      expect(query.andWhere).toHaveBeenCalledWith(
        expect.stringContaining('ST_DWithin'),
        { radius: 5 },
      );
      expect(query.addSelect).toHaveBeenCalledWith(
        expect.stringContaining('"a"."approx_longitude"'),
        'distance_km',
      );
    });
    it('keeps radius search working without PostGIS', async () => {
      dataSource.query.mockResolvedValue([{ enabled: false }]);
      await service.findAll({ lat: 50, lng: 30, radius: 5 });
      expect(query.addSelect).toHaveBeenCalledWith(
        expect.stringContaining('ASIN'),
        'distance_km',
      );
      expect(query.andWhere).toHaveBeenCalledWith(
        expect.stringContaining('<= :radius'),
        { radius: 5 },
      );
    });
    it.each([AnnouncementSort.Urgent, AnnouncementSort.Nearest])(
      'handles %s without a location',
      async (sort) => {
        query.getRawAndEntities.mockResolvedValue({
          entities: [entity()],
          raw: [],
        });
        const result = await service.findAll({ sort });
        expect(result.items[0]).toMatchObject({
          excerpt: input.description,
          distanceKm: null,
        });
        expect(query.orderBy).toHaveBeenCalledWith(
          sort === AnnouncementSort.Urgent ? 'a.isUrgent' : 'a.datePosted',
          'DESC',
        );
        expect(query.addSelect).not.toHaveBeenCalled();
      },
    );
    it('paginates map markers without exposing exact coordinates', async () => {
      query.getRawAndEntities.mockResolvedValue({
        entities: [entity()],
        raw: [{ a_id: 7, distance_km: '2.56' }],
      });
      expect(
        await service.findForMap({ lat: 50, lng: 30, radius: 10 }),
      ).toMatchObject({
        total: 501,
        radiusKm: 10,
        page: 1,
        hasMore: true,
        items: [
          {
            id: 7,
            distanceKm: 2.6,
            approxLocation: { latitude: 50.451, longitude: 30.521 },
            description: input.description,
          },
        ],
      });
      expect(
        (await service.findForMap({ lat: 50, lng: 30, radius: 10 })).items[0],
      ).not.toHaveProperty('location');
      expect(query.limit).toHaveBeenCalledWith(500);
      expect(query.setParameters).toHaveBeenCalledWith({
        lat: 50,
        lng: 30,
        radius: 10,
      });
      expect(query.andWhere).toHaveBeenCalledWith(
        expect.stringContaining('ST_DWithin'),
      );
      expect(query.addSelect).toHaveBeenCalledWith(
        expect.stringContaining('"a"."approx_longitude"'),
        'distance_km',
      );
      await service.findForMap({ lat: 50, lng: 30, radius: 10, page: 2 });
      expect(query.offset).toHaveBeenLastCalledWith(500);
    });
    it('selects the viewport instead of the initial radius and includes owned requests', async () => {
      const bounds = { north: 51, south: 49, east: 31, west: 29 };
      await service.findForMap(
        { lat: 50, lng: 30, radius: 1, ...bounds },
        actor,
      );
      expect(query.andWhere).toHaveBeenCalledWith(
        'a.approxLatitude BETWEEN :south AND :north',
        { north: 51, south: 49 },
      );
      expect(query.andWhere).toHaveBeenCalledWith(
        'a.approxLongitude BETWEEN :west AND :east',
        { west: 29, east: 31 },
      );
      expect(query.andWhere).not.toHaveBeenCalledWith(
        expect.stringContaining('ST_DWithin'),
      );
      expect(query.andWhere).not.toHaveBeenCalledWith(
        'a.userId != :viewerId',
        expect.anything(),
      );
      expect(query.where).toHaveBeenCalledWith('a.status = :status', {
        status: AnnouncementStatus.Active,
      });
    });
    it('supports visible areas that cross the date line', async () => {
      await service.findForMap({
        lat: 0,
        lng: 180,
        radius: 50,
        north: 1,
        south: -1,
        west: 179,
        east: -179,
      });
      expect(query.andWhere).toHaveBeenCalledWith(
        '(a.approxLongitude >= :west OR a.approxLongitude <= :east)',
        { west: 179, east: -179 },
      );
    });
    it.each([{ north: 51 }, { north: 49, south: 51, east: 31, west: 29 }])(
      'rejects incomplete or inverted viewport bounds (%j)',
      async (bounds) => {
        await expect(
          service.findForMap({ lat: 50, lng: 30, radius: 10, ...bounds }),
        ).rejects.toMatchObject({ code: 'VALIDATION_FAILED' });
      },
    );
    it('keeps resolved requests removable and republishable', async () => {
      const resolved = entity({
        status: AnnouncementStatus.Resolved,
        closedAt: new Date('2026-11-01'),
      });
      lockedAnnouncements.findOne.mockResolvedValue(resolved);
      repo.findOneBy.mockResolvedValue(resolved);
      await service.remove(actor, 7);
      expect(lockedAnnouncements.update).toHaveBeenCalledWith(7, {
        status: AnnouncementStatus.Deleted,
      });
      await service.republish(actor, 7);
      expect(manager.update).toHaveBeenCalledWith(
        expect.anything(),
        { id: 7, status: AnnouncementStatus.Resolved },
        expect.objectContaining({ status: AnnouncementStatus.Active }),
      );
    });
    it('lists owned entries and closes expired items before calculating actions', async () => {
      query.getMany
        .mockResolvedValueOnce([entity({ expiresAt: new Date('2026-11-08') })])
        .mockResolvedValueOnce([]);
      const rows = await service.findMine(actor);
      expect(rows[0]).toMatchObject({
        status: AnnouncementStatus.Closed,
        allowedActions: ['republish', 'delete'],
        viewsCount: 0,
        responsesCount: 0,
      });
      expect(repo.update).toHaveBeenCalledWith(
        { id: 7, status: AnnouncementStatus.Active },
        expect.objectContaining({ status: AnnouncementStatus.Closed }),
      );
      expect(query.where).toHaveBeenCalledWith('a.userId = :userId', {
        userId: 1,
      });
      expect(query.andWhere).toHaveBeenCalledWith('a.status != :deleted', {
        deleted: AnnouncementStatus.Deleted,
      });
    });
    it('republishes a closed entry under the publication lock', async () => {
      repo.findOneBy.mockResolvedValue(
        entity({
          status: AnnouncementStatus.Closed,
          closedAt: new Date('2026-11-01'),
        }),
      );
      await service.republish(actor, 7, 3);
      expect(manager.query).toHaveBeenCalledWith(
        'SELECT pg_advisory_xact_lock($1)',
        [1],
      );
      expect(manager.update).toHaveBeenCalledWith(
        expect.any(Function),
        { id: 7, status: AnnouncementStatus.Closed },
        {
          status: AnnouncementStatus.Active,
          datePosted: new Date(),
          expiresAt: new Date(Date.now() + 3 * 86400000),
          closedAt: null,
          expiryReminderSentAt: null,
        },
      );
    });
    it('rejects invalid republishing states and failed conditional updates', async () => {
      await expect(service.republish(actor, 7)).rejects.toMatchObject({
        code: 'REPUBLISH_NOT_ALLOWED',
      });
      repo.findOneBy.mockResolvedValue(
        entity({
          status: AnnouncementStatus.Closed,
          closedAt: new Date('2026-01-01'),
        }),
      );
      await expect(service.republish(actor, 7)).rejects.toMatchObject({
        code: 'REPUBLISH_EXPIRED',
      });
      repo.findOneBy.mockResolvedValue(
        entity({
          status: AnnouncementStatus.Closed,
          closedAt: new Date('2026-11-01'),
        }),
      );
      manager.count.mockResolvedValueOnce(10);
      await expect(service.republish(actor, 7)).rejects.toMatchObject({
        code: 'ACTIVE_LIMIT_REACHED',
      });
      manager.update.mockResolvedValue({ affected: 0 });
      await expect(service.republish(actor, 7)).rejects.toMatchObject({
        code: 'REPUBLISH_NOT_ALLOWED',
      });
    });
    it('closes expired entries and deletes only stale closed entries', async () => {
      expect(await service.closeExpired()).toBe(1);
      expect(query.where).toHaveBeenCalledWith(
        expect.stringContaining('"expires_at" <= now()'),
        { status: AnnouncementStatus.Active },
      );
      expect(query.set.mock.calls.at(-1)[0].closedAt()).toBe('"expires_at"');
      query.execute.mockResolvedValue({});
      expect(await service.deleteStaleClosed()).toBe(0);
      expect(query.where).toHaveBeenCalledWith(
        expect.stringContaining('"closed_at" < :limit'),
        {
          statuses: [AnnouncementStatus.Closed, AnnouncementStatus.Resolved],
          limit: new Date(Date.now() - 30 * 86400000),
        },
      );
    });
    it('claims reminders before enqueueing and skips claims won by another worker', async () => {
      query.getMany.mockResolvedValue([
        entity({ user: { firstName: 'Anna', email: 'a@example.test' } }),
        entity({ id: 8 }),
      ]);
      manager.update
        .mockResolvedValueOnce({ affected: 1 })
        .mockResolvedValueOnce({ affected: 0 });
      expect(await service.sendExpiryReminders()).toBe(1);
      expect(mail.enqueue).toHaveBeenCalledTimes(1);
      expect(mail.enqueue).toHaveBeenCalledWith(
        manager,
        expect.objectContaining({ to: 'a@example.test' }),
        'expiry-reminder',
      );
      expect(mail.deliver).toHaveBeenCalledWith('outbox');
      expect(query.andWhere).toHaveBeenCalledWith(
        'a.expiryReminderSentAt IS NULL',
      );
      expect(query.andWhere).toHaveBeenCalledWith(
        expect.stringContaining('a.expiresAt - a.datePosted'),
      );
    });
  });
});
