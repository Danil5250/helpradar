import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform, Type } from 'class-transformer';
import {
  IsBoolean,
  IsEnum,
  IsIn,
  IsInt,
  IsOptional,
  IsString,
  Length,
  Matches,
  Max,
  MaxLength,
  Min,
  ValidateIf,
} from 'class-validator';
import { v } from '../../../common/validation';
import { ComplaintReason } from '../../complaints/complaint.types';
import { GatheringStatus } from '../../gatherings/entities/gathering.entity';
import { Role } from '../../users/enums/role.enum';
import type { AdminAction } from '../entities/admin-audit-log.entity';
import {
  MODERATED_TYPES,
  MODERATION_DECISIONS,
  REASON_REQUIRED,
  type ModeratedType,
  type ModerationDecision,
} from '../moderation.service';

const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;
const PAGE = v('PAGE_INVALID', 'Invalid page number.');
const REASON = v('REASON_REQUIRED', 'Give a reason of 3 to 500 characters.');
const DATE = /^\d{4}-\d{2}-\d{2}$/;

class PageQuery {
  @ApiPropertyOptional({ default: 1, minimum: 1 })
  @IsOptional()
  @Type(() => Number)
  @IsInt(PAGE)
  @Min(1, PAGE)
  @Max(10_000, PAGE)
  page?: number;
}

/** SRS 3.2.21.1: the 6-digit code of the authenticator app. */
export class VerifyTwoFactorRequestDto {
  @ApiProperty({ example: '123456' })
  @Transform(trim)
  @IsString(v('ADMIN_2FA_INVALID', 'Enter the 6-digit code.'))
  @Matches(/^\d{6}$/, v('ADMIN_2FA_INVALID', 'Enter the 6-digit code.'))
  code: string;
}

/** SRS 3.2.21.3 step 1: filters of the moderation queue. */
export class ModerationQueueRequestDto extends PageQuery {
  @ApiPropertyOptional({ enum: MODERATED_TYPES })
  @IsOptional()
  @IsIn(MODERATED_TYPES, v('TYPE_INVALID', 'Invalid object type.'))
  type?: ModeratedType;

  @ApiPropertyOptional({ enum: ComplaintReason })
  @IsOptional()
  @IsEnum(ComplaintReason, v('REASON_INVALID', 'Invalid reason.'))
  reason?: ComplaintReason;

  @ApiPropertyOptional({
    example: '2026-12-01',
    description: 'Kyiv date, inclusive',
  })
  @IsOptional()
  @Matches(DATE, v('DATE_INVALID', 'Invalid date.'))
  from?: string;

  @ApiPropertyOptional({
    example: '2026-12-31',
    description: 'Kyiv date, inclusive',
  })
  @IsOptional()
  @Matches(DATE, v('DATE_INVALID', 'Invalid date.'))
  to?: string;

  @ApiPropertyOptional({ enum: ['date', 'complaints'], default: 'date' })
  @IsOptional()
  @IsIn(['date', 'complaints'], v('SORT_INVALID', 'Invalid sort order.'))
  sort?: 'date' | 'complaints';
}

/** SRS 3.2.21.3 step 4: the decision and, for hiding, deleting or requesting changes, its reason. */
export class ModerationDecisionRequestDto {
  @ApiProperty({ enum: MODERATION_DECISIONS })
  @IsIn(MODERATION_DECISIONS, v('DECISION_INVALID', 'Choose a decision.'))
  decision: ModerationDecision;

  @ApiPropertyOptional({ maxLength: 500 })
  @Transform(trim)
  @ValidateIf(
    (dto: ModerationDecisionRequestDto) =>
      REASON_REQUIRED.includes(dto.decision) ||
      (dto.reason !== undefined && dto.reason !== null && dto.reason !== ''),
  )
  @IsString(REASON)
  @Length(3, 500, REASON)
  reason?: string;
}

export const USER_STATUSES = [
  'active',
  'unverified',
  'blocked',
  'deleted',
] as const;

