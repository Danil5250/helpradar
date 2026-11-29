import { PartialType } from '@nestjs/swagger';
import { CreateGatheringRequestDto } from './create-gathering.request.dto';

export class UpdateGatheringRequestDto extends PartialType(
  CreateGatheringRequestDto,
) {}
