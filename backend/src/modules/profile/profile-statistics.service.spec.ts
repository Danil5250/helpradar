import { Role } from '../users/enums/role.enum';
import { ProfileStatisticsService } from './profile-statistics.service';

describe('ProfileStatisticsService', () => {
  let dataSource: { query: jest.Mock };
  let users: { findOne: jest.Mock };
  let service: ProfileStatisticsService;

  const sampleMonths = Array.from({ length: 12 }, (_, idx) => ({
    month: `2026-${String(idx + 1).padStart(2, '0')}-01`,
    completed_help: idx === 11 ? '2' : '0',
    closed_gatherings: idx === 10 ? '1' : '0',
  }));

  beforeEach(() => {
    dataSource = { query: jest.fn() };
    users = { findOne: jest.fn() };
    service = new ProfileStatisticsService(dataSource as never, users as never);
  });

  it('throws USER_NOT_FOUND when the user does not exist', async () => {
    users.findOne.mockResolvedValue(null);
    await expect(service.getPersonal(999, 'all')).rejects.toMatchObject({
      code: 'USER_NOT_FOUND',
    });
  });

  it('aggregates volunteer personal statistics, gatherings and 12-month series', async () => {
    users.findOne.mockResolvedValue({
      id: 10,
      role: Role.Volunteer,
      volunteer: { id: 4, userId: 10 },
    });
    dataSource.query
      .mockResolvedValueOnce([
        {
          responses_sent: '7',
          offers_created: '2',
          active_offers: '1',
          help_completed: '4',
          reviews_received: '3',
          average_rating: '4.7',
          gatherings_created: '2',
          gatherings_active: '1',
          gatherings_closed: '1',
          funds_raised: '12500',
          has_any_activity: true,
        },
      ])
      .mockResolvedValueOnce(sampleMonths);

    const result = await service.getPersonal(10, '30d');

    expect(result).toMatchObject({
      period: '30d',
      role: Role.Volunteer,
      hasPeriodActivity: true,
      hasAnyActivity: true,
      personInNeed: null,
      volunteer: {
        responsesSent: 7,
        offersCreated: 2,
        activeOffers: 1,
        helpCompleted: 4,
        reviewsReceived: 3,
        averageRating: 4.7,
      },
      gatherings: {
        created: 2,
        active: 1,
        closed: 1,
        fundsRaised: 12500,
      },
    });
    expect(result.monthly).toHaveLength(12);
    expect(result.monthly[10]).toEqual({
      month: '2026-11-01',
      completedHelp: 0,
      closedGatherings: 1,
      completed: 1,
    });
    expect(result.monthly[11]).toEqual({
      month: '2026-12-01',
      completedHelp: 2,
      closedGatherings: 0,
      completed: 2,
    });
    expect(dataSource.query).toHaveBeenNthCalledWith(
      1,
      expect.stringContaining("interval '30 days'"),
      [10, 4],
    );
  });

  it('aggregates person-in-need statistics including direct offers and average response hours', async () => {
    users.findOne.mockResolvedValue({
      id: 20,
      role: Role.PersonInNeed,
      personInNeed: { id: 5, userId: 20 },
    });
    dataSource.query
      .mockResolvedValueOnce([
        {
          requests_created: '5',
          active_requests: '1',
          completed_requests: '2',
          direct_help_received: '1',
          avg_first_response_hours: '0.4167',
          gatherings_created: '1',
          gatherings_active: '1',
          gatherings_closed: '0',
          funds_raised: '4300',
          has_any_activity: true,
        },
      ])
      .mockResolvedValueOnce(sampleMonths);

    const result = await service.getPersonal(20, '12m');

    expect(result).toMatchObject({
      period: '12m',
      role: Role.PersonInNeed,
      hasPeriodActivity: true,
      hasAnyActivity: true,
      volunteer: null,
      personInNeed: {
        requestsCreated: 5,
        activeRequests: 1,
        completedRequests: 2,
        helpReceived: 3,
        avgFirstResponseHours: 0.42,
      },
      gatherings: {
        created: 1,
        active: 1,
        closed: 0,
        fundsRaised: 4300,
      },
    });
    expect(dataSource.query).toHaveBeenNthCalledWith(
      1,
      expect.stringContaining("interval '11 months'"),
      [20],
    );
  });

  it('distinguishes brand-new users (hasAnyActivity=false) from empty bounded periods (hasAnyActivity=true)', async () => {
    const emptyMonths = Array.from({ length: 12 }, (_, idx) => ({
      month: `2026-${String(idx + 1).padStart(2, '0')}-01`,
      completed_help: '0',
      closed_gatherings: '0',
    }));
    users.findOne.mockResolvedValue({
      id: 30,
      role: Role.Volunteer,
      volunteer: { id: 8, userId: 30 },
    });

    // Brand-new user with zero activity ever
    dataSource.query
      .mockResolvedValueOnce([
        {
          responses_sent: '0',
          offers_created: '0',
          active_offers: '0',
          help_completed: '0',
          reviews_received: '0',
          average_rating: null,
          gatherings_created: '0',
          gatherings_active: '0',
          gatherings_closed: '0',
          funds_raised: '0',
          has_any_activity: false,
        },
      ])
      .mockResolvedValueOnce(emptyMonths);

    const empty = await service.getPersonal(30, 'all');
    expect(empty.hasPeriodActivity).toBe(false);
    expect(empty.hasAnyActivity).toBe(false);
    expect(empty.volunteer?.averageRating).toBeNull();

    // User with older activity (>30 days ago), empty 30d window
    dataSource.query
      .mockResolvedValueOnce([
        {
          responses_sent: '0',
          offers_created: '0',
          active_offers: '0',
          help_completed: '0',
          reviews_received: '0',
          average_rating: null,
          gatherings_created: '0',
          gatherings_active: '0',
          gatherings_closed: '0',
          funds_raised: '0',
          has_any_activity: true,
        },
      ])
      .mockResolvedValueOnce(emptyMonths);

    const oldActivity = await service.getPersonal(30, '30d');
    expect(oldActivity.hasPeriodActivity).toBe(false);
    expect(oldActivity.hasAnyActivity).toBe(true);
  });

  it('returns empty 12-month statistics gracefully for administrators', async () => {
    users.findOne.mockResolvedValue({
      id: 1,
      role: Role.Administrator,
    });
    const result = await service.getPersonal(1, 'all');
    expect(result).toMatchObject({
      role: Role.Administrator,
      hasPeriodActivity: false,
      hasAnyActivity: false,
      volunteer: null,
      personInNeed: null,
      gatherings: { created: 0, active: 0, closed: 0, fundsRaised: 0 },
    });
    expect(result.monthly).toHaveLength(12);
    expect(dataSource.query).not.toHaveBeenCalled();
  });

  it('computes all-time public statistics summary for volunteers and persons in need', async () => {
    dataSource.query.mockResolvedValueOnce([
      {
        help_completed: '6',
        requests_count: '11',
        gatherings_count: '2',
        funds_raised: '9800',
      },
    ]);
    expect(
      await service.getPublicSummary({
        id: 10,
        role: Role.Volunteer,
        volunteer: { id: 4 },
      } as never),
    ).toEqual({
      helpCompleted: 6,
      requestsCount: 11,
      gatheringsCount: 2,
      fundsRaised: 9800,
    });

    dataSource.query.mockResolvedValueOnce([
      {
        help_completed: '3',
        requests_count: '4',
        gatherings_count: '1',
        funds_raised: '2500',
      },
    ]);
    expect(
      await service.getPublicSummary({
        id: 20,
        role: Role.PersonInNeed,
      } as never),
    ).toEqual({
      helpCompleted: 3,
      requestsCount: 4,
      gatheringsCount: 1,
      fundsRaised: 2500,
    });

    expect(
      await service.getPublicSummary({
        id: 1,
        role: Role.Administrator,
      } as never),
    ).toEqual({
      helpCompleted: 0,
      requestsCount: 0,
      gatheringsCount: 0,
      fundsRaised: 0,
    });
  });
});
