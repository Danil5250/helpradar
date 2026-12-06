import { ApiProperty, OmitType } from '@nestjs/swagger';
import { IsString, Matches, MaxLength } from 'class-validator';
import { v } from '../../../common/validation';
import { CreateComplaintRequestDto } from './create-complaint.request.dto';

const MESSAGE = v('COMPLAINT_TARGET_INVALID', 'Choose what you are reporting.');

/** SRS 3.2.21: a complaint about a chat message, which is known by its id in the chat service. */
export class CreateMessageComplaintRequestDto extends OmitType(
  CreateComplaintRequestDto,
  ['targetType', 'targetId'] as const,
) {
  @ApiProperty({ example: 'b0d6f3c2-0d3c-4bd9-a3a4-6c1f3d6a0e11' })
  @IsString(MESSAGE)
  @MaxLength(64, MESSAGE)
  @Matches(/^[\w-]+$/, MESSAGE)
  messageId: string;
}
