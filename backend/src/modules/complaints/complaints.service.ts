import { Injectable, Logger } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import { QueryFailedError, Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import type { AuthUser } from '../auth/auth-user';
import { ComplaintStatus } from './complaint.types';
import { CreateComplaintRequestDto } from './dto/create-complaint.request.dto';
import { Complaint } from './entities/complaint.entity';
import { ModerationTargetsService } from './moderation-targets.service';

/** SRS 3.2.7 / 3.2.21: users report announcements, gatherings, users and reviews. */
@Injectable()
export class ComplaintsService {
  private readonly logger = new Logger(ComplaintsService.name);

  constructor(
    @InjectRepository(Complaint)
    private readonly complaints: Repository<Complaint>,
    private readonly targets: ModerationTargetsService,
  ) {}

  async create(
    reporter: AuthUser,
    dto: CreateComplaintRequestDto,
  ): Promise<{ id: number; status: ComplaintStatus }> {
    const target = await this.targets.summary(dto.targetType, dto.targetId);
    if (!target?.available)
      throw new AppException('COMPLAINT_TARGET_UNAVAILABLE');
    if (target.ownerId === reporter.id)
      throw new AppException('COMPLAINT_OWN_TARGET');
    try {
      const saved = await this.complaints.save(
        this.complaints.create({
          reason: dto.reason,
          comment: dto.comment ?? '',
          targetType: dto.targetType,
          targetId: dto.targetId,
          reporterId: reporter.id,
          status: ComplaintStatus.Pending,
        }),
      );
      this.logger.log(
        `Complaint ${saved.id}: ${dto.targetType} ${dto.targetId} (${dto.reason}) by user ${reporter.id}`,
      );
      return { id: saved.id, status: saved.status };
    } catch (error) {
      // the partial unique index allows one open complaint per reporter and object
      if (
        error instanceof QueryFailedError &&
        (error.driverError as { code?: string } | undefined)?.code === '23505'
      )
        throw new AppException('COMPLAINT_DUPLICATE');
      throw error;
    }
  }
}
