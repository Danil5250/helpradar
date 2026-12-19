import { applyFeedFilters } from '../../common/feed-search';
import { Injectable, Inject, Optional } from '@nestjs/common';
import { InjectDataSource, InjectRepository } from '@nestjs/typeorm';
import { randomUUID } from 'crypto';
import { DataSource, EntityManager, IsNull, Repository } from 'typeorm';
import { AppException, validationFailed } from '../../common/errors';
import appConfig, { type AppConfig } from '../../config/app.config';
import { ModerationService } from '../announcement/moderation.service';
import type { AuthUser } from '../auth/auth-user';
import { CategoriesService } from '../categories/categories.service';
import { NotificationsService } from '../notifications/notifications.service';
import { gatheringExpiringTemplate } from '../notifications/notifications.templates';
import { FileStorage } from '../storage/file-storage';
import { ImageSanitizerService } from '../storage/image-sanitizer.service';
import { SignedUrlService } from '../storage/signed-url.service';
import { Role } from '../users/enums/role.enum';
import { isBlocked } from '../users/users.service';
import { CreateGatheringRequestDto } from './dto/create-gathering.request.dto';
import {
  GatheringPageResponseDto,
  GatheringPhotoResponseDto,
  GatheringResponseDto,
} from './dto/gathering.response.dto';
import {
  ListGatheringsRequestDto,
  OwnGatheringsQueryDto,
} from './dto/list-gatherings.request.dto';
import { UpdateGatheringRequestDto } from './dto/update-gathering.request.dto';
import { GatheringBalanceChange } from './entities/gathering-balance-change.entity';
import {
  GatheringPhoto,
  GatheringPhotoKind,
} from './entities/gathering-photo.entity';
import { Gathering, GatheringStatus } from './entities/gathering.entity';
import {
  GATHERING_DEFAULT_DAYS,
  GATHERINGS_PAGE_SIZE,
  MAX_ACTIVE_GATHERINGS,
  MAX_GATHERING_PHOTOS,
} from './gatherings.constants';

/** SRS 3.2.25-3.2.27: gatherings. */
@Injectable()
export class GatheringsService {
  constructor(
    @InjectRepository(Gathering)
    private readonly gatherings: Repository<Gathering>,
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly categories: CategoriesService,
    private readonly moderation: ModerationService,
    private readonly storage: FileStorage,
    private readonly sanitizer: ImageSanitizerService,
    private readonly signer: SignedUrlService,
    @Inject(appConfig.KEY) private readonly config: AppConfig,
    @Optional() private readonly notifications?: NotificationsService,
  ) {}

  async findAll(
    query: ListGatheringsRequestDto,
    viewer?: AuthUser,
  ): Promise<GatheringPageResponseDto> {
    const page = query.page ?? 1;
    const ids = applyFeedFilters(this.publicQuery(), query, 'gathering').select(
      'gathering.id',
      'id',
    );
    const total = await ids.getCount();
    // closed gatherings stay visible with their reports, but below the active ones
    ids.orderBy(
      `CASE WHEN gathering.status = '${GatheringStatus.Active}' THEN 0 ELSE 1 END`,
    );
    if (query.sort === 'urgent') ids.addOrderBy('gathering.isUrgent', 'DESC');
    const rows = await ids
      .addOrderBy('gathering.createdAt', 'DESC')
      .addOrderBy('gathering.id', 'DESC')
      .offset((page - 1) * GATHERINGS_PAGE_SIZE)
      .limit(GATHERINGS_PAGE_SIZE + 1)
      .getRawMany<{ id: number }>();
    const order = rows.slice(0, GATHERINGS_PAGE_SIZE).map((row) => row.id);
    const entities = order.length
      ? await this.fullQuery()
          .where('gathering.id IN (:...order)', { order })
          .getMany()
      : [];
    const byId = new Map(entities.map((entity) => [entity.id, entity]));
    return {
      items: order
        .map((id) => byId.get(id))
        .filter((entity) => entity !== undefined)
        .map((entity) => this.toDto(entity, viewer)),
      total,
      page,
      pageSize: GATHERINGS_PAGE_SIZE,
      hasMore: rows.length > GATHERINGS_PAGE_SIZE,
      activeCount: await this.publicQuery()
        .andWhere('gathering.status = :active', {
          active: GatheringStatus.Active,
        })
        .getCount(),
    };
  }

  async findMine(
    user: AuthUser,
    query: OwnGatheringsQueryDto = {},
  ): Promise<GatheringResponseDto[]> {
    const qb = this.fullQuery()
      .where('gathering.userId = :userId', { userId: user.id })
      .andWhere('gathering.status != :deleted', {
        deleted: GatheringStatus.Deleted,
      });
    const entities = await applyFeedFilters(qb, query, 'gathering')
      .take(200)
      .getMany();
    return entities.map((entity) => this.toDto(entity, user));
  }

