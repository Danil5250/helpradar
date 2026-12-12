import { GatheringStatus } from '../gatherings/entities/gathering.entity';
import {
  ADMIN_GATHERINGS_PAGE_SIZE,
  AdminGatheringsService,
} from './admin-gatherings.service';

describe('AdminGatheringsService', () => {
  let query: jest.Mock;
  let service: AdminGatheringsService;

  const sampleRow = () => ({
    id: 42,
    title: 'Medical supplies',
    status: GatheringStatus.Active,
    goal: '10000',
    collected: '3500',
    is_urgent: true,
    is_flagged_for_moderation: false,
    moderation_note: null,
    created_at: '2026-12-01T10:00:00.000Z',
    expires_at: '2026-12-31T10:00:00.000Z',
    user_id: '7',
    author_name: ' Olena Kovalenko ',
    complaints: '2',
  });

  beforeEach(() => {
    query = jest
      .fn()
      .mockResolvedValueOnce([{ total: '1' }])
      .mockResolvedValueOnce([sampleRow()]);
    service = new AdminGatheringsService({ query } as any);
  });

  it('maps a gathering row with numbers, ISO dates and trimmed author name', async () => {
    const result = await service.list({});

    expect(result).toEqual({
      items: [
        {
          id: 42,
          title: 'Medical supplies',
          status: GatheringStatus.Active,
          goal: 10000,
          collected: 3500,
          isUrgent: true,
          flagged: false,
          moderationNote: null,
          createdAt: '2026-12-01T10:00:00.000Z',
          expiresAt: '2026-12-31T10:00:00.000Z',
          authorId: 7,
          authorName: 'Olena Kovalenko',
          complaints: 2,
        },
      ],
      total: 1,
      page: 1,
      pageSize: ADMIN_GATHERINGS_PAGE_SIZE,
    });
  });

  it('excludes deleted gatherings by default and filters by explicit status', async () => {
    await service.list({});
    expect(query.mock.calls[0][0]).toContain(`"g"."status" <> 'Deleted'`);
    expect(query.mock.calls[0][1]).toEqual([]);

    query = jest
      .fn()
      .mockResolvedValueOnce([{ total: '0' }])
      .mockResolvedValueOnce([]);
    service = new AdminGatheringsService({ query } as any);

    await service.list({ status: GatheringStatus.Hidden });
    expect(query.mock.calls[0][0]).toContain('"g"."status" = $1');
    expect(query.mock.calls[0][1]).toEqual(['Hidden']);
  });

  it('escapes LIKE wildcards in the search query', async () => {
    await service.list({ q: ' 50%_off\\ ' });

    expect(query.mock.calls[0][1]).toEqual(['%50\\%\\_off\\\\%']);
    expect(query.mock.calls[0][0]).toContain('"g"."title" ILIKE $1');
  });

  it('sorts by complaints when requested and applies pagination offset', async () => {
    await service.list({ sort: 'complaints', page: 2 });

    const rowsSql = query.mock.calls[1][0] as string;
    expect(rowsSql).toContain('ORDER BY "complaints" DESC');
    expect(rowsSql).toContain(`LIMIT ${ADMIN_GATHERINGS_PAGE_SIZE} OFFSET 20`);
  });
});
