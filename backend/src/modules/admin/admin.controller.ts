import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Patch,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiCookieAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { AppException } from '../../common/errors';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import { SessionAuthGuard } from '../auth/guards/session-auth.guard';
import { AdminCategoriesService } from './admin-categories.service';
import { AdminGatheringsService } from './admin-gatherings.service';
import { AdminUsersService } from './admin-users.service';
import { AdminGuard, AdminRoleGuard } from './admin.guard';
import { AuditService } from './audit.service';
import { DashboardService } from './dashboard.service';
import {
  AdminGatheringsRequestDto,
  AdminUsersRequestDto,
  AuditRequestDto,
  BlockUserRequestDto,
  AdminCategoriesRequestDto,
  CategoryRequestDto,
  DashboardRequestDto,
  ModerationDecisionRequestDto,
  ModerationQueueRequestDto,
  ReasonRequestDto,
  SetAdminRoleRequestDto,
  VerifyTwoFactorRequestDto,
} from './dto/admin.dto';
import {
  MODERATED_TYPES,
  ModerationService,
  type ModeratedType,
} from './moderation.service';
import { ParseIdPipe } from './parse-id.pipe';
import { TwoFactorService } from './two-factor.service';

const moderatedType = (value: string): ModeratedType => {
  if (!(MODERATED_TYPES as readonly string[]).includes(value))
    throw new AppException('NOT_FOUND');
  return value as ModeratedType;
};

/** SRS 3.2.21.1: second factor of administrators (the only admin endpoints reachable without it). */
@ApiTags('Admin')
@ApiCookieAuth()
@Controller('admin/2fa')
@UseGuards(SessionAuthGuard, AdminRoleGuard)
export class AdminTwoFactorController {
  constructor(private readonly twoFactor: TwoFactorService) {}

  @Get()
  @ApiOperation({ summary: 'Second-factor state of the current administrator' })
  status(@CurrentUser() admin: AuthUser) {
    return this.twoFactor.status(admin);
  }

  @Post('setup')
  @ApiOperation({
    summary: 'Create the authenticator secret (first time only)',
  })
  setup(@CurrentUser() admin: AuthUser) {
    return this.twoFactor.setup(admin);
  }

  @Post('verify')
  @HttpCode(200)
  @ApiOperation({ summary: 'Confirm the 6-digit code for this session' })
  verify(
    @CurrentUser() admin: AuthUser,
    @Body() dto: VerifyTwoFactorRequestDto,
  ) {
    return this.twoFactor.verify(admin, dto.code);
  }
}

@ApiTags('Admin')
@ApiCookieAuth()
@Controller('admin')
@UseGuards(SessionAuthGuard, AdminGuard)
export class AdminController {
  constructor(
    private readonly dashboardService: DashboardService,
    private readonly moderation: ModerationService,
    private readonly gatherings: AdminGatheringsService,
    private readonly users: AdminUsersService,
    private readonly categories: AdminCategoriesService,
    private readonly audit: AuditService,
  ) {}

  // 3.2.28 Analytics dashboard ----------------------------------------------------------------

  @Get('dashboard')
  @ApiOperation({
    summary: 'KPI and charts for a period and location (SRS 3.2.28)',
  })
  async dashboard(@Query() query: DashboardRequestDto) {
    return {
      ...(await this.dashboardService.dashboard(query)),
      pendingModeration: await this.moderation.pendingCount(),
    };
  }

  @Get('dashboard/regions')
  @ApiOperation({ summary: 'Regions and cities of the location filter' })
  async regions() {
    return { items: await this.dashboardService.regions() };
  }

  @Get('summary')
  @ApiOperation({ summary: 'Counters of the admin menu' })
  async summary() {
    return { pendingModeration: await this.moderation.pendingCount() };
  }

  // 3.2.21 Moderation ---------------------------------------------------------------------------

  @Get('moderation')
  @ApiOperation({
    summary: 'Queue of complaints and flagged items (SRS 3.2.21)',
  })
  queue(
    @CurrentUser() admin: AuthUser,
    @Query() query: ModerationQueueRequestDto,
  ) {
    return this.moderation.queue(query, admin);
  }

  @Get('moderation/:type/:id')
  @ApiOperation({ summary: 'Open an item and reserve it for 15 minutes' })
  open(
    @CurrentUser() admin: AuthUser,
    @Param('type') type: string,
    @Param('id', ParseIdPipe) id: number,
  ) {
    return this.moderation.open(admin, moderatedType(type), id);
  }