  async getOne(id: number, viewer?: AuthUser): Promise<GatheringResponseDto> {
    const entity = await this.fullQuery()
      .where('gathering.id = :id', { id })
      .getOne();
    const privileged =
      entity?.userId === viewer?.id || viewer?.role === Role.Administrator;
    if (
      !entity ||
      entity.status === GatheringStatus.Deleted ||
      // suspended by an administrator, or the author is blocked (SRS 3.2.21, 3.2.22)
      ((entity.status === GatheringStatus.Hidden || isBlocked(entity.user)) &&
        !privileged)
    )
      throw new AppException('GATHERING_UNAVAILABLE');
    return this.toDto(entity, viewer);
  }

  async create(
    user: AuthUser,
    dto: CreateGatheringRequestDto,
  ): Promise<GatheringResponseDto> {
    if (user.role !== Role.PersonInNeed && user.role !== Role.Volunteer)
      throw new AppException('GATHERING_ROLE_NOT_ALLOWED');
    if (!user.isConfirmedEmail)
      throw new AppException('EMAIL_NOT_VERIFIED_PUBLISH');
    await this.assertCategory(dto.categoryId);
    const id = await this.dataSource.transaction(async (manager) => {
      // serialise the publications of one user so that the limit cannot be bypassed
      await manager.query('SELECT pg_advisory_xact_lock($1)', [user.id]);
      const active = await manager.count(Gathering, {
        where: { userId: user.id, status: GatheringStatus.Active },
      });
      if (active >= MAX_ACTIVE_GATHERINGS)
        throw new AppException('GATHERING_LIMIT_REACHED');
      const saved = await manager.save(
        manager.create(Gathering, {
          title: dto.title,
          description: dto.description,
          whoNeedsHelp: dto.whoNeedsHelp,
          whereSpent: dto.whereSpent,
          categoryId: dto.categoryId,
          goal: dto.goal,
          collected: dto.collected ?? 0,
          jarUrl: dto.jarUrl,
          isUrgent: dto.isUrgent ?? false,
          userId: user.id,
          status: GatheringStatus.Active,
          expiresAt: new Date(
            Date.now() + (dto.durationDays ?? GATHERING_DEFAULT_DAYS) * DAY_MS,
          ),
          isFlaggedForModeration: this.hasStopWord(dto),
        }),
      );
      return saved.id;
    });
    return this.getOne(id, user);
  }

  async update(
    user: AuthUser,
    id: number,
    dto: UpdateGatheringRequestDto,
  ): Promise<GatheringResponseDto> {
    if (dto.categoryId !== undefined) await this.assertCategory(dto.categoryId);
    await this.change(user, id, async (entity, manager) => {
      this.assertStatus(entity, GatheringStatus.Active);
      const previous = entity.collected;
      for (const [key, value] of Object.entries(dto))
        if (value !== undefined && value !== null)
          Object.assign(entity, { [key]: value });
      if (entity.collected !== previous) {
        await manager.insert(GatheringBalanceChange, {
          gatheringId: id,
          delta: entity.collected - previous,
        });
      }
      if (this.hasStopWord(entity)) entity.isFlaggedForModeration = true;
    });
    return this.getOne(id, user);
  }

  /** SRS 3.2.26: an active gathering is extended by up to 14 days before it ends. */
  async extend(
    user: AuthUser,
    id: number,
    days: number,
  ): Promise<GatheringResponseDto> {
    await this.change(user, id, (entity) => {
      this.assertStatus(entity, GatheringStatus.Active);
      // an ended gathering waits for the automatic closing and cannot be extended any more
      if (entity.expiresAt.getTime() <= Date.now())
        throw new AppException('GATHERING_ACTION_UNAVAILABLE');
      entity.expiresAt = new Date(entity.expiresAt.getTime() + days * DAY_MS);
      if (entity.expiresAt.getTime() > Date.now() + DAY_MS) {
        entity.expiryReminderSentAt = null;
      }
    });
    return this.getOne(id, user);
  }