/** SRS 3.2.22.2: search and filters of the user table. */
export class AdminUsersRequestDto extends PageQuery {
  @ApiPropertyOptional({ description: 'Part of the name or e-mail' })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100, v('QUERY_INVALID', 'The search text is too long.'))
  q?: string;

  @ApiPropertyOptional({ enum: Role })
  @IsOptional()
  @IsEnum(Role, v('ROLE_INVALID', 'Invalid role.'))
  role?: Role;

  @ApiPropertyOptional({ enum: USER_STATUSES })
  @IsOptional()
  @IsIn(USER_STATUSES, v('STATUS_INVALID', 'Invalid status.'))
  status?: (typeof USER_STATUSES)[number];
}

/** SRS 3.2.21: search, status filter and sort for the admin gatherings list. */
export class AdminGatheringsRequestDto extends PageQuery {
  @ApiPropertyOptional({ description: 'Part of the title or author name' })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100, v('QUERY_INVALID', 'The search text is too long.'))
  q?: string;

  @ApiPropertyOptional({ enum: GatheringStatus })
  @IsOptional()
  @IsEnum(GatheringStatus, v('STATUS_INVALID', 'Invalid status.'))
  status?: GatheringStatus;

  @ApiPropertyOptional({ enum: ['date', 'complaints'], default: 'date' })
  @IsOptional()
  @IsIn(['date', 'complaints'], v('SORT_INVALID', 'Invalid sort order.'))
  sort?: 'date' | 'complaints';
}

export const BLOCK_DURATIONS = ['1', '7', '30', 'permanent'] as const;

/** SRS 3.2.22.3 step 2: 1, 7, 30 days or permanently, always with a reason. */
export class BlockUserRequestDto {
  @ApiProperty({ enum: BLOCK_DURATIONS })
  @IsIn(
    BLOCK_DURATIONS,
    v('DURATION_INVALID', 'Choose the duration of the block.'),
  )
  duration: (typeof BLOCK_DURATIONS)[number];

  @ApiProperty({ minLength: 3, maxLength: 500 })
  @Transform(trim)
  @IsString(REASON)
  @Length(3, 500, REASON)
  reason: string;
}

export class ReasonRequestDto {
  @ApiProperty({ minLength: 3, maxLength: 500 })
  @Transform(trim)
  @IsString(REASON)
  @Length(3, 500, REASON)
  reason: string;
}

export class SetAdminRoleRequestDto {
  @ApiProperty({
    description: 'true grants, false revokes the Administrator role',
  })
  @IsBoolean(v('ROLE_INVALID', 'Invalid role change.'))
  admin: boolean;
}

const NAME_INVALID = v(
  'CATEGORY_NAME_INVALID',
  'The name must have 2 to 50 characters.',
);
const collapse = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim().replace(/\s+/g, ' ') : value;

/** SRS 3.2.23.2: unique Ukrainian and English names of 2 to 50 characters each. */
export class CategoryRequestDto {
  @ApiProperty({ minLength: 2, maxLength: 50, example: 'Їжа та вода' })
  @Transform(collapse)
  @IsString(NAME_INVALID)
  @Length(2, 50, NAME_INVALID)
  nameUk: string;

  @ApiProperty({ minLength: 2, maxLength: 50, example: 'Food & Water' })
  @Transform(collapse)
  @IsString(NAME_INVALID)
  @Length(2, 50, NAME_INVALID)
  name: string;
}

/** SRS 3.2.23: search in both names of the categories. */
export class AdminCategoriesRequestDto extends PageQuery {
  @ApiPropertyOptional({ description: 'Part of the Ukrainian or English name' })
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100, v('QUERY_INVALID', 'The search text is too long.'))
  q?: string;
}

/** SRS 3.2.28.2: period (Kyiv dates, inclusive) and location of the dashboard. */
export class DashboardRequestDto {
  @ApiProperty({ example: '2026-11-07' })
  @Matches(DATE, v('PERIOD_INVALID', 'Choose the start and end dates.'))
  from: string;

  @ApiProperty({ example: '2026-12-06' })
  @Matches(DATE, v('PERIOD_INVALID', 'Choose the start and end dates.'))
  to: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100)
  region?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Transform(trim)
  @IsString()
  @MaxLength(100)
  city?: string;
}

export class AuditRequestDto extends PageQuery {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(48)
  action?: AdminAction;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  @MaxLength(16)
  targetType?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @Type(() => Number)
  @IsInt()
  @Min(1)
  targetId?: number;
}