  @Delete('moderation/:type/:id/lock')
  @HttpCode(204)
  @ApiOperation({ summary: 'Leave the item without a decision' })
  async release(
    @CurrentUser() admin: AuthUser,
    @Param('type') type: string,
    @Param('id', ParseIdPipe) id: number,
  ) {
    await this.moderation.release(admin, moderatedType(type), id);
  }

  @Post('moderation/:type/:id/decision')
  @HttpCode(200)
  @ApiOperation({
    summary: 'Approve, hide, delete, request changes or restore',
  })
  decide(
    @CurrentUser() admin: AuthUser,
    @Param('type') type: string,
    @Param('id', ParseIdPipe) id: number,
    @Body() dto: ModerationDecisionRequestDto,
  ) {
    return this.moderation.decide(
      admin,
      moderatedType(type),
      id,
      dto.decision,
      dto.reason || null,
    );
  }

  // Gatherings ----------------------------------------------------------------------------------

  @Get('gatherings')
  @ApiOperation({ summary: 'All gatherings for moderation (SRS 3.2.21)' })
  listGatherings(@Query() query: AdminGatheringsRequestDto) {
    return this.gatherings.list(query);
  }

  // 3.2.22 Users --------------------------------------------------------------------------------

  @Get('users')
  @ApiOperation({ summary: 'Search users (SRS 3.2.22)' })
  listUsers(@Query() query: AdminUsersRequestDto) {
    return this.users.list(query);
  }

  @Get('users/:id')
  @ApiOperation({ summary: 'User card with content and complaints' })
  user(@Param('id', ParseIdPipe) id: number) {
    return this.users.card(id);
  }

  @Post('users/:id/block')
  @HttpCode(200)
  @ApiOperation({ summary: 'Block for 1, 7, 30 days or permanently' })
  block(
    @CurrentUser() admin: AuthUser,
    @Param('id', ParseIdPipe) id: number,
    @Body() dto: BlockUserRequestDto,
  ) {
    return this.users.block(
      admin,
      id,
      dto.duration === 'permanent'
        ? null
        : (Number(dto.duration) as 1 | 7 | 30),
      dto.reason,
    );
  }

  @Post('users/:id/unblock')
  @HttpCode(200)
  @ApiOperation({ summary: 'Lift the block' })
  unblock(
    @CurrentUser() admin: AuthUser,
    @Param('id', ParseIdPipe) id: number,
  ) {
    return this.users.unblock(admin, id);
  }

  @Post('users/:id/role')
  @HttpCode(200)
  @ApiOperation({ summary: 'Grant or revoke the Administrator role' })
  setRole(
    @CurrentUser() admin: AuthUser,
    @Param('id', ParseIdPipe) id: number,
    @Body() dto: SetAdminRoleRequestDto,
  ) {
    return this.users.setAdmin(admin, id, dto.admin);
  }

  @Post('users/:id/delete')
  @HttpCode(200)
  @ApiOperation({ summary: 'Delete (anonymise) the account' })
  deleteUser(
    @CurrentUser() admin: AuthUser,
    @Param('id', ParseIdPipe) id: number,
    @Body() dto: ReasonRequestDto,
  ) {
    return this.users.remove(admin, id, dto.reason);
  }

  // 3.2.23 Categories ---------------------------------------------------------------------------

  @Get('categories')
  @ApiOperation({ summary: 'Categories with their usage (SRS 3.2.23)' })
  listCategories(@Query() query: AdminCategoriesRequestDto) {
    return this.categories.list(query);
  }

  @Post('categories')
  @ApiOperation({ summary: 'Add a category' })
  createCategory(
    @CurrentUser() admin: AuthUser,
    @Body() dto: CategoryRequestDto,
  ) {
    return this.categories.create(admin, {
      name: dto.name,
      nameUk: dto.nameUk,
    });
  }

  @Patch('categories/:id')
  @ApiOperation({ summary: 'Rename a category' })
  updateCategory(
    @CurrentUser() admin: AuthUser,
    @Param('id', ParseIdPipe) id: number,
    @Body() dto: CategoryRequestDto,
  ) {
    return this.categories.update(admin, id, {
      name: dto.name,
      nameUk: dto.nameUk,
    });
  }

  @Delete('categories/:id')
  @ApiOperation({ summary: 'Delete an unused category' })
  deleteCategory(
    @CurrentUser() admin: AuthUser,
    @Param('id', ParseIdPipe) id: number,
  ) {
    return this.categories.remove(admin, id);
  }

  // Audit log ---------------------------------------------------------------------------------

  @Get('audit')
  @ApiOperation({ summary: 'Audit log of administrator actions (read only)' })
  auditLog(@Query() query: AuditRequestDto) {
    return this.audit.list(query);
  }
}