  /** Sends an in-app + e-mail reminder 24 hours before a gathering ends. */
  async sendExpiryReminders(): Promise<number> {
    if (!this.notifications) return 0;
    const due = await this.gatherings
      .createQueryBuilder('g')
      .innerJoinAndSelect('g.user', 'user')
      .where('g.status = :status', { status: GatheringStatus.Active })
      .andWhere('g.expiryReminderSentAt IS NULL')
      .andWhere('g.expiresAt > now()')
      .andWhere(`g.expiresAt <= now() + interval '24 hours'`)
      .andWhere(`g.expiresAt - g.createdAt > interval '24 hours'`)
      .limit(100)
      .getMany();

    let sent = 0;
    for (const entity of due) {
      const outboxId = await this.dataSource.transaction(async (manager) => {
        const claimed = await manager.update(
          Gathering,
          { id: entity.id, expiryReminderSentAt: IsNull() },
          { expiryReminderSentAt: new Date() },
        );
        if (!claimed.affected) return null;
        const tpl = gatheringExpiringTemplate({
          title: entity.title,
          link: `/gatherings/${entity.id}`,
        });
        return this.notifications!.notify(manager, {
          userId: entity.user.id,
          type: 'gathering_expiring',
          emailKind: 'gathering-expiry-reminder',
          ...tpl,
        });
      });
      if (outboxId) {
        await this.notifications.deliverAll([outboxId]);
      }
      sent += 1;
    }
    return sent;
  }

  /**
   * SRS 3.2.26: gatherings close on their own when their period ends; the report can be added then.
   * Returns the number of closed gatherings.
   */
  async closeExpired(): Promise<number> {
    const rows = await this.gatherings.query(
      `UPDATE "gatherings" SET "status" = 'Closed', "closed_at" = "expires_at"
       WHERE "status" = 'Active' AND "expires_at" <= now()
       RETURNING "id"`,
    );
    const closed = Array.isArray(rows[0]) ? rows[0] : rows;
    return closed.length;
  }

  async close(user: AuthUser, id: number): Promise<GatheringResponseDto> {
    await this.change(user, id, (entity) => {
      this.assertStatus(entity, GatheringStatus.Active);
      entity.status = GatheringStatus.Closed;
      entity.closedAt = new Date();
    });
    return this.getOne(id, user);
  }

  async saveReport(
    user: AuthUser,
    id: number,
    text: string,
  ): Promise<GatheringResponseDto> {
    await this.change(user, id, (entity) => {
      this.assertStatus(entity, GatheringStatus.Closed);
      entity.report = text;
      if (this.moderation.containsStopWord(text))
        entity.isFlaggedForModeration = true;
    });
    return this.getOne(id, user);
  }

  async remove(user: AuthUser, id: number): Promise<void> {
    await this.change(user, id, (entity) => {
      entity.status = GatheringStatus.Deleted;
    });
  }

  async addPhoto(
    user: AuthUser,
    id: number,
    kind: GatheringPhotoKind,
    file: Pick<Express.Multer.File, 'buffer'> | undefined,
  ): Promise<GatheringPhotoResponseDto> {
    if (!file?.buffer) throw new AppException('PHOTO_INVALID');
    // refuse strangers before the image is processed and stored
    const entity = await this.gatherings.findOneBy({ id });
    this.assertAuthor(user, entity);
    this.assertPhotoStatus(entity, kind);
    const image = await this.sanitizer.sanitize(file.buffer);
    const key = `${randomUUID()}.${image.extension}`;
    await this.storage.put(key, image.data);
    try {
      let saved: GatheringPhoto | undefined;
      await this.change(user, id, async (locked, manager) => {
        this.assertPhotoStatus(locked, kind);
        const count = await manager.count(GatheringPhoto, {
          where: { gatheringId: id, kind },
        });
        if (count >= MAX_GATHERING_PHOTOS)
          throw new AppException('PHOTO_LIMIT');
        saved = await manager.save(
          manager.create(GatheringPhoto, {
            gatheringId: id,
            kind,
            storageKey: key,
          }),
        );
      });
      return { id: saved!.id, url: this.signer.sign(key) };
    } catch (error) {
      await this.storage.delete(key).catch(() => undefined);
      throw error;
    }
  }

  async removePhoto(
    user: AuthUser,
    id: number,
    photoId: number,
  ): Promise<void> {
    let key = '';
    await this.change(user, id, async (entity, manager) => {
      const photo = await manager.findOneBy(GatheringPhoto, {
        id: photoId,
        gatheringId: id,
      });
      if (!photo) throw new AppException('PHOTO_NOT_FOUND');
      this.assertPhotoStatus(entity, photo.kind);
      key = photo.storageKey;
      await manager.delete(GatheringPhoto, { id: photoId });
    });
    await this.storage.delete(key).catch(() => undefined);
  }

  /** Changes a gathering of the author under a row lock, so parallel actions cannot overwrite each other. */
  private async change(
    user: AuthUser,
    id: number,
    apply: (entity: Gathering, manager: EntityManager) => void | Promise<void>,
  ): Promise<void> {
    await this.dataSource.transaction(async (manager) => {
      const entity = await manager.findOne(Gathering, {
        where: { id },
        lock: { mode: 'pessimistic_write' },
      });
      this.assertAuthor(user, entity);
      await apply(entity, manager);
      await manager.save(Gathering, entity);
    });
  }

