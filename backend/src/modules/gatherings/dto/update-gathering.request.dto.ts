import { OmitType, PartialType } from '@nestjs/swagger';
import { CreateGatheringRequestDto } from './create-gathering.request.dto';

/** The period is chosen once; later it only grows through "Extend" (SRS 3.2.26). */
export class UpdateGatheringRequestDto extends PartialType(
  OmitType(CreateGatheringRequestDto, ['durationDays'] as const),
) {}
