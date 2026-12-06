import { QueryFailedError } from 'typeorm';
import { AuthUser } from '../auth/auth-user';
import { Role } from '../users/enums/role.enum';
import { ComplaintReason, ComplaintTargetType } from './complaint.types';
import { ComplaintsService } from './complaints.service';

describe('ComplaintsService', () => {
  const reporter: AuthUser = {
    id: 2,
    email: 'olena@example.test',
    firstName: 'Olena',
    lastName: 'K',
    role: Role.PersonInNeed,
    isConfirmedEmail: true,
    sessionId: 's',
  };
  const dto = {
    targetType: ComplaintTargetType.Announcement,
    targetId: 7,
    reason: ComplaintReason.Spam,
    comment: 'Advertising',
  } as const;
  let repository: { create: jest.Mock; save: jest.Mock };
  let targets: { summary: jest.Mock };
  let service: ComplaintsService;

  beforeEach(() => {
    repository = {
      create: jest.fn((value: object) => value),
      save: jest.fn(async (value: object) => ({ ...value, id: 11 })),
    };
    targets = {
      summary: jest.fn().mockResolvedValue({
        type: dto.targetType,
        id: 7,
        ownerId: 9,
        available: true,
      }),
    };
    service = new ComplaintsService(repository as never, targets as never);
  });

  it('saves a pending complaint of the reporter', async () => {
    await expect(service.create(reporter, { ...dto })).resolves.toEqual({
      id: 11,
      status: 'Pending',
    });
    expect(repository.save).toHaveBeenCalledWith(
      expect.objectContaining({
        reporterId: 2,
        targetType: 'Announcement',
        targetId: 7,
        reason: 'Spam',
        comment: 'Advertising',
      }),
    );
  });

  it('refuses missing or deleted objects and own content', async () => {
    targets.summary.mockResolvedValueOnce(null);
    await expect(service.create(reporter, { ...dto })).rejects.toMatchObject({
      code: 'COMPLAINT_TARGET_UNAVAILABLE',
    });
    targets.summary.mockResolvedValueOnce({ ownerId: 9, available: false });
    await expect(service.create(reporter, { ...dto })).rejects.toMatchObject({
      code: 'COMPLAINT_TARGET_UNAVAILABLE',
    });
    targets.summary.mockResolvedValueOnce({ ownerId: 2, available: true });
    await expect(service.create(reporter, { ...dto })).rejects.toMatchObject({
      code: 'COMPLAINT_OWN_TARGET',
    });
    expect(repository.save).not.toHaveBeenCalled();
  });

  it('turns the unique index of open complaints into a friendly duplicate error', async () => {
    repository.save.mockRejectedValueOnce(
      new QueryFailedError(
        'INSERT',
        [],
        Object.assign(new Error('duplicate'), { code: '23505' }),
      ),
    );
    await expect(service.create(reporter, { ...dto })).rejects.toMatchObject({
      code: 'COMPLAINT_DUPLICATE',
    });
  });
});