  private assertAuthor(
    user: AuthUser,
    entity: Gathering | null,
  ): asserts entity is Gathering {
    if (!entity || entity.status === GatheringStatus.Deleted)
      throw new AppException('GATHERING_UNAVAILABLE');
    if (entity.userId !== user.id)
      throw new AppException('GATHERING_NOT_AUTHOR');
  }

  private assertStatus(entity: Gathering, status: GatheringStatus): void {
    if (entity.status !== status)
      throw new AppException('GATHERING_ACTION_UNAVAILABLE');
  }

  private assertPhotoStatus(entity: Gathering, kind: GatheringPhotoKind): void {
    this.assertStatus(
      entity,
      kind === 'photo' ? GatheringStatus.Active : GatheringStatus.Closed,
    );
  }

  private async assertCategory(categoryId: number): Promise<void> {
    if (!(await this.categories.findById(categoryId)))
      throw validationFailed({
        categoryId: {
          code: 'CATEGORY_INVALID',
          message: 'Choose a category from the list.',
        },
      });
  }

  private hasStopWord(
    text: Pick<
      Gathering,
      'title' | 'description' | 'whoNeedsHelp' | 'whereSpent'
    >,
  ): boolean {
    return this.moderation.containsStopWord(
      [text.title, text.description, text.whoNeedsHelp, text.whereSpent].join(
        '\n',
      ),
    );
  }

  /** Active and closed gatherings of users who are not blocked (suspended ones are not public). */
  private publicQuery() {
    return this.gatherings
      .createQueryBuilder('gathering')
      .innerJoin('gathering.user', 'user')
      .where('gathering.status IN (:...visible)', {
        visible: [GatheringStatus.Active, GatheringStatus.Closed],
      })
      .andWhere('(user.blockedUntil IS NULL OR user.blockedUntil <= now())');
  }

  private fullQuery() {
    return this.gatherings
      .createQueryBuilder('gathering')
      .innerJoinAndSelect('gathering.category', 'category')
      .innerJoinAndSelect('gathering.user', 'user')
      .leftJoinAndSelect('user.volunteer', 'volunteer')
      .leftJoinAndSelect('gathering.photos', 'photo')
      .orderBy('gathering.createdAt', 'DESC')
      .addOrderBy('gathering.id', 'DESC')
      .addOrderBy('photo.id', 'ASC');
  }

  private toDto(entity: Gathering, viewer?: AuthUser): GatheringResponseDto {
    const photos = (kind: GatheringPhotoKind) =>
      (entity.photos ?? [])
        .filter((photo) => photo.kind === kind)
        .map((photo) => ({
          id: photo.id,
          url: this.signer.sign(photo.storageKey),
        }));
    return {
      id: entity.id,
      title: entity.title,
      description: entity.description,
      whoNeedsHelp: entity.whoNeedsHelp,
      whereSpent: entity.whereSpent,
      goal: entity.goal,
      collected: entity.collected,
      cardCollected: entity.cardCollected,
      cardPaymentsEnabled: isOpen(entity) && !!this.config.monobank.token,
      jarUrl: entity.jarUrl,
      isUrgent: entity.isUrgent,
      status: entity.status,
      category: {
        id: entity.category.id,
        name: entity.category.name,
        nameUk: entity.category.nameUk,
      },
      author: {
        id: entity.user.id,
        name: `${entity.user.firstName} ${entity.user.lastName.charAt(0)}.`,
        avatarUrl: this.signer.resolve(entity.user.avatarUrl),
        rating: entity.user.volunteer?.rating ?? null,
      },
      photos: photos('photo'),
      report: entity.report,
      reportPhotos: photos('report'),
      createdAt: entity.createdAt.toISOString(),
      closedAt: entity.closedAt?.toISOString() ?? null,
      expiresAt: entity.expiresAt.toISOString(),
      isOwner: entity.userId === viewer?.id,
      // the reason of a moderation decision is shown to the author only
      moderationNote:
        entity.userId === viewer?.id ? entity.moderationNote : null,
    };
  }
}

const DAY_MS = 24 * 60 * 60 * 1000;

/** Takes support: active and not past its end (the automatic closing runs every few minutes). */
export function isOpen(
  entity: Pick<Gathering, 'status' | 'expiresAt'>,
  now = Date.now(),
): boolean {
  return (
    entity.status === GatheringStatus.Active && entity.expiresAt.getTime() > now
  );
}
