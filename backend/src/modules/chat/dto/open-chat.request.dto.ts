import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { IsInt, Max, Min, ValidateIf } from 'class-validator';

const MAX_ID = 999_999_999;

export class OpenChatRequestDto {
  @ApiPropertyOptional({
    description: 'The announcement the dialogue is about',
  })
  @ValidateIf((dto: OpenChatRequestDto) => dto.gatheringId === undefined)
  @IsInt()
  @Min(1)
  @Max(MAX_ID)
  announcementId?: number;

  @ApiPropertyOptional({
    description:
      'The gathering the dialogue is about (instead of announcement)',
  })
  @ValidateIf((dto: OpenChatRequestDto) => dto.announcementId === undefined)
  @IsInt()
  @Min(1)
  @Max(MAX_ID)
  gatheringId?: number;

  @ApiProperty({
    description:
      'The other participant of the help response or the author of the gathering',
  })
  @IsInt()
  @Min(1)
  @Max(MAX_ID)
  userId: number;
}
